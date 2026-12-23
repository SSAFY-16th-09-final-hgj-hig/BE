package com.segwanbiseo.server.domain.recipient.service;

import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.exception.RecipientErrorCode;
import com.segwanbiseo.server.domain.recipient.repository.RecipientRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 수취자 조회 + 소유권 검증 공통 컴포넌트 (수취자, 품목 도메인에서 사용)
 */
@Component
@RequiredArgsConstructor
public class RecipientReader {

    private final RecipientRepository recipientRepository;
    private final MemberRepository memberRepository;

    /**
     * 같은 회원의 수취자 변경을 한 줄로 세운다. 겹치면 같은 이름의 수취자가 여러 명 생길 수 있다.
     * MySQL 은 트랜잭션에서 처음 조회한 시점의 데이터를 계속 보여 주므로, 다른 조회보다 먼저 호출해야 한다.
     */
    public Member lockOwner(Long memberId) {
        return memberRepository.findByIdForUpdate(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /**
     * 내 수취자만 조회한다. 없거나, 삭제됐거나, 다른 회원의 수취자면 모두 404.
     */
    public Recipient getMyRecipient(Long memberId, Long recipientId) {
        return recipientRepository.findByIdAndMemberIdAndDeletedAtIsNull(recipientId, memberId)
            .orElseThrow(() -> new GeneralException(RecipientErrorCode.RECIPIENT_NOT_FOUND));
    }

    /**
     * 본인 수취자가 아직 없으면 비어 있다 (조회 API 용)
     */
    public Optional<Recipient> findSelf(Long memberId) {
        return recipientRepository.findFirstByMemberIdAndIsSelfTrueAndDeletedAtIsNullOrderByIdAsc(memberId);
    }

    /**
     * 본인 수취자를 조회하고, 없으면 만든다. lockOwner 를 먼저 호출해야 한다.
     * TODO(회원가입): 가입 시 본인 수취자를 만들게 되면 조회만 하도록 변경
     */
    public Recipient getOrCreateSelf(Member member) {
        return recipientRepository.findFirstByMemberIdAndIsSelfTrueAndDeletedAtIsNullOrderByIdAsc(member.getId())
            .orElseGet(() -> recipientRepository.save(Recipient.self(member)));
    }

    /**
     * 직접 입력한 이름으로 수취자를 찾고, 없으면 새로 만든다. "본인"은 본인 수취자다. lockOwner 를 먼저 호출해야 한다.
     */
    public Recipient getOrCreateByName(Member member, String inputName) {
        String name = Recipient.normalizeName(inputName);
        if (Recipient.SELF_NAME.equals(name)) {
            return getOrCreateSelf(member);
        }
        return recipientRepository.findFirstByMemberIdAndNameAndDeletedAtIsNullOrderByIdAsc(member.getId(), name)
            .orElseGet(() -> recipientRepository.save(Recipient.builder().member(member).name(name).build()));
    }
}
