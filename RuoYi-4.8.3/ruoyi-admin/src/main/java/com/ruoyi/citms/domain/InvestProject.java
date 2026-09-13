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
 * 招商引资项目（CITMS 业务实体）
 *
 * <p>对应表 citms_investment_project。所有金额单位恒为「万元」（与 PRD/技术方案 D-01 一致）。
 * 继承 RuoYi BaseEntity，复用 createBy/createTime/updateBy/updateTime/params 等公共字段与数据权限 params。</p>
 *
 * <p>说明：
 * <ul>
 *   <li>dept_id / user_id 为数据权限过滤专用列，不参与业务语义（user_id 与 reporter_id 取值一致，专供 DataScopeAspect 切面拼接 SQL）。</li>
 *   <li>is_completed / is_intended_contract 用 Integer(0/1) 持久化，前端以 el-switch 的 active-value/inactive-value 绑定。</li>
 * </ul>
 *
 * @author CITMS
 */
public class InvestProject extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 业务唯一标识（UUID） */
    private String projectId;

    /** 项目名称 */
    @Excel(name = "项目名称")
    private String projectName;

    /** 项目编号 ZS+YYYYMMDD+4位 */
    @Excel(name = "项目编号")
    private String projectCode;

    /** 签约时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    @Excel(name = "签约时间", width = 20, dateFormat = "yyyy-MM-dd")
    private Date signTime;

    /** 公司名称 */
    @Excel(name = "公司名称")
    private String companyName;

    /** 投资方名称 */
    @Excel(name = "投资方名称")
    private String investorName;

    /** 行业类别(字典:citms_industry) */
    @Excel(name = "行业类别")
    private String industryType;

    /** 投资金额(万元) */
    @Excel(name = "投资金额(万元)")
    private BigDecimal investmentAmount;

    /** 建设单位已收项目款(万元) */
    @Excel(name = "已收项目款(万元)")
    private BigDecimal receivedAmount;

    /** 建设单位已付项目款(万元) */
    @Excel(name = "已付项目款(万元)")
    private BigDecimal paidAmount;

    /** 项目总体概况 */
    @Excel(name = "项目概况")
    private String projectContent;

    /** 所在街道 */
    @Excel(name = "所在街道")
    private String projectAddress;

    /** 所在区域(字典:citms_area) */
    @Excel(name = "所在区域")
    private String area;

    /** 邮编 */
    @Excel(name = "邮编")
    private String postalCode;

    /** 建设单位全称 */
    @Excel(name = "建设单位")
    private String constructionUnitName;

    /** 财务负责人 */
    @Excel(name = "财务负责人")
    private String financePerson;

    /** 财务负责人联系电话 */
    @Excel(name = "财务电话")
    private String financePhone;

    /** 项目负责人（PRD 第 1 组） */
    @Excel(name = "项目负责人")
    private String contactPerson;

    /** 项目负责人联系方式（PRD 第 1 组） */
    @Excel(name = "负责人联系方式")
    private String contactPhone;

    /** 开户银行 */
    @Excel(name = "开户银行")
    private String bankName;

    /** 银行账号 */
    @Excel(name = "银行账号")
    private String bankAccount;

    /** 发票抬头 */
    @Excel(name = "发票抬头")
    private String invoiceTitle;

    /** 协议约定考核指标与招商政策 */
    @Excel(name = "协议约定")
    private String agreementContent;

    /** 是否拟签订合同建设项目 0否1是 */
    @Excel(name = "拟签合同", readConverterExp = "0=否,1=是")
    private Integer isIntendedContract;

    /** 录入单位(字典:citms_input_unit) */
    @Excel(name = "录入单位")
    private String inputUnit;

    /** 总承包单位项目负责人 */
    @Excel(name = "总承包负责人")
    private String generalContractorPerson;

    /** 形象进度 */
    @Excel(name = "形象进度")
    private String generalContractorProgress;

    /** 总承包单位合同额(万元) */
    @Excel(name = "总包合同额(万元)")
    private BigDecimal generalContractorContract;

    /** 总承包单位已收项目款(万元) */
    @Excel(name = "总包已收(万元)")
    private BigDecimal generalContractorReceived;

    /** 总承包单位已付项目款(万元) */
    @Excel(name = "总包已付(万元)")
    private BigDecimal generalContractorPaid;

    /** 总承包录入单位 */
    @Excel(name = "总包录入单位")
    private String generalContractorInputUnit;

    /** 工程进展投资金额(万元) */
    @Excel(name = "工程进展投资(万元)")
    private BigDecimal progressInvestment;

    /** 项目完工情况 0否1是 */
    @Excel(name = "是否完工", readConverterExp = "0=否,1=是")
    private Integer isCompleted;

    /** 项目状态(字典:citms_inv_status) */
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

    /** R-14: 乐观锁版本号 */
    private Integer version;

    /** 数据权限：上报人部门ID */
    private Long deptId;

    /** 数据权限：上报人用户ID（与 reporter_id 取值一致） */
    private Long userId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String projectCode) { this.projectCode = projectCode; }

    public Date getSignTime() { return signTime; }
    public void setSignTime(Date signTime) { this.signTime = signTime; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getInvestorName() { return investorName; }
    public void setInvestorName(String investorName) { this.investorName = investorName; }

    public String getIndustryType() { return industryType; }
    public void setIndustryType(String industryType) { this.industryType = industryType; }

    public BigDecimal getInvestmentAmount() { return investmentAmount; }
    public void setInvestmentAmount(BigDecimal investmentAmount) { this.investmentAmount = investmentAmount; }

    public BigDecimal getReceivedAmount() { return receivedAmount; }
    public void setReceivedAmount(BigDecimal receivedAmount) { this.receivedAmount = receivedAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public String getProjectContent() { return projectContent; }
    public void setProjectContent(String projectContent) { this.projectContent = projectContent; }

    public String getProjectAddress() { return projectAddress; }
    public void setProjectAddress(String projectAddress) { this.projectAddress = projectAddress; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }

    public String getConstructionUnitName() { return constructionUnitName; }
    public void setConstructionUnitName(String constructionUnitName) { this.constructionUnitName = constructionUnitName; }

    public String getFinancePerson() { return financePerson; }
    public void setFinancePerson(String financePerson) { this.financePerson = financePerson; }

    public String getFinancePhone() { return financePhone; }
    public void setFinancePhone(String financePhone) { this.financePhone = financePhone; }

    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }

    public String getBankAccount() { return bankAccount; }
    public void setBankAccount(String bankAccount) { this.bankAccount = bankAccount; }

    public String getInvoiceTitle() { return invoiceTitle; }
    public void setInvoiceTitle(String invoiceTitle) { this.invoiceTitle = invoiceTitle; }

    public String getAgreementContent() { return agreementContent; }
    public void setAgreementContent(String agreementContent) { this.agreementContent = agreementContent; }

    public Integer getIsIntendedContract() { return isIntendedContract; }
    public void setIsIntendedContract(Integer isIntendedContract) { this.isIntendedContract = isIntendedContract; }

    public String getInputUnit() { return inputUnit; }
    public void setInputUnit(String inputUnit) { this.inputUnit = inputUnit; }

    public String getGeneralContractorPerson() { return generalContractorPerson; }
    public void setGeneralContractorPerson(String generalContractorPerson) { this.generalContractorPerson = generalContractorPerson; }

    public String getGeneralContractorProgress() { return generalContractorProgress; }
    public void setGeneralContractorProgress(String generalContractorProgress) { this.generalContractorProgress = generalContractorProgress; }

    public BigDecimal getGeneralContractorContract() { return generalContractorContract; }
    public void setGeneralContractorContract(BigDecimal generalContractorContract) { this.generalContractorContract = generalContractorContract; }

    public BigDecimal getGeneralContractorReceived() { return generalContractorReceived; }
    public void setGeneralContractorReceived(BigDecimal generalContractorReceived) { this.generalContractorReceived = generalContractorReceived; }

    public BigDecimal getGeneralContractorPaid() { return generalContractorPaid; }
    public void setGeneralContractorPaid(BigDecimal generalContractorPaid) { this.generalContractorPaid = generalContractorPaid; }

    public String getGeneralContractorInputUnit() { return generalContractorInputUnit; }
    public void setGeneralContractorInputUnit(String generalContractorInputUnit) { this.generalContractorInputUnit = generalContractorInputUnit; }

    public BigDecimal getProgressInvestment() { return progressInvestment; }
    public void setProgressInvestment(BigDecimal progressInvestment) { this.progressInvestment = progressInvestment; }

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

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    @Override
    public String toString() {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("projectId", getProjectId())
            .append("projectName", getProjectName())
            .append("projectCode", getProjectCode())
            .append("industryType", getIndustryType())
            .append("investmentAmount", getInvestmentAmount())
            .append("projectAddress", getProjectAddress())
            .append("area", getArea())
            .append("financePerson", getFinancePerson())
            .append("inputUnit", getInputUnit())
            .append("generalContractorPerson", getGeneralContractorPerson())
            .append("generalContractorContract", getGeneralContractorContract())
            .append("progressInvestment", getProgressInvestment())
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
