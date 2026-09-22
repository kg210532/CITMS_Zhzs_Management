package com.ruoyi.citms.domain;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 招商统计查询参数（extends BaseEntity 以满足 @DataScope 首参要求）
 */
public class InvQuery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 年度参数（默认当前年） */
    private Integer year;

    /** 企业类型：STATE_OWNED / PRIVATE / FOREIGN / JOINT */
    private String enterpriseType;

    public Integer getYear()
    {
        return year;
    }

    public void setYear(Integer year)
    {
        this.year = year;
    }

    public String getEnterpriseType()
    {
        return enterpriseType;
    }

    public void setEnterpriseType(String enterpriseType)
    {
        this.enterpriseType = enterpriseType;
    }
}
