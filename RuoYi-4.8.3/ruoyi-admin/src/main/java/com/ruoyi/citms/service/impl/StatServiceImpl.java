package com.ruoyi.citms.service.impl;

import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.ConstructQuery;
import com.ruoyi.citms.domain.InvQuery;
import com.ruoyi.citms.domain.LandQuery;
import com.ruoyi.citms.mapper.StatMapper;
import com.ruoyi.citms.service.IStatService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 数据统计服务实现（P8-2，只读）。
 *
 * <p>架构：SQL 完整写在 StatMapper.xml，用 #{} 参数化 + <where>/<if> 动态条件，
 * 本层只负责传 Query 对象、做 enterpriseType 白名单校验、保留正确数据口径。
 * 彻底消除 P8-2 初版「Java 字符串拼接 SQL + XML ${sql} 占位」的注入/语法/列名风险。
 *
 * <p>口径约定：金额先 /10000 归一化为万元再计算；X 轴固定 1-12 月；MySQL 5.7 禁 CTE/窗口函数。
 * 建设表/土地表无 sign_time，年度条件统一用 report_time 取年。
 *
 * <p>@DataScope 首参必须是 BaseEntity 子类实体（InvQuery / ConstructQuery / LandQuery 均 extends BaseEntity），
 * 切面才能注入 params.dataScope，部门范围过滤才生效。
 */
@Service
public class StatServiceImpl implements IStatService
{
    private static final Logger log = LoggerFactory.getLogger(StatServiceImpl.class);

    /** 企业类型白名单（与字典 citms_enterprise_type 一致） */
    private static final String[] ENTERPRISE_TYPE_WHITELIST =
        { "STATE_OWNED", "PRIVATE", "FOREIGN", "JOINT" };

    @Autowired
    private StatMapper statMapper;

    // ---------------------------------------------------------------- 招商

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public AjaxResult investKpi(InvQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectInvestKpi(q));
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public AjaxResult investTrend(InvQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectInvestTrend(q));
    }

    // 税务明细：与其余 10 个 select 保持一致，补 @DataScope（别名 t，与 selectTaxDetail 主表别名一致）。
    // 裁决理由见 docs/P8-2_下发指令.md 第 5 步：PRD A-05 仅说明税务"不进数据中心"（暴露位置），
    // 并未授权绕过数据权限；留一个无过滤端点正是本项目反复踩的"静默越权"家族。
    // 注意：XML selectTaxDetail 必须同时有 ${params.dataScope}，只加注解 = 静默无效。
    @Override
    @DataScope(deptAlias = "t", userAlias = "t")
    public AjaxResult taxDetail(InvQuery q)
    {
        return AjaxResult.success(statMapper.selectTaxDetail(q));
    }

    // ---------------------------------------------------------------- 建设

    @Override
    @DataScope(deptAlias = "c", userAlias = "c")
    public AjaxResult constructKpi(ConstructQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectConstructKpi(q));
    }

    @Override
    @DataScope(deptAlias = "c", userAlias = "c")
    public AjaxResult constructProgress(ConstructQuery q)
    {
        normalizeEnterpriseType(q);
        List<Map<String, Object>> progress = statMapper.selectConstructProgress(q);
        // 兜底：project_status 分布（进度数据未录入时的替代展示）
        List<Map<String, Object>> statusDist = statMapper.selectConstructStatusDist(q);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("progress", progress);
        result.put("statusDistribution", statusDist);
        boolean anyRecorded = false;
        for (Map<String, Object> row : progress)
        {
            Object range = row.get("progress_range");
            if (range != null && !"未录入".equals(String.valueOf(range)))
            {
                anyRecorded = true;
                break;
            }
        }
        result.put("emptyHint", anyRecorded ? null : "进度数据尚未录入，progress_percent 均为 NULL");
        return AjaxResult.success(result);
    }

    @Override
    @DataScope(deptAlias = "c", userAlias = "c")
    public AjaxResult industryAnalysis(ConstructQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectIndustryAnalysis(q));
    }

    // ---------------------------------------------------------------- 土地

    @Override
    @DataScope(deptAlias = "l", userAlias = "l")
    public AjaxResult landKpi(LandQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectLandKpi(q));
    }

    @Override
    @DataScope(deptAlias = "l", userAlias = "l")
    public AjaxResult landTrend(LandQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(statMapper.selectLandTrend(q));
    }

    @Override
    @DataScope(deptAlias = "l", userAlias = "l")
    public AjaxResult landUsage(LandQuery q)
    {
        normalizeEnterpriseType(q);
        List<Map<String, Object>> natureDist = statMapper.selectLandUsage(q);
        List<Map<String, Object>> supplyDist = statMapper.selectLandSupplyDist(q);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("landNature", natureDist);
        result.put("supplyMethod", supplyDist);
        return AjaxResult.success(result);
    }

    // ---------------------------------------------------------------- 工具方法

    private void normalizeEnterpriseType(InvQuery q)
    {
        String type = q.getEnterpriseType();
        if (StringUtils.isEmpty(type)) { q.setEnterpriseType(null); return; }
        if (matchesType(type)) { q.setEnterpriseType(type.toUpperCase()); return; }
        log.warn("统计模块 enterpriseType 白名单拦截：{}", type);
        q.setEnterpriseType(null);
    }

    private void normalizeEnterpriseType(ConstructQuery q)
    {
        String type = q.getEnterpriseType();
        if (StringUtils.isEmpty(type)) { q.setEnterpriseType(null); return; }
        if (matchesType(type)) { q.setEnterpriseType(type.toUpperCase()); return; }
        log.warn("统计模块 enterpriseType 白名单拦截：{}", type);
        q.setEnterpriseType(null);
    }

    private void normalizeEnterpriseType(LandQuery q)
    {
        String type = q.getEnterpriseType();
        if (StringUtils.isEmpty(type)) { q.setEnterpriseType(null); return; }
        if (matchesType(type)) { q.setEnterpriseType(type.toUpperCase()); return; }
        log.warn("统计模块 enterpriseType 白名单拦截：{}", type);
        q.setEnterpriseType(null);
    }

    /** 企业类型白名单匹配（大小写不敏感） */
    private boolean matchesType(String type)
    {
        for (String allowed : ENTERPRISE_TYPE_WHITELIST)
        {
            if (allowed.equalsIgnoreCase(type)) return true;
        }
        return false;
    }
}
