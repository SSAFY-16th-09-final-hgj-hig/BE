package com.segwanbiseo.server.domain.member.repository;

import com.segwanbiseo.server.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByEmail(String email);  // 탈퇴 유예 계정도 중복 판정
    Optional<Member> findByEmail(String email);  // 이메일 회원 조회
}

