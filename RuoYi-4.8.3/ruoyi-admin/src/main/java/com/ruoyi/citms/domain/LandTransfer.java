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
 * 土地出让（CITMS 业务实体）
 *
 * <p>对应表 citms_land_transfer。金额单位恒为「万元」，面积单位为「亩」。继承 BaseEntity，
 * 复用公共审计字段与数据权限 params；dept_id / user_id 为数据权限过滤专用列。</p>
 *
 * @author CITMS
 */
public class LandTransfer extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 业务唯一标识（UUID） */
    private String landId;

    /** 地块名称 */
    @Excel(name = "地块名称")
    private String plotName;

    /** 地块编号 TD+YYYYMMDD+4位 */
    @Excel(name = "地块编号")
    private String plotNumber;

    /** 所属建设项目ID */
    @Excel(name = "所属建设项目ID")
    private Long relatedProject;

    /** 地块性质(字典:citms_land_nature) */
    @Excel(name = "地块性质")
    private String landNature;

    /** 供地方式(字典:citms_supply_method) */
    @Excel(name = "供地方式")
    private String supplyMethod;

    /** 土地位置 */
    @Excel(name = "土地位置")
    private String landLocation;

    /** 土地面积(亩) */
    @Excel(name = "土地面积(亩)")
    private BigDecimal landArea;

    /** 土地受让单位 */
    @Excel(name = "土地受让单位")
    private String transferee;

    /** 预计拿地单位 */
    @Excel(name = "预计拿地单位")
    private String expectedTransferee;

    /** 土地出让总金额(万元) */
    @Excel(name = "出让总金额(万元)")
    private BigDecimal transactionPrice;

    /** 土地出让已缴纳金额(万元) */
    @Excel(name = "已缴纳金额(万元)")
    private BigDecimal paidAmount;

    /** 出让状态(字典:citms_land_transfer_status) */
    @Excel(name = "出让状态")
    private String transferStatus;

    /** 付款状态(字典:citms_payment_status) */
    @Excel(name = "付款状态")
    private String paymentStatus;

    /** 进入流拍前的状态 */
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
    public String getLandId() { return landId; }
    public void setLandId(String landId) { this.landId = landId; }
    public String getPlotName() { return plotName; }
    public void setPlotName(String plotName) { this.plotName = plotName; }
    public String getPlotNumber() { return plotNumber; }
    public void setPlotNumber(String plotNumber) { this.plotNumber = plotNumber; }
    public Long getRelatedProject() { return relatedProject; }
    public void setRelatedProject(Long relatedProject) { this.relatedProject = relatedProject; }
    public String getLandNature() { return landNature; }
    public void setLandNature(String landNature) { this.landNature = landNature; }
    public String getSupplyMethod() { return supplyMethod; }
    public void setSupplyMethod(String supplyMethod) { this.supplyMethod = supplyMethod; }
    public String getLandLocation() { return landLocation; }
    public void setLandLocation(String landLocation) { this.landLocation = landLocation; }
    public BigDecimal getLandArea() { return landArea; }
    public void setLandArea(BigDecimal landArea) { this.landArea = landArea; }
    public String getTransferee() { return transferee; }
    public void setTransferee(String transferee) { this.transferee = transferee; }
    public String getExpectedTransferee() { return expectedTransferee; }
    public void setExpectedTransferee(String expectedTransferee) { this.expectedTransferee = expectedTransferee; }
    public BigDecimal getTransactionPrice() { return transactionPrice; }
    public void setTransactionPrice(BigDecimal transactionPrice) { this.transactionPrice = transactionPrice; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public String getTransferStatus() { return transferStatus; }
    public void setTransferStatus(String transferStatus) { this.transferStatus = transferStatus; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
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
            .append("landId", getLandId())
            .append("plotName", getPlotName())
            .append("plotNumber", getPlotNumber())
            .append("landNature", getLandNature())
            .append("supplyMethod", getSupplyMethod())
            .append("landLocation", getLandLocation())
            .append("landArea", getLandArea())
            .append("transferee", getTransferee())
            .append("transactionPrice", getTransactionPrice())
            .append("paidAmount", getPaidAmount())
            .append("transferStatus", getTransferStatus())
            .append("paymentStatus", getPaymentStatus())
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
