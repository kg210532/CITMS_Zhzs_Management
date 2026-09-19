package com.ruoyi.citms.domain;

import java.util.Date;
import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 回收站记录（CITMS）
 *
 * <p>对应表 citms_recycle_bin。业务记录逻辑删除前写入 JSON 快照，
 * 支持后续恢复或彻底清除。</p>
 *
 * @author CITMS
 */
public class RecycleBin extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 内部主键 */
    private Long id;

    /** 回收站记录唯一标识 */
    private String recycleId;

    /** 被删除数据内部ID */
    private Long businessId;

    /** 业务类型(字典:citms_business_type) */
    private String businessType;

    /** 删除前数据快照(JSON) */
    private String originalData;

    /** 删除操作人ID */
    private Long deleteBy;

    /** 删除时间 */
    private Date deleteTime;

    /** 恢复状态(字典:citms_restore_status) */
    private String restoreStatus;

    /** 逻辑删除 */
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRecycleId() { return recycleId; }
    public void setRecycleId(String recycleId) { this.recycleId = recycleId; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getOriginalData() { return originalData; }
    public void setOriginalData(String originalData) { this.originalData = originalData; }
    public Long getDeleteBy() { return deleteBy; }
    public void setDeleteBy(Long deleteBy) { this.deleteBy = deleteBy; }
    public Date getDeleteTime() { return deleteTime; }
    public void setDeleteTime(Date deleteTime) { this.deleteTime = deleteTime; }
    public String getRestoreStatus() { return restoreStatus; }
    public void setRestoreStatus(String restoreStatus) { this.restoreStatus = restoreStatus; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
