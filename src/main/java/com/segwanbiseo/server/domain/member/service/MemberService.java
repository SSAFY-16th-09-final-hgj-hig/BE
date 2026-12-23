package com.segwanbiseo.server.domain.member.service;

import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.request.PasswordChangeRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;

public interface MemberService {

    MemberResponse getMe(Long memberId);

    MemberResponse updateMe(Long memberId, MemberUpdateRequest request);

    void changePassword(Long memberId, PasswordChangeRequest request);

}
