package com.segwanbiseo.server.domain.policy.storage;

import org.springframework.data.jpa.repository.JpaRepository;

interface RawSourceContentRepository extends JpaRepository<RawSourceContent, String> {
}
