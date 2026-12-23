package com.segwanbiseo.server.domain.member.service;

import com.segwanbiseo.server.domain.member.dto.request.MemberUpdateRequest;
import com.segwanbiseo.server.domain.member.dto.response.MemberResponse;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.mapper.MemberMapper;
import com.segwanbiseo.server.domain.member.repository.MemberRepository;
import com.segwanbiseo.server.global.exception.ErrorCode;
import com.segwanbiseo.server.global.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberServiceImpl implements MemberService {

    private final MemberRepository memberRepository;
    private final MemberMapper memberMapper;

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

    private Member findMember(Long memberId) {  // 토큰은 유효하지만 회원이 없으면 다시 로그인 401
        return memberRepository.findById(memberId)
            .orElseThrow(() -> new GeneralException(ErrorCode.UNAUTHORIZED));
    }

}
