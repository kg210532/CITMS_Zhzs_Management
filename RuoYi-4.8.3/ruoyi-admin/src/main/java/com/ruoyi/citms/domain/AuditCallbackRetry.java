package com.ruoyi.citms.domain;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 审核状态回流补偿记录（CITMS，P11-1）
 *
 * <p>对应表 citms_audit_callback_retry。审核通过/驳回后需要把结果回流到业务表的
 * audit_status，若回流失败（DB 抖动、业务行被并发删除等），落一行本记录，
 * 由 {@code AuditCallbackRetryTask} 每分钟重试；成功即删行，连续 5 次失败置 DEAD。</p>
 *
 * <p>唯一键 uk_type_biz_status(business_type, business_id, target_status) 保证
 * 同一「业务对象 + 目标状态」只占一行，重复失败走 retry_count 累加而非堆行。</p>
 *
 * @author CITMS
 */
public class AuditCallbackRetry extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 补偿状态：待重试 */
    public static final String STATUS_WAITING = "WAITING";

    /** 补偿状态：已放弃（连续失败达上限，需人工介入） */
    public static final String STATUS_DEAD = "DEAD";

    /** 内部主键 */
    private Long id;

    /** 业务类型 INVESTMENT/CONSTRUCTION/LAND/TAX */
    private String businessType;

    /** 业务主表主键 */
    private Long businessId;

    /** 未送达的目标审核状态 APPROVED/REJECTED/PENDING */
    private String targetStatus;

    /** 已重试次数 */
    private Integer retryCount;

    /** 补偿状态 WAITING/DEAD */
    private String status;

    /** 最近一次失败原因 */
    private String lastError;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public Long getBusinessId()
    {
        return businessId;
    }

    public void setBusinessId(Long businessId)
    {
        this.businessId = businessId;
    }

    public String getTargetStatus()
    {
        return targetStatus;
    }

    public void setTargetStatus(String targetStatus)
    {
        this.targetStatus = targetStatus;
    }

    public Integer getRetryCount()
    {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount)
    {
        this.retryCount = retryCount;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getLastError()
    {
        return lastError;
    }

    public void setLastError(String lastError)
    {
        this.lastError = lastError;
    }
}
