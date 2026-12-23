package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;
import com.segwanbiseo.server.domain.auth.exception.AuthErrorCode;
import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.GeneralException;
import com.segwanbiseo.server.global.security.jwt.JwtProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

/**
 * 비밀번호 확인(BCrypt)은 일부러 느린 계산이라, 로그인·가입·탈퇴 철회는 클래스에 트랜잭션을 걸지 않는다.
 * BCrypt 는 트랜잭션 밖에서 하고 DB 쓰기만 짧은 트랜잭션으로 묶어, 계산하는 동안 DB 커넥션을 잡고 있지 않게 한다.
 */
@Service
public class AuthServiceImpl implements AuthService {

    private static final int MIN_NICKNAME_LENGTH = 2;
    private static final int MAX_NICKNAME_LENGTH = 12;
    private static final String DEFAULT_KAKAO_NICKNAME = "카카오회원";

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;
    private final String dummyPasswordHash;  // 더미 해시로 타이밍 공격 방어
    private final TransactionTemplate transaction;  // BCrypt 를 뺀 DB 쓰기만 묶는다

    public AuthServiceImpl(
        MemberRepository memberRepository,
        PasswordEncoder passwordEncoder,
        JwtProvider jwtProvider,
        RefreshTokenService refreshTokenService,
        PlatformTransactionManager transactionManager
    ) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.refreshTokenService = refreshTokenService;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());  // 더미 해시 계산을 위해 생성자 직접 구현
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    @Transactional(readOnly = true)
    public EmailAvailabilityResponse checkEmailAvailability(String email) {
        boolean exists = memberRepository.existsByEmail(normalizeEmail(email));

        return new EmailAvailabilityResponse(!exists);
    }

    @Override  // 트랜잭션은 회원·토큰 저장에만 건다 (BCrypt 계산 중 커넥션 점유 방지)
    public AuthTokens signup(SignupRequest request) {
        String email = normalizeEmail(request.email());

        if (memberRepository.existsByEmail(email)) {  // 1차 검사: 일반적인 중복 409 (BCrypt 전에 걸러 계산 낭비 방지)
            throw new GeneralException(AuthErrorCode.DUPLICATED_EMAIL);
        }

        String passwordHash = passwordEncoder.encode(request.password());  // 평문 저장 방지. 트랜잭션 밖에서 계산

        return transaction.execute(status -> {
            Member member = Member.builder()
                .email(email)
                .passwordHash(passwordHash)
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

            // 가입 후 바로 로그인 처리 (회원과 토큰을 함께 저장)
            return issueTokens(member);
        });
    }

    @Override  // 회원 조회와 토큰 저장이 각각 짧은 트랜잭션으로 돈다. BCrypt 는 그 사이에 트랜잭션 없이 계산
    public AuthTokens login(LoginRequest request) {
        Member member = findByCredentials(request);

        if (member.isWithdrawn()) {  // 비밀번호가 맞은 사람에게만 탈퇴 상태 전달
            throw new GeneralException(AuthErrorCode.WITHDRAWN_MEMBER);
        }

        return issueTokens(member);
    }

    @Override  // 본인 확인(BCrypt)은 트랜잭션 밖, 회원 상태 복구와 토큰 저장만 함께 묶는다
    public AuthTokens cancelWithdrawal(LoginRequest request) {
        Long memberId = findByCredentials(request).getId();

        return transaction.execute(status -> restore(memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(AuthErrorCode.INVALID_CREDENTIALS))));
    }

    @Override
    @Transactional  // 첫 로그인이면 회원 저장, Refresh Token 저장
    public AuthTokens loginWithKakao(String providerUserId, String nickname) {
        Member member = memberRepository.findByAuthProviderAndProviderUserId(AuthProvider.KAKAO, providerUserId)
            .orElseGet(() -> memberRepository.saveAndFlush(Member.builder()  // 동시 첫 로그인을 유니크 제약 위반으로 방지
                .nickname(toNickname(nickname))
                .authProvider(AuthProvider.KAKAO)
                .providerUserId(providerUserId)
                .build()
            ));

        if (member.isWithdrawn()) {
            throw new GeneralException(AuthErrorCode.WITHDRAWN_MEMBER);
        }

        return issueTokens(member);
    }

    @Override
    @Transactional  // 회원 상태 복구, Refresh Token 저장
    public AuthTokens cancelWithdrawalWithKakao(String providerUserId) {
        Member member = memberRepository.findByAuthProviderAndProviderUserId(AuthProvider.KAKAO, providerUserId)
            .orElseThrow(() -> new GeneralException(AuthErrorCode.NOT_WITHDRAWN_MEMBER));  // 철회에서는 자동 가입하지 않음

        return restore(member);
    }

    @Override
    @Transactional(noRollbackFor = GeneralException.class)  // 재사용 탐지(탈취 공격)로 폐기한 내용 롤백 방지
    public AuthTokens reissue(String refreshToken) {
        Member member = refreshTokenService.consume(refreshToken);

        if (member.isWithdrawn()) {
            throw new GeneralException(AuthErrorCode.WITHDRAWN_MEMBER);
        }

        return issueTokens(member);  // 두 토큰 모두 새로 발급
    }

    @Override
    @Transactional  // Refresh Token 폐기
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private Member findByCredentials(LoginRequest request) {  // 로그인, 탈퇴 철회에서 같은 방식으로 본인 확인
        Member member = memberRepository.findByEmail(normalizeEmail(request.email()))
            .filter(found -> found.getPasswordHash() != null)  // 소셜 계정은 비밀번호 없음
            .orElse(null);

        String hash = (member != null) ? member.getPasswordHash() : dummyPasswordHash;  // 회원이 없어도 BCrypt를 한 번 실행 -> 응답 시간으로 가입 여부를 알아낼 수 없게 방어
        boolean matched = passwordEncoder.matches(request.password(), hash);

        if (member == null || !matched) {  // 없는 이메일과 틀린 비밀번호 구분 안함
            throw new GeneralException(AuthErrorCode.INVALID_CREDENTIALS);
        }

        return member;
    }

    private AuthTokens restore(Member member) {
        if (!member.isWithdrawn()) {
            throw new GeneralException(AuthErrorCode.NOT_WITHDRAWN_MEMBER);
        }

        if (!member.isWithdrawalCancelable(LocalDateTime.now())) {
            throw new GeneralException(AuthErrorCode.WITHDRAWAL_CANCEL_EXPIRED);
        }

        member.cancelWithdrawal();

        return issueTokens(member);  // 본인 확인을 마쳤으므로 바로 로그인 처리
    }

    private AuthTokens issueTokens(Member member) {
        String accessToken = jwtProvider.createAccessToken(member.getId(), member.getRole());
        String refreshToken = refreshTokenService.issue(member);

        return new AuthTokens(accessToken, refreshToken);
    }

    private static String toNickname(String nickname) {  // 카카오 닉네임을 우리 규칙(2~12자)에 맞춤
        String trimmed = (nickname == null) ? "" : nickname.strip();

        if (trimmed.length() > MAX_NICKNAME_LENGTH) {
            int end = Character.isHighSurrogate(trimmed.charAt(MAX_NICKNAME_LENGTH - 1))  // 이모지가 반으로 잘리는 문제 방지
                ? MAX_NICKNAME_LENGTH - 1 : MAX_NICKNAME_LENGTH;
            trimmed = trimmed.substring(0, end).strip();
        }

        return (trimmed.length() < MIN_NICKNAME_LENGTH) ? DEFAULT_KAKAO_NICKNAME : trimmed;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);  // 앞뒤 공백 제거 +  소문자 통일
    }

}
