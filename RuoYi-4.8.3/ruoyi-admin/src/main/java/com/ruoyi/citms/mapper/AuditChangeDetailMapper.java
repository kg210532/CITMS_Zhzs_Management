package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.AuditChangeDetail;

/**
 * 审核变更明细 Mapper（CITMS）
 *
 * <p>对应表 citms_audit_change_detail。SQL 全部在
 * ruoyi-admin/src/main/resources/mapper/citms/AuditChangeDetailMapper.xml，
 * 因项目关闭了下划线转驼峰，必须显式 resultMap 逐列映射。</p>
 *
 * @author CITMS
 */
public interface AuditChangeDetailMapper
{
    /** 新增一条变更明细 */
    int insertAuditChangeDetail(AuditChangeDetail detail);

    /** 按 audit_id 取该审核的全部变更明细（供前端 ChangeCompare 展示） */
    List<AuditChangeDetail> selectByAuditId(@Param("auditId") String auditId);

    /** 审核通过后把该审核的变更明细统一置为已生效（is_effective） */
    int updateEffectiveByAuditId(@Param("auditId") String auditId);
}
