package com.segwanbiseo.server.domain.auth.repository;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @EntityGraph(attributePaths = "member")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("update RefreshToken token set token.revoked = true where token.id = :id and token.revoked = false")
    int revokeIfActive(@Param("id") Long id);  // 바뀐 행 수 (1: 내가 폐기, 0: 다른 요청이 먼저 폐기)

    @Modifying
    @Query("update RefreshToken token set token.revoked = true where token.member.id = :memberId and token.revoked = false")
    int revokeAllByMemberId(@Param("memberId") Long memberId);

}
