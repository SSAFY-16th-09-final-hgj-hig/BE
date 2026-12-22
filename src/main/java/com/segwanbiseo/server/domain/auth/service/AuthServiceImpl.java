package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;
import com.segwanbiseo.server.domain.auth.dto.response.TokenResponse;
import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

    @Override
    public EmailAvailabilityResponse checkEmailAvailability(String email) {
        boolean exists = memberRepository.existsByEmail(normalizeEmail(email));

        return new EmailAvailabilityResponse(!exists);
    }

    @Override
    @Transactional  // 회원 저장
    public TokenResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.email());

        if (memberRepository.existsByEmail(email)) {  // 1차 검사: 일반적인 중복 409
            throw new GeneralException(AuthErrorCode.DUPLICATED_EMAIL);
        }

        Member member = Member.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(request.password()))  // 평문 저장 방지
            .nickname(request.nickname())
            .authProvider(AuthProvider.LOCAL)
            .residenceCountry(request.residenceCountry())
            .preferredCurrency(request.preferredCurrency())
            .build();

        try {
            memberRepository.saveAndFlush(member);  // 2차 검사: 동시 가입은 DB 유니크 제약이 방지
        }
        catch (DataIntegrityViolationException e) {
            throw new GeneralException(AuthErrorCode.DUPLICATED_EMAIL);
        }

        // 가입 후 바로 로그인 처리
        return TokenResponse.bearer(jwtProvider.createAccessToken(member.getId(), member.getRole()));
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);  // 앞뒤 공백 제거 +  소문자 통일
    }

}
