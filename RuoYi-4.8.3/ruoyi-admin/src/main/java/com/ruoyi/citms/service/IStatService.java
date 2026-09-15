package com.ruoyi.citms.service;

import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.citms.domain.InvQuery;
import com.ruoyi.citms.domain.ConstructQuery;
import com.ruoyi.citms.domain.LandQuery;

/**
 * 数据统计服务接口（P8-2，只读）
 */
public interface IStatService
{
    AjaxResult investKpi(InvQuery q);
    AjaxResult investTrend(InvQuery q);
    AjaxResult taxDetail(InvQuery q);
    AjaxResult constructKpi(ConstructQuery q);
    AjaxResult constructProgress(ConstructQuery q);
    AjaxResult industryAnalysis(ConstructQuery q);
    AjaxResult landKpi(LandQuery q);
    AjaxResult landTrend(LandQuery q);
    AjaxResult landUsage(LandQuery q);
}
