package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 审核记录（CITMS 业务实体，PRD 6.1.9）
 *
 * <p>对应表 citms_audit_record。工作流状态机：
 * DRAFT（草稿）→ 申请人提交 → PENDING（待审核）→ 审核员 通过(APPROVED) / 驳回(REJECTED)。
 * 继承 BaseEntity 复用公共审计字段与数据权限 params；dept_id / user_id 为数据权限过滤专用列
 * （归属口径=申请人 applicant_id 的部门）。change_detail 记录 ADD/UPDATE 类申请的变更说明。</p>
 *
 * @author CITMS
 */
public class AuditRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 审核记录唯一标识 */
    @Excel(name = "审核编号")
    private String auditId;

    /** 业务数据内部ID */
    @Excel(name = "业务ID")
    private Long businessId;

    /** 业务类型(字典:citms_business_type) */
    @Excel(name = "业务类型")
    private String businessType;

    /** 申请原因 */
    @Excel(name = "申请原因")
    private String applyReason;

    /** 变更明细(ADD/UPDATE 申请说明) */
    @Excel(name = "变更明细")
    private String changeDetail;

    /** 申请人提交的新值(JSON: {字段名: 新值})，P4 diff/写回的输入源，不导出 */
    private String proposedData;

    /** 申请人提交的原始值(JSON: {字段名: 旧值})，作为diff基线，不导出 */
    private String originalData;

    /** 申请类型(字典:citms_apply_type) */
    @Excel(name = "申请类型")
    private String applyType;

    /** 申请人ID */
    private Long applicantId;

    /**
     * 申请人姓名（R2 P2-3 / 3-C）
     *
     * <p>由 LEFT JOIN sys_user 取 sys_user.user_name（系统内的中文姓名，如「信息上报员」）；
     * 用户已删除/查不到时，Service 层回落为「已注销用户(原ID:xxx)」。</p>
     */
    @Excel(name = "申请人")
    private String applicantName;

    /** 申请时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "申请时间", width = 20, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date applyTime;

    /** 审核人ID */
    @Excel(name = "审核人ID")
    private Long auditorId;

    /** 审核时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "审核时间", width = 20, dateFormat = "yyyy-MM-dd HH:mm:ss")
    private Date auditTime;

    /** 审核结果(字典:citms_audit_result) */
    @Excel(name = "审核结果")
    private String auditResult;

    /** 审核意见(驳回≥10字) */
    @Excel(name = "审核意见")
    private String auditOpinion;

    /** 审核状态(字典:citms_audit_status) */
    @Excel(name = "状态")
    private String status;

    /** 逻辑删除 0否1是 */
    private Integer isDeleted;

    /** 数据权限：申请人部门ID */
    private Long deptId;

    /** 数据权限：申请人用户ID */
    private Long userId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAuditId() { return auditId; }
    public void setAuditId(String auditId) { this.auditId = auditId; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getApplyReason() { return applyReason; }
    public void setApplyReason(String applyReason) { this.applyReason = applyReason; }
    public String getChangeDetail() { return changeDetail; }
    public void setChangeDetail(String changeDetail) { this.changeDetail = changeDetail; }
    public String getProposedData() { return proposedData; }
    public void setProposedData(String proposedData) { this.proposedData = proposedData; }
    public String getOriginalData() { return originalData; }
    public void setOriginalData(String originalData) { this.originalData = originalData; }
    public String getApplyType() { return applyType; }
    public void setApplyType(String applyType) { this.applyType = applyType; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public Date getApplyTime() { return applyTime; }
    public void setApplyTime(Date applyTime) { this.applyTime = applyTime; }
    public Long getAuditorId() { return auditorId; }
    public void setAuditorId(Long auditorId) { this.auditorId = auditorId; }
    public Date getAuditTime() { return auditTime; }
    public void setAuditTime(Date auditTime) { this.auditTime = auditTime; }
    public String getAuditResult() { return auditResult; }
    public void setAuditResult(String auditResult) { this.auditResult = auditResult; }
    public String getAuditOpinion() { return auditOpinion; }
    public void setAuditOpinion(String auditOpinion) { this.auditOpinion = auditOpinion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    @Override
    public String toString() {
        return "AuditRecord{id=" + id + ", auditId=" + auditId + ", businessType=" + businessType
                + ", applyType=" + applyType + ", applicantId=" + applicantId + ", status=" + status
                + ", auditResult=" + auditResult + ", deptId=" + deptId + ", userId=" + userId + "}";
    }
}
