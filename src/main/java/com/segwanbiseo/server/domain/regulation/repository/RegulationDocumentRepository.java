package com.segwanbiseo.server.domain.regulation.repository;

import com.segwanbiseo.server.domain.regulation.entity.RegulationDocument;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegulationDocumentRepository extends JpaRepository<RegulationDocument, Long> {

    Optional<RegulationDocument> findFirstByTitleOrderByIdAsc(String title);
}
