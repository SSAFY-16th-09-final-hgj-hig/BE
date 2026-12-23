package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;

public interface AuthService {

    EmailAvailabilityResponse checkEmailAvailability(String email);

    AuthTokens signup(SignupRequest request);
    AuthTokens login(LoginRequest request);
    AuthTokens loginWithKakao(String providerUserId, String nickname);
    AuthTokens cancelWithdrawal(LoginRequest request);
    AuthTokens cancelWithdrawalWithKakao(String providerUserId);
    AuthTokens reissue(String refreshToken);

    void logout(String refreshToken);
}
