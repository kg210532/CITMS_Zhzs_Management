package com.ruoyi.citms.controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.citms.domain.InvQuery;
import com.ruoyi.citms.domain.ConstructQuery;
import com.ruoyi.citms.domain.LandQuery;
import com.ruoyi.citms.service.IStatService;
import java.util.List;
import java.util.Map;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据统计控制器（P8-2）。
 * 只读统计端点：招商/建设/土地三库 KPI、趋势、行业、用途分布等。
 * 权限串：citms:stat:invest / citms:stat:construct / citms:stat:land
 */
@RestController
@RequestMapping("/citms/stat")
public class StatController extends BaseController
{
    @Autowired
    private IStatService statService;

    /** 招商 KPI */
    @RequiresPermissions("citms:stat:invest")
    @GetMapping("/investKpi")
    public AjaxResult investKpi(InvQuery q)
    {
        return statService.investKpi(q);
    }

    /** 招商趋势（按月签约/到位双序列） */
    @RequiresPermissions("citms:stat:invest")
    @GetMapping("/investTrend")
    public AjaxResult investTrend(InvQuery q)
    {
        return statService.investTrend(q);
    }

    /** 税务明细（按企业汇总，统计模块可见） */
    @RequiresPermissions("citms:stat:invest")
    @GetMapping("/taxDetail")
    public AjaxResult taxDetail(InvQuery q)
    {
        return statService.taxDetail(q);
    }

    /** 建设 KPI */
    @RequiresPermissions("citms:stat:construct")
    @GetMapping("/constructKpi")
    public AjaxResult constructKpi(ConstructQuery q)
    {
        return statService.constructKpi(q);
    }

    /** 建设进度分布（空态提示 + project_status 兜底） */
    @RequiresPermissions("citms:stat:construct")
    @GetMapping("/constructProgress")
    public AjaxResult constructProgress(ConstructQuery q)
    {
        return statService.constructProgress(q);
    }

    /** 行业分析（建设表 industry_type 全空，走 investment_project_id 桥接招商表取行业） */
    @RequiresPermissions("citms:stat:construct")
    @GetMapping("/industryAnalysis")
    public AjaxResult industryAnalysis(ConstructQuery q)
    {
        return statService.industryAnalysis(q);
    }

    /** 土地 KPI */
    @RequiresPermissions("citms:stat:land")
    @GetMapping("/landKpi")
    public AjaxResult landKpi(LandQuery q)
    {
        return statService.landKpi(q);
    }

    /** 土地趋势（面积/金额双序列，用 report_time 取月） */
    @RequiresPermissions("citms:stat:land")
    @GetMapping("/landTrend")
    public AjaxResult landTrend(LandQuery q)
    {
        return statService.landTrend(q);
    }

    /** 土地用途结构（land_nature 为主维度 + supply_method 分布） */
    @RequiresPermissions("citms:stat:land")
    @GetMapping("/landUsage")
    public AjaxResult landUsage(LandQuery q)
    {
        return statService.landUsage(q);
    }
}
