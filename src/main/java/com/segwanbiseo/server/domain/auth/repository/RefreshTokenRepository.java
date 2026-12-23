package com.segwanbiseo.server.domain.auth.repository;

import com.segwanbiseo.server.domain.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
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

    // 만료된 토큰을 limit 건까지 지운다. 한 번에 다 지우면 잠금이 길어지므로 호출마다 짧은 트랜잭션으로 나눈다
    @Transactional
    @Modifying
    @Query(value = "delete from refresh_token where expires_at < :now limit :limit", nativeQuery = true)
    int deleteExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);

}
