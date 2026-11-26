package com.parking_service.parking_service.feedback;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseAttachmentRepository extends JpaRepository<CaseAttachment, Integer> {

    List<CaseAttachment> findBySupportCaseCaseIdOrderByAttachmentIdAsc(Integer caseId);

    List<CaseAttachment> findBySupportCaseCaseIdInOrderBySupportCaseCaseIdAscAttachmentIdAsc(List<Integer> caseIds);
}
