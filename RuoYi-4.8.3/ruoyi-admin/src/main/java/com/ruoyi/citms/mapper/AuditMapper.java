package com.ruoyi.citms.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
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

    /**
     * P11-1：审核结果的条件更新（DB 级 CAS）。
     *
     * <p>WHERE 额外带上 {@code status = 'PENDING'}，由数据库保证「只有第一个把
     * 记录从 PENDING 改走的请求生效」。返回 0 表示该记录已被他人审核（或已非 PENDING），
     * 调用方必须立即抛异常回滚，禁止继续写回主表 / 回流状态。</p>
     *
     * <p>不为此新增 version 列：status 本身就是 CAS 标记，零 DDL。</p>
     */
    int updateAuditStatusCas(AuditRecord auditRecord);

    /** 逻辑删除（仅未审批通过的记录可被删除，已通过的留痕） */
    int deleteAuditByIds(Long[] ids);

    /**
     * 超时提醒：取申请时间早于 beforeTime、且仍为 PENDING 的审核记录。
     * 注意走不带数据权限的查询——定时任务无登录上下文（Shiro 拿不到用户），
     * 若走 dataScope 会因 params.dataScope 为空导致 SQL 拼接异常。
     */
    List<AuditRecord> selectPendingTimeout(@Param("beforeTime") Date beforeTime);
}
