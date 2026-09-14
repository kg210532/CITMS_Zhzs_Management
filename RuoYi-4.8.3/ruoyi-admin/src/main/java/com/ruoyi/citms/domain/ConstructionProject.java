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
 * 建设项目（CITMS 业务实体）
 *
 * <p>对应表 citms_construction_project。金额单位恒为「万元」。继承 BaseEntity，
 * 复用公共审计字段与数据权限 params；dept_id / user_id 为数据权限过滤专用列。</p>
 *
 * @author CITMS
 */
public class ConstructionProject extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 业务唯一标识（UUID） */
    private String projectId;

    /** 项目名称 */
    @Excel(name = "项目名称")
    private String projectName;

    /** 项目编号 JS+YYYYMMDD+4位 */
    @Excel(name = "项目编号")
    private String projectCode;

    /** 所属招商父项ID */
    @Excel(name = "所属招商父项ID")
    private Long investmentProjectId;

    /** 所属招商父项名称（P7-6：列表展示用，来自 LEFT JOIN，非本表持久化列，不参与导入导出） */
    private String investProjectName;

    /** 建设单位已收项目款(万元) */
    @Excel(name = "已收项目款(万元)")
    private BigDecimal receivedAmount;

    /** 建设单位 */
    @Excel(name = "建设单位")
    private String constructionUnit;

    /** 所属街道 */
    @Excel(name = "所属街道")
    private String projectAddress;

    /** 项目总投资(万元) */
    @Excel(name = "项目总投资(万元)")
    private BigDecimal totalInvestment;

    /** 建设项目已付项目款(万元) */
    @Excel(name = "已付项目款(万元)")
    private BigDecimal paidAmount;

    /** 总承包单位 */
    @Excel(name = "总承包单位")
    private String generalContractor;

    /** 总承包单位合同额(万元) */
    @Excel(name = "总包合同额(万元)")
    private BigDecimal generalContractorContract;

    /** 总承包单位已收项目款(万元) */
    @Excel(name = "总包已收(万元)")
    private BigDecimal generalContractorReceived;

    /** 总承包单位已付项目款(万元) */
    @Excel(name = "总包已付(万元)")
    private BigDecimal generalContractorPaid;

    /** 录入单位(字典:citms_input_unit) */
    @Excel(name = "录入单位")
    private String inputUnit;

    /** 行业类型(D-19;有父项可从招商带入,无父手工填) */
    @Excel(name = "行业类型")
    private String industryType;

    /** 进度百分比(D-19;招商无对应字段,手工填) */
    @Excel(name = "进度百分比(%)")
    private BigDecimal progressPercent;

    /** 项目完工情况 0否1是 */
    @Excel(name = "是否完工", readConverterExp = "0=否,1=是")
    private Integer isCompleted;

    /** 项目状态(字典:citms_con_status) */
    @Excel(name = "项目状态")
    private String projectStatus;

    /** 进入暂停/搁置前的状态(D-02恢复用) */
    private String prevStatus;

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
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String projectCode) { this.projectCode = projectCode; }
    public Long getInvestmentProjectId() { return investmentProjectId; }
    public void setInvestmentProjectId(Long investmentProjectId) { this.investmentProjectId = investmentProjectId; }
    public String getInvestProjectName() { return investProjectName; }
    public void setInvestProjectName(String investProjectName) { this.investProjectName = investProjectName; }
    public BigDecimal getReceivedAmount() { return receivedAmount; }
    public void setReceivedAmount(BigDecimal receivedAmount) { this.receivedAmount = receivedAmount; }
    public String getConstructionUnit() { return constructionUnit; }
    public void setConstructionUnit(String constructionUnit) { this.constructionUnit = constructionUnit; }
    public String getProjectAddress() { return projectAddress; }
    public void setProjectAddress(String projectAddress) { this.projectAddress = projectAddress; }
    public BigDecimal getTotalInvestment() { return totalInvestment; }
    public void setTotalInvestment(BigDecimal totalInvestment) { this.totalInvestment = totalInvestment; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public String getGeneralContractor() { return generalContractor; }
    public void setGeneralContractor(String generalContractor) { this.generalContractor = generalContractor; }
    public BigDecimal getGeneralContractorContract() { return generalContractorContract; }
    public void setGeneralContractorContract(BigDecimal generalContractorContract) { this.generalContractorContract = generalContractorContract; }
    public BigDecimal getGeneralContractorReceived() { return generalContractorReceived; }
    public void setGeneralContractorReceived(BigDecimal generalContractorReceived) { this.generalContractorReceived = generalContractorReceived; }
    public BigDecimal getGeneralContractorPaid() { return generalContractorPaid; }
    public void setGeneralContractorPaid(BigDecimal generalContractorPaid) { this.generalContractorPaid = generalContractorPaid; }
    public String getInputUnit() { return inputUnit; }
    public void setInputUnit(String inputUnit) { this.inputUnit = inputUnit; }
    public String getIndustryType() { return industryType; }
    public void setIndustryType(String industryType) { this.industryType = industryType; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public Integer getIsCompleted() { return isCompleted; }
    public void setIsCompleted(Integer isCompleted) { this.isCompleted = isCompleted; }
    public String getProjectStatus() { return projectStatus; }
    public void setProjectStatus(String projectStatus) { this.projectStatus = projectStatus; }
    public String getPrevStatus() { return prevStatus; }
    public void setPrevStatus(String prevStatus) { this.prevStatus = prevStatus; }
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
            .append("projectId", getProjectId())
            .append("projectName", getProjectName())
            .append("projectCode", getProjectCode())
            .append("investmentProjectId", getInvestmentProjectId())
            .append("investProjectName", getInvestProjectName())
            .append("constructionUnit", getConstructionUnit())
            .append("projectAddress", getProjectAddress())
            .append("totalInvestment", getTotalInvestment())
            .append("industryType", getIndustryType())
            .append("progressPercent", getProgressPercent())
            .append("isCompleted", getIsCompleted())
            .append("projectStatus", getProjectStatus())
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
