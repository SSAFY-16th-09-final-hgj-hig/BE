package com.segwanbiseo.server.global.security;

import com.segwanbiseo.server.domain.member.entity.Role;

public record AuthMember(Long memberId, Role role) {  // principal (인증된 요청)
}
