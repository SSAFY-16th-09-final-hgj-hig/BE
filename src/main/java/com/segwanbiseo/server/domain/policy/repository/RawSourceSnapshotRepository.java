package com.segwanbiseo.server.domain.policy.repository;

import com.segwanbiseo.server.domain.policy.entity.source.RawSourceSnapshot;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RawSourceSnapshotRepository extends JpaRepository<RawSourceSnapshot, Long> {

    Optional<RawSourceSnapshot> findFirstByUrlAndContentHashOrderByIdAsc(String url, String contentHash);
}
