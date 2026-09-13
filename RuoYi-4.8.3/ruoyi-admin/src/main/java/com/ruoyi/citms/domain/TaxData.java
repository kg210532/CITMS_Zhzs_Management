package com.ruoyi.citms.domain;

import java.math.BigDecimal;
import java.util.Date;
import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 税务数据（CITMS 业务实体）
 *
 * <p>对应表 citms_tax_data。金额单位恒为「万元」。继承 BaseEntity，复用公共审计字段与
 * 数据权限 params；dept_id / user_id 为数据权限过滤专用列。
 * 业务上以 (tax_id_number, tax_period, tax_type) 三元组唯一（uk_tax_triple，D-05）。</p>
 *
 * @author CITMS
 */
public class TaxData extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 业务唯一标识（UUID） */
    private String taxId;

    /** 关联企业主数据ID */
    @Excel(name = "企业ID")
    private Long enterpriseId;

    /** 纳税人名称 */
    @Excel(name = "纳税人名称")
    private String enterpriseName;

    /** 纳税人识别代码(统一社会信用代码)，三元组之一 */
    @Excel(name = "纳税人识别号")
    private String taxIdNumber;

    /** 税款所属期 YYYY-MM，三元组之一 */
    @Excel(name = "税款所属期")
    private String taxPeriod;

    /** 税种(字典:citms_tax_type)，三元组之一 */
    @Excel(name = "税种")
    private String taxType;

    /** 实缴金额(万元) */
    @Excel(name = "实缴金额(万元)")
    private BigDecimal taxAmount;

    /** 区县级金额(万元) */
    @Excel(name = "区县级金额(万元)")
    private BigDecimal districtAmount;

    /** 纳税年度 */
    @Excel(name = "纳税年度")
    private Integer taxYear;

    /** 纳税月份1-12 */
    @Excel(name = "纳税月份")
    private Integer taxMonth;

    /** 上报人ID→sys_user */
    @Excel(name = "上报人ID")
    private Long reporterId;

    /** 上报时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "上报时间", width = 20, dateFormat = "yyyy-MM-dd")
    private Date reportTime;

    /** 审核状态(字典:citms_audit_status) */
    @Excel(name = "审核状态")
    private String auditStatus;

    /** 是否归档 0否1是 */
    private Integer isArchived;

    /** 逻辑删除 0否1是 */
    private Integer isDeleted;

    /** 数据权限：上报人部门ID */
    private Long deptId;

    /** 数据权限：上报人用户ID（与 reporter_id 取值一致） */
    private Long userId;

    /** 乐观锁版本号（P5-修复②：并发更新检测，update 时 version = version + 1） */
    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTaxId() { return taxId; }
    public void setTaxId(String taxId) { this.taxId = taxId; }
    public Long getEnterpriseId() { return enterpriseId; }
    public void setEnterpriseId(Long enterpriseId) { this.enterpriseId = enterpriseId; }
    public String getEnterpriseName() { return enterpriseName; }
    public void setEnterpriseName(String enterpriseName) { this.enterpriseName = enterpriseName; }
    public String getTaxIdNumber() { return taxIdNumber; }
    public void setTaxIdNumber(String taxIdNumber) { this.taxIdNumber = taxIdNumber; }
    public String getTaxPeriod() { return taxPeriod; }
    public void setTaxPeriod(String taxPeriod) { this.taxPeriod = taxPeriod; }
    public String getTaxType() { return taxType; }
    public void setTaxType(String taxType) { this.taxType = taxType; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getDistrictAmount() { return districtAmount; }
    public void setDistrictAmount(BigDecimal districtAmount) { this.districtAmount = districtAmount; }
    public Integer getTaxYear() { return taxYear; }
    public void setTaxYear(Integer taxYear) { this.taxYear = taxYear; }
    public Integer getTaxMonth() { return taxMonth; }
    public void setTaxMonth(Integer taxMonth) { this.taxMonth = taxMonth; }
    public Long getReporterId() { return reporterId; }
    public void setReporterId(Long reporterId) { this.reporterId = reporterId; }
    public Date getReportTime() { return reportTime; }
    public void setReportTime(Date reportTime) { this.reportTime = reportTime; }
    public String getAuditStatus() { return auditStatus; }
    public void setAuditStatus(String auditStatus) { this.auditStatus = auditStatus; }
    public Integer getIsArchived() { return isArchived; }
    public void setIsArchived(Integer isArchived) { this.isArchived = isArchived; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("taxId", getTaxId())
            .append("enterpriseName", getEnterpriseName())
            .append("taxIdNumber", getTaxIdNumber())
            .append("taxPeriod", getTaxPeriod())
            .append("taxType", getTaxType())
            .append("taxAmount", getTaxAmount())
            .append("districtAmount", getDistrictAmount())
            .append("taxYear", getTaxYear())
            .append("taxMonth", getTaxMonth())
            .append("reporterId", getReporterId())
            .append("deptId", getDeptId())
            .append("userId", getUserId())
            .append("auditStatus", getAuditStatus())
            .append("createBy", getCreateBy())
            .append("createTime", getCreateTime())
            .append("updateBy", getUpdateBy())
            .append("updateTime", getUpdateTime())
            .toString();
    }
}
