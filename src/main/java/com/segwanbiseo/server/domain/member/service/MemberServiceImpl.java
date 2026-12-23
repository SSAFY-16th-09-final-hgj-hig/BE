package com.segwanbiseo.server.domain.member.service;

import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.request.PasswordChangeRequest;
import com.segwanbiseo.server.domain.member.dto.request.WithdrawalRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.exception.MemberErrorCode;
import com.segwanbiseo.server.domain.member.mapper.MemberMapper;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 비밀번호 변경과 탈퇴는 BCrypt 확인을 트랜잭션 밖에서 하고, 저장만 짧은 트랜잭션으로 묶는다 (계산 중 DB 커넥션 점유 방지).
 */
@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

    private static final String WITHDRAWAL_CONFIRM_TEXT = "탈퇴합니다";

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final PlatformTransactionManager transactionManager;

    @Override
    @Transactional(readOnly = true)
    public MemberResponse getMe(Long memberId) {
        return memberMapper.toMemberResponse(findMember(memberId));
    }

    @Override
    @Transactional  // 변경 감지로 업데이트
    public MemberResponse updateMe(Long memberId, MemberUpdateRequest request) {
        Member member = findMember(memberId);

        member.updateProfile(
            request.nickname(),
            request.residenceCountry(),
            request.preferredCurrency()
        );

        return memberMapper.toMemberResponse(member);
    }

    @Override  // BCrypt 확인·계산은 트랜잭션 밖, 비밀번호 변경과 토큰 폐기만 함께 저장
    public void changePassword(Long memberId, PasswordChangeRequest request) {
        Member member = findMember(memberId);

        if (member.getPasswordHash() == null) {  // 소셜 회원은 비밀번호 없음
            throw new GeneralException(MemberErrorCode.PASSWORD_NOT_SUPPORTED);
        }

        if (!passwordEncoder.matches(request.currentPassword(), member.getPasswordHash())) {
            throw new GeneralException(MemberErrorCode.INVALID_CURRENT_PASSWORD);
        }

        String newPasswordHash = passwordEncoder.encode(request.newPassword());
        String verifiedHash = member.getPasswordHash();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Member current = lockVerified(memberId, verifiedHash);
            current.changePassword(newPasswordHash);
            refreshTokenService.revokeAll(memberId);  // 모든 기기에서 다시 로그인
        });
    }

    @Override  // 본인 확인(BCrypt)은 트랜잭션 밖, 탈퇴 처리와 토큰 폐기만 함께 저장
    public void withdraw(Long memberId, WithdrawalRequest request) {
        Member member = findMember(memberId);

        verifyWithdrawal(member, request);
        String verifiedHash = member.getPasswordHash();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Member current = lockVerified(memberId, verifiedHash);
            current.withdraw();
            refreshTokenService.revokeAll(memberId);  // 모든 기기에서 재발급 차단
        });
    }

    /**
     * 회원을 잠그고, 트랜잭션 밖에서 확인한 비밀번호가 그사이 바뀌지 않았는지 다시 본다.
     * 확인과 저장 사이에 다른 요청이 비밀번호를 바꿨다면 옛 비밀번호로 확인한 이 요청은 거절한다.
     */
    private Member lockVerified(Long memberId, String verifiedHash) {
        Member current = memberRepository.findByIdForUpdate(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.UNAUTHORIZED));

        if (!Objects.equals(current.getPasswordHash(), verifiedHash)) {
            throw new GeneralException(MemberErrorCode.INVALID_CURRENT_PASSWORD);
        }
        return current;
    }

    private void verifyWithdrawal(Member member, WithdrawalRequest request) {
        if (member.getPasswordHash() == null) {  // 소셜 회원은 비밀번호 대신 확인 문구
            if (!WITHDRAWAL_CONFIRM_TEXT.equals(request.confirmText())) {
                throw new GeneralException(MemberErrorCode.INVALID_WITHDRAWAL_CONFIRM_TEXT);
            }
            return;
        }

        if (request.password() == null || !passwordEncoder.matches(request.password(), member.getPasswordHash())) {
            throw new GeneralException(MemberErrorCode.INVALID_CURRENT_PASSWORD);
        }
    }

    private Member findMember(Long memberId) {  // 토큰은 유효하지만 회원이 없으면 다시 로그인 401
        return memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.UNAUTHORIZED));
    }

}
