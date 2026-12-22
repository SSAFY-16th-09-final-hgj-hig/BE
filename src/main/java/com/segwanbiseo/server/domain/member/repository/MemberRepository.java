package com.segwanbiseo.server.domain.member.repository;

import com.segwanbiseo.server.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);  // 탈퇴 유예 계정도 중복 판정
}
