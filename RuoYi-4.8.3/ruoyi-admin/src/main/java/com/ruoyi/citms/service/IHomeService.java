package com.ruoyi.citms.service;

import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.citms.domain.HomeQuery;

/**
 * 首页看板服务接口（P8-3，只读）。
 *
 * <p>对外 4 端点：kpiCards / todoCount / todoCalendar / charts。
 * 口径与 P8-2 统计模块对齐；KPI 与图表带 5 分钟缓存，缓存 key 含数据权限维度（防跨部门越权）。
 *
 * <p>实现说明：一个 @DataScope 注解只能生成一个表别名的过滤条件，而 KPI/图表跨多表
 * （招商 i / 建设 c / 土地 l / 税务 t），故拆成 per-alias 方法，每个方法带各自的 @DataScope，
 * 端点方法（无注解）按序调用。缓存读发生在切面之后，key 含 deptId+dataScope+enterpriseType。
 *
 * @author CITMS
 */
public interface IHomeService
{
    /** 首页 KPI 卡片（招商/建设/土地/税务，按企业类型筛选，5 分钟缓存） */
    AjaxResult kpiCards(HomeQuery q);

    /** 待办计数：待审核 + 待更新（我的草稿 + 我被驳回） */
    AjaxResult todoCount(HomeQuery q);

    /** 待办日历：审核待办日期分布（1-12 月骨架） */
    AjaxResult todoCalendar(HomeQuery q);

    /** 首页图表数据（招商行业 / 建设进度 / 土地用途） */
    AjaxResult charts(HomeQuery q);

    // ---- per-alias KPI（供 kpiCards 按序调用，各自 @DataScope） ----
    AjaxResult investKpi(HomeQuery q);
    AjaxResult constructKpi(HomeQuery q);
    AjaxResult landKpi(HomeQuery q);
    AjaxResult taxKpi(HomeQuery q);

    // ---- per-alias 图表（供 charts 按序调用，各自 @DataScope） ----
    AjaxResult investIndustry(HomeQuery q);
    AjaxResult constructProgress(HomeQuery q);
    AjaxResult landUsage(HomeQuery q);
}
