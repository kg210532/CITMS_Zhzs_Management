package com.ruoyi.citms.mapper;

import java.util.List;
import java.util.Map;

import com.ruoyi.citms.domain.InvQuery;
import com.ruoyi.citms.domain.ConstructQuery;
import com.ruoyi.citms.domain.LandQuery;

/**
 * 数据统计 Mapper（P8-2，只读）
 * SQL 完整写在 StatMapper.xml，参数化 #{} + <where>/<if> 动态条件。
 */
public interface StatMapper
{
    /** 招商 KPI：项目数、投资总额、到位总额、已付总额、完工数 */
    Map<String, Object> selectInvestKpi(InvQuery q);

    /** 招商趋势：按月签约金额与到位金额 */
    List<Map<String, Object>> selectInvestTrend(InvQuery q);

    /** 税务明细：按企业汇总 */
    List<Map<String, Object>> selectTaxDetail(InvQuery q);

    /** 建设 KPI */
    Map<String, Object> selectConstructKpi(ConstructQuery q);

    /** 建设进度分布 */
    List<Map<String, Object>> selectConstructProgress(ConstructQuery q);

    /** 建设项目 status 分布（兜底展示） */
    List<Map<String, Object>> selectConstructStatusDist(ConstructQuery q);

    /** 行业分析（桥接招商表行业） */
    List<Map<String, Object>> selectIndustryAnalysis(ConstructQuery q);

    /** 土地 KPI */
    Map<String, Object> selectLandKpi(LandQuery q);

    /** 土地趋势（面积/金额双序列） */
    List<Map<String, Object>> selectLandTrend(LandQuery q);

    /** 土地用途结构（land_nature） */
    List<Map<String, Object>> selectLandUsage(LandQuery q);

    /** 土地供应方式分布（supply_method） */
    List<Map<String, Object>> selectLandSupplyDist(LandQuery q);
}
