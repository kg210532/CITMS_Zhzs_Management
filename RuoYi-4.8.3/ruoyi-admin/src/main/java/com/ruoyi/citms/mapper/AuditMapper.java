package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.AuditRecord;

/**
 * 审核记录 Mapper（CITMS 业务）
 *
 * @author CITMS
 */
public interface AuditMapper
{
    /** 列表（带数据权限，别名 i + ${params.dataScope}） */
    List<AuditRecord> selectAuditList(AuditRecord auditRecord);

    /** 详情 */
    AuditRecord selectAuditById(Long id);

    /** 详情（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    AuditRecord selectAuditByIdAuth(AuditRecord auditRecord);

    /** 按 audit_id 查询 */
    AuditRecord selectAuditByAuditId(String auditId);

    /** 插入 */
    int insertAudit(AuditRecord auditRecord);

    /** 更新 */
    int updateAudit(AuditRecord auditRecord);

    /** 逻辑删除（仅未审批通过的记录可被删除，已通过的留痕） */
    int deleteAuditByIds(Long[] ids);
}
