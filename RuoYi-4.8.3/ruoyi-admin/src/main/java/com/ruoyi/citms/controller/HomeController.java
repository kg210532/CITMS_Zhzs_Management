package com.ruoyi.citms.controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.citms.domain.HomeQuery;
import com.ruoyi.citms.service.IHomeService;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 首页看板控制器（P8-3，只读）。
 *
 * <p>4 端点：kpiCards / todoCount / todoCalendar / charts。
 * 权限串：citms:home:view（全部 6 个 citms 角色已持有，符合契约"全部角色"）。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/home")
public class HomeController extends BaseController
{
    @Autowired
    private IHomeService homeService;

    /** 首页 KPI 卡片（招商/建设/土地/税务，按企业类型筛选，5 分钟缓存） */
    @RequiresPermissions("citms:home:view")
    @GetMapping("/kpiCards")
    public AjaxResult kpiCards(HomeQuery q)
    {
        return homeService.kpiCards(q);
    }

    /** 待办计数：待审核 + 待更新（我的草稿 + 我被驳回） */
    @RequiresPermissions("citms:home:view")
    @GetMapping("/todoCount")
    public AjaxResult todoCount(HomeQuery q)
    {
        return homeService.todoCount(q);
    }

    /** 待办日历：审核待办日期分布（1-12 月骨架） */
    @RequiresPermissions("citms:home:view")
    @GetMapping("/todoCalendar")
    public AjaxResult todoCalendar(HomeQuery q)
    {
        return homeService.todoCalendar(q);
    }

    /** 首页图表数据（招商行业 / 建设进度 / 土地用途） */
    @RequiresPermissions("citms:home:view")
    @GetMapping("/charts")
    public AjaxResult charts(HomeQuery q)
    {
        return homeService.charts(q);
    }
}
