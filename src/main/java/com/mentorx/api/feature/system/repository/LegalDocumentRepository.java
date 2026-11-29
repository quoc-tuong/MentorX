package com.mentorx.api.feature.system.repository;

import com.mentorx.api.feature.system.entity.LegalDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LegalDocumentRepository extends JpaRepository<LegalDocument, Integer> {

    Optional<LegalDocument> findByDocTypeAndIsCurrentTrue(String docType);

    Optional<LegalDocument> findByDocTypeAndVersion(String docType, String version);
}
