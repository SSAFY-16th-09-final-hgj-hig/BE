package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.request.LoginRequest;
import com.segwanbiseo.server.domain.auth.dto.request.SignupRequest;
import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;
import com.segwanbiseo.server.domain.auth.dto.response.TokenResponse;

public interface AuthService {

    EmailAvailabilityResponse checkEmailAvailability(String email);

    TokenResponse signup(SignupRequest request);
    TokenResponse login(LoginRequest request);
}
