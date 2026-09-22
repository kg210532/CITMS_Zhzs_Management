package com.ruoyi.citms.domain;

import com.ruoyi.common.core.domain.BaseEntity;

/**
 * 土地统计查询参数（extends BaseEntity 以满足 @DataScope 首参要求）
 */
public class LandQuery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 年度参数（默认当前年） */
    private Integer year;

    /** 企业类型：transferee = enterprise_name */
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
