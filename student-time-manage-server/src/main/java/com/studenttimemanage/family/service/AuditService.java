package com.studenttimemanage.family.service;

import com.studenttimemanage.family.repository.FamilyRepository;
import org.springframework.stereotype.Service;

/** 操作审计写入，供成员变更、审核、兑现、发放等高风险动作留痕。 */
@Service
public class AuditService {

    private final FamilyRepository familyRepository;

    public AuditService(FamilyRepository familyRepository) {
        this.familyRepository = familyRepository;
    }

    public void record(long familyId, Long operatorId, String action, String targetType,
                        Long targetId, String detail) {
        familyRepository.insertAudit(familyId, operatorId, action, targetType, targetId, detail);
    }
}
