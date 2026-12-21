package com.segwanbiseo.server.domain.recipient.service;

import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.recipient.dto.request.RecipientCreateRequest;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientIdResponse;
import com.segwanbiseo.server.domain.recipient.dto.response.RecipientResponse;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.exception.RecipientErrorCode;
import com.segwanbiseo.server.domain.recipient.mapper.RecipientMapper;
import com.segwanbiseo.server.domain.recipient.repository.RecipientRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecipientServiceImpl implements RecipientService {

    private final RecipientRepository recipientRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final MemberRepository memberRepository;
    private final RecipientMapper recipientMapper;

    @Override
    @Transactional // 본인 수취자가 없으면 만들어야 하므로 쓰기 트랜잭션
    public List<RecipientResponse> getRecipients(Long memberId) {
        // TODO: 회원가입에서 본인 수취자를 만들게 되면 이 호출은 제거
        createSelfRecipientIfAbsent(memberId);

        return recipientRepository.findAllByMemberIdAndDeletedAtIsNullOrderByIsSelfDescIdAsc(memberId)
            .stream()
            .map(recipientMapper::toRecipientResponse)
            .toList();
    }

    @Override
    @Transactional
    public RecipientIdResponse createRecipient(Long memberId, RecipientCreateRequest request) {
        String name = request.name().strip();
        // "본인"은 본인 수취자 전용 이름
        if (Recipient.SELF_NAME.equals(name)) {
            throw new GeneralException(RecipientErrorCode.RESERVED_RECIPIENT_NAME);
        }
        // 본인 수취자가 아직 없으면 먼저 만들어 둔다 (목록 조회 전에 추가하는 경우 대비)
        createSelfRecipientIfAbsent(memberId);
        validateDuplicatedName(memberId, name);

        Member member = findMember(memberId);
        Recipient recipient = recipientRepository.save(recipientMapper.toRecipient(member, name));

        return recipientMapper.toRecipientIdResponse(recipient);
    }

    @Override
    @Transactional
    public void deleteRecipient(Long memberId, Long recipientId) {
        Recipient recipient = recipientRepository.findByIdAndMemberIdAndDeletedAtIsNull(recipientId, memberId)
            .orElseThrow(() -> new GeneralException(RecipientErrorCode.RECIPIENT_NOT_FOUND));

        if (recipient.isSelf()) {
            throw new GeneralException(RecipientErrorCode.SELF_RECIPIENT_NOT_DELETABLE);
        }
        // 삭제된 품목만 참조하는 경우는 soft delete 라 FK 문제 없이 삭제할 수 있다
        if (purchaseItemRepository.existsByRecipientIdAndDeletedAtIsNull(recipientId)) {
            throw new GeneralException(RecipientErrorCode.RECIPIENT_IN_USE);
        }

        recipient.delete();
    }

    @Override
    @Transactional
    public void createSelfRecipientIfAbsent(Long memberId) {
        if (recipientRepository.existsByMemberIdAndIsSelfTrueAndDeletedAtIsNull(memberId)) {
            return;
        }
        recipientRepository.save(Recipient.self(findMember(memberId)));
    }

    private void validateDuplicatedName(Long memberId, String name) {
        if (recipientRepository.existsByMemberIdAndNameAndDeletedAtIsNull(memberId, name)) {
            throw new GeneralException(RecipientErrorCode.DUPLICATED_RECIPIENT_NAME);
        }
    }

    private Member findMember(Long memberId) {
        return memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.RESOURCE_NOT_FOUND));
    }
}
