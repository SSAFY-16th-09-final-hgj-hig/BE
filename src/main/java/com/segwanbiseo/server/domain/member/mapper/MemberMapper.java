package com.segwanbiseo.server.domain.member.mapper;

import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.entity.Member;
import org.springframework.stereotype.Component;

@Component
public class MemberMapper {

    public MemberResponse toMemberResponse(Member member) {
        return MemberResponse.builder()
            .email(member.getEmail())
            .nickname(member.getNickname())
            .authProvider(member.getAuthProvider())
            .residenceCountry(member.getResidenceCountry())
            .preferredCurrency(member.getPreferredCurrency())
            .createdAt(member.getCreatedAt())
            .build();
    }

}
