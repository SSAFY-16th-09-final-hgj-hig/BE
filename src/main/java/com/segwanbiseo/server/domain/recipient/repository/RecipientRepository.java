package com.segwanbiseo.server.domain.recipient.repository;

import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientRepository extends JpaRepository<Recipient, Long> {

    // 소유권 검증: 본인 수취자가 아니면 조회되지 않는다
    Optional<Recipient> findByIdAndMemberIdAndDeletedAtIsNull(Long id, Long memberId);

    // 본인 수취자가 먼저, 이후 등록순
    List<Recipient> findAllByMemberIdAndDeletedAtIsNullOrderByIsSelfDescIdAsc(Long memberId);

    Optional<Recipient> findFirstByMemberIdAndNameAndDeletedAtIsNullOrderByIdAsc(Long memberId, String name);

    boolean existsByMemberIdAndNameAndDeletedAtIsNull(Long memberId, String name);

    boolean existsByMemberIdAndIsSelfTrueAndDeletedAtIsNull(Long memberId);

    Optional<Recipient> findByMemberIdAndIsSelfTrueAndDeletedAtIsNull(Long memberId);
}
