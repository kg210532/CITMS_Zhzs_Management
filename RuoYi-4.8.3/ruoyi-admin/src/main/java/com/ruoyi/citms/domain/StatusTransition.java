package com.ruoyi.citms.domain;

import java.util.Date;

/**
 * 状态流转配置（表 {@code citms_status_transition}）
 *
 * <p><b>为什么本类在 R2 P1-9（批次 4-E）才出现</b>：该表自 P0 起就存在于库里，
 * 但 {@code com.ruoyi.citms} 代码<b>从未读取过它</b>（收窄前全库 grep 零命中），
 * 于是「PAUSED/SHELVED → 任意正向状态」只是数据上的一句说法，没有实际拦截能力。
 * 本次按裁决 C-01（不允许跨级回退）补上读取方 {@code StatusTransitionGuard}，
 * 使配置表成为<b>唯一规则源</b>：改表即改规则，无需改代码。</p>
 *
 * <p><b>正向/逆向语义</b>：{@code flow_direction = FORWARD} 为正向推进；
 * {@code REVERSE} 为逆向恢复，其中 {@code to_status = 'PREV'}
 * 是本项目约定的<b>哨兵值</b>，表示「回到挂起前记录的那一个正向状态」
 * （实际状态由业务表的 {@code prev_status} 列给出，而非写死在这里）。</p>
 *
 * @author CITMS
 */
public class StatusTransition
{
    /** 内部主键 */
    private Long id;

    /** 业务类型：INVESTMENT / CONSTRUCTION / LAND */
    private String businessType;

    /** 起始状态编码 */
    private String fromStatus;

    /** 目标状态编码；REVERSE 语义下可为哨兵值 PREV */
    private String toStatus;

    /** 是否需审核 0否1是 */
    private Integer needAudit;

    /** FORWARD 正向 / REVERSE 逆向(暂停/搁置恢复) */
    private String flowDirection;

    /** 是否允许该流转 0否1是 */
    private Integer isAllowed;

    /** 创建时间 */
    private Date createTime;

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getBusinessType() { return businessType; }

    public void setBusinessType(String businessType) { this.businessType = businessType; }

    public String getFromStatus() { return fromStatus; }

    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }

    public String getToStatus() { return toStatus; }

    public void setToStatus(String toStatus) { this.toStatus = toStatus; }

    public Integer getNeedAudit() { return needAudit; }

    public void setNeedAudit(Integer needAudit) { this.needAudit = needAudit; }

    public String getFlowDirection() { return flowDirection; }

    public void setFlowDirection(String flowDirection) { this.flowDirection = flowDirection; }

    public Integer getIsAllowed() { return isAllowed; }

    public void setIsAllowed(Integer isAllowed) { this.isAllowed = isAllowed; }

    public Date getCreateTime() { return createTime; }

    public void setCreateTime(Date createTime) { this.createTime = createTime; }

    /** 是否允许（NULL 视为允许，与库内默认值 1 一致） */
    public boolean allowed()
    {
        return isAllowed == null || isAllowed.intValue() == 1;
    }

    /** 是否正向流转 */
    public boolean forward()
    {
        return "FORWARD".equalsIgnoreCase(flowDirection);
    }

    /** 是否逆向流转 */
    public boolean reverse()
    {
        return "REVERSE".equalsIgnoreCase(flowDirection);
    }
}
