package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.AuditRecord;

/**
 * 审核记录 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface IAuditService
{
    List<AuditRecord> selectAuditList(AuditRecord auditRecord);

    AuditRecord selectAuditById(Long id);

    int insertAudit(AuditRecord auditRecord);

    int updateAudit(AuditRecord auditRecord);

    int deleteAuditByIds(String ids);

    /** 提交：DRAFT -> PENDING（记录申请时间） */
    int submit(Long id);

    /** 审核通过：PENDING -> APPROVED，audit_result=PASS，记录审核人/时间 */
    int pass(Long id);

    /** 审核驳回：PENDING -> REJECTED，audit_result=REJECT，意见须≥10字 */
    int reject(Long id, String opinion);
}
