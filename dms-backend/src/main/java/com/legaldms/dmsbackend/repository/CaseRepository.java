package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.CaseFile;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CaseRepository extends JpaRepository<CaseFile, UUID>, JpaSpecificationExecutor<CaseFile> {

    boolean existsByCaseNumberIgnoreCase(String caseNumber);
}
