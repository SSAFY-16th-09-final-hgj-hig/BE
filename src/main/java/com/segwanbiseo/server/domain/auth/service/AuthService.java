package com.segwanbiseo.server.domain.auth.service;

import com.segwanbiseo.server.domain.auth.dto.response.EmailAvailabilityResponse;

public interface AuthService {

    EmailAvailabilityResponse checkEmailAvailability(String email);

}
