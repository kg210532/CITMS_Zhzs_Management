package com.ruoyi.citms.mapper;

import java.util.List;
import java.util.Map;

import com.ruoyi.citms.domain.HomeQuery;

/**
 * 首页看板 Mapper（P8-3，只读）。
 *
 * <p>SQL 完整写在 HomeMapper.xml，参数化 #{} + &lt;where&gt;/&lt;if&gt; 动态条件。
 * 口径与 P8-2 StatMapper 对齐（金额 /10000 归一万元；X 轴固定 1-12 月；MySQL 5.7 无 CTE/窗口函数）。
 * 所有 select 均为只读，无 insert/update/delete。</p>
 *
 * @author CITMS
 */
public interface HomeMapper
{
    /** 招商 KPI：项目数、投资总额、到位总额、已付总额、完工数 */
    Map<String, Object> selectInvestKpi(HomeQuery q);

    /** 建设 KPI：项目数、投资总额、已付总额、完工数 */
    Map<String, Object> selectConstructKpi(HomeQuery q);

    /** 土地 KPI：地块数、总面积、成交总额、已付总额 */
    Map<String, Object> selectLandKpi(HomeQuery q);

    /** 税务 KPI：企业数、税额合计、区级额合计 */
    Map<String, Object> selectTaxKpi(HomeQuery q);

    /** 待办计数：待审核（审核记录 PENDING）+ 待更新（我的草稿 + 我被驳回） */
    Map<String, Object> selectTodoCount(HomeQuery q);

    /** 待办日历：审核待办（PENDING）按 apply_time 月份分布，1-12 月骨架 */
    List<Map<String, Object>> selectTodoCalendar(HomeQuery q);

    /** 首页图表：招商行业分布 */
    List<Map<String, Object>> selectInvestIndustry(HomeQuery q);

    /** 首页图表：建设进度分布（含未录入档） */
    List<Map<String, Object>> selectConstructProgress(HomeQuery q);

    /** 首页图表：土地用途结构（land_nature） */
    List<Map<String, Object>> selectLandUsage(HomeQuery q);
}
