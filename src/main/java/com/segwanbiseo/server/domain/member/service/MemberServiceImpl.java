package com.segwanbiseo.server.domain.member.service;

import com.segwanbiseo.server.domain.auth.service.RefreshTokenService;
import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.request.PasswordChangeRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.exception.MemberErrorCode;
import com.segwanbiseo.server.domain.member.mapper.MemberMapper;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberServiceImpl implements MemberService {

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Override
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

    @Override
    @Transactional  // 비밀번호 변경과 토큰 폐기를 함께 저장
    public void changePassword(Long memberId, PasswordChangeRequest request) {
        Member member = findMember(memberId);

        if (member.getPasswordHash() == null) {  // 소셜 회원은 비밀번호 없음
            throw new GeneralException(MemberErrorCode.PASSWORD_NOT_SUPPORTED);
        }

        if (!passwordEncoder.matches(request.currentPassword(), member.getPasswordHash())) {
            throw new GeneralException(MemberErrorCode.INVALID_CURRENT_PASSWORD);
        }

        member.changePassword(passwordEncoder.encode(request.newPassword()));
        refreshTokenService.revokeAll(memberId);  // 모든 기기에서 다시 로그인

    }

    private Member findMember(Long memberId) {  // 토큰은 유효하지만 회원이 없으면 다시 로그인 401
        return memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.UNAUTHORIZED));
    }

}
