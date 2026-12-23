package com.segwanbiseo.server.domain.member.repository;

import com.segwanbiseo.server.domain.member.entity.AuthProvider;
import com.segwanbiseo.server.domain.member.entity.Member;
import com.segwanbiseo.server.domain.member.entity.MemberStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    boolean existsByIdAndStatus(Long id, MemberStatus status);  // 요청마다 이용 가능한 회원인지 확인
    boolean existsByEmail(String email);  // 탈퇴 유예 계정도 중복 판정
    Optional<Member> findByEmail(String email);  // 이메일 회원 조회
    Optional<Member> findByAuthProviderAndProviderUserId(AuthProvider authProvider, String providerUserId);  // 소셜 회원 조회

    // 같은 회원의 동시 요청을 한 줄로 세울 때 사용. 트랜잭션이 끝날 때까지 다른 요청은 기다린다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select member from Member member where member.id = :memberId")
    Optional<Member> findByIdForUpdate(@Param("memberId") Long memberId);

}
