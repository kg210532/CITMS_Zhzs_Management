package com.ruoyi.citms.domain;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 首页看板查询参数（P8-3，只读）。
 *
 * <p>extends BaseEntity 以满足 @DataScope 首参要求（切面才能注入 params.dataScope）。
 * 当前仅承载企业类型筛选；year 固定为当前年（首页展示当年全量，不开放年度切换）。</p>
 *
 * @author CITMS
 */
public class HomeQuery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 企业类型：STATE_OWNED / PRIVATE / FOREIGN / JOINT（白名单校验同 P8-2） */
    private String enterpriseType;

    /** 当前用户 ID（待办"我的草稿/我被驳回"按 user_id 过滤，由 Service 层注入，非请求参数） */
    private Long userId;

    public String getEnterpriseType()
    {
        return enterpriseType;
    }

    public void setEnterpriseType(String enterpriseType)
    {
        this.enterpriseType = enterpriseType;
    }

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }
}
