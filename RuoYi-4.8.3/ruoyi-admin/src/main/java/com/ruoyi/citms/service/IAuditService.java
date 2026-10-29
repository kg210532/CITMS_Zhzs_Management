package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.AuditChangeDetail;
import com.ruoyi.citms.domain.AuditFieldMeta;
import com.ruoyi.citms.domain.AuditRecord;

/**
 * 审核记录 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface IAuditService
{
    List<AuditRecord> selectAuditList(AuditRecord auditRecord);
    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行 */
    public List<AuditRecord> selectAuditListForExport(AuditRecord auditRecord);

    AuditRecord selectAuditById(AuditRecord auditRecord);

    int insertAudit(AuditRecord auditRecord);

    int updateAudit(AuditRecord auditRecord);

    int deleteAuditByIds(AuditRecord auditRecord);

    /** 提交：DRAFT -> PENDING（记录申请时间） */
    int submit(Long id);

    /**
     * R-08/R-09: 原子化 add+submit。创建 DRAFT 记录并立即提交为 PENDING。
     * 单事务保证：要么 add+submit 都成功，要么都不发生。
     *
     * @return 新记录的内部主键 id（供前端后续操作）
     */
    Long addAndSubmit(AuditRecord auditRecord);

    /** 审核通过：PENDING -> APPROVED，audit_result=PASS，记录审核人/时间 */
    int pass(Long id);

    /** 审核驳回：PENDING -> REJECTED，audit_result=REJECT，意见须≥10字 */
    int reject(Long id, String opinion);

    /**
     * 取某业务类型下可参与审核比对的字段清单（供前端动态渲染「填写新值」表单）。
     * P4 由 AuditFieldRegistry 硬编码提供，P10 改为读 citms_audit_key_field 配置表。
     */
    List<AuditFieldMeta> getAuditFields(String businessType);

    /**
     * 取某次审核的逐字段变更明细（前后值），供前端 ChangeCompare 对比展示。
     *
     * @param auditId 审核记录唯一标识（非内部主键）
     */
    List<AuditChangeDetail> getChangeDetails(String auditId);
}
