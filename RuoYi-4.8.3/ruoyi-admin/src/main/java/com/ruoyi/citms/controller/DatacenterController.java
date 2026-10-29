package com.ruoyi.citms.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.service.IDatacenterService;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;

/**
 * 数据中心 控制器（三库只读，供 citms-ui 展示 + 导出）
 *
 * <p>约定：
 * <ul>
 *   <li>前缀 {@code /citms/datacenter}；三库均只读，Service/Mapper 无任何写操作。</li>
 *   <li>权限串沿用 config/menu.js 已落库值：{@code citms:dc:invest|construct|land}。</li>
 *   <li>列表走分页（startPage）；导出 = 查询当前筛选结果 + 写响应流，不落库。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/datacenter")
public class DatacenterController extends BaseController
{
    @Autowired
    private IDatacenterService datacenterService;

    // ==================== 招商数据中心 ====================

    /** 招商列表（只读 + 高级筛选 + 分页） */
    @RequiresPermissions("citms:dc:invest")
    @GetMapping("/invest/list")
    public TableDataInfo investList(InvestProject investProject)
    {
        startPage();
        List<InvestProject> list = datacenterService.selectInvestList(investProject);
        return getDataTable(list);
    }

    /** 招商详情（只读 + 部门级授权） */
    @RequiresPermissions("citms:dc:invest")
    @GetMapping("/invest/{id}")
    public AjaxResult investInfo(@PathVariable("id") Long id)
    {
        InvestProject query = new InvestProject();
        query.setId(id);
        return AjaxResult.success(datacenterService.selectInvestById(query));
    }

    /** 招商导出（当前筛选结果写响应流） */
    @RequiresPermissions("citms:dc:invest")
    @PostMapping("/invest/export")
    public void investExport(HttpServletResponse response, InvestProject investProject)
    {
        List<InvestProject> list = datacenterService.selectInvestListForExport(investProject);
        // P11-2 / 评审 P1-3：导出上限护栏（判定必须早于 util.exportExcel，见 ExportLimits 类注释）
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<InvestProject> util = new ExcelUtil<InvestProject>(InvestProject.class);
        util.exportExcel(response, list, "招商数据中心");
    }

    // ==================== 建设数据中心 ====================

    /** 建设列表（只读 + 高级筛选 + 分页） */
    @RequiresPermissions("citms:dc:construct")
    @GetMapping("/construct/list")
    public TableDataInfo constructList(ConstructionProject constructionProject)
    {
        startPage();
        List<ConstructionProject> list = datacenterService.selectConstructList(constructionProject);
        return getDataTable(list);
    }

    /** 建设详情（只读 + 部门级授权） */
    @RequiresPermissions("citms:dc:construct")
    @GetMapping("/construct/{id}")
    public AjaxResult constructInfo(@PathVariable("id") Long id)
    {
        ConstructionProject query = new ConstructionProject();
        query.setId(id);
        return AjaxResult.success(datacenterService.selectConstructById(query));
    }

    /** 建设导出（当前筛选结果写响应流） */
    @RequiresPermissions("citms:dc:construct")
    @PostMapping("/construct/export")
    public void constructExport(HttpServletResponse response, ConstructionProject constructionProject)
    {
        List<ConstructionProject> list = datacenterService.selectConstructListForExport(constructionProject);
        // P11-2 / 评审 P1-3：导出上限护栏（判定必须早于 util.exportExcel，见 ExportLimits 类注释）
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<ConstructionProject> util = new ExcelUtil<ConstructionProject>(ConstructionProject.class);
        util.exportExcel(response, list, "建设数据中心");
    }

    // ==================== 土地数据中心 ====================

    /** 土地列表（只读 + 高级筛选 + 分页） */
    @RequiresPermissions("citms:dc:land")
    @GetMapping("/land/list")
    public TableDataInfo landList(LandTransfer landTransfer)
    {
        startPage();
        List<LandTransfer> list = datacenterService.selectLandList(landTransfer);
        return getDataTable(list);
    }

    /** 土地详情（只读 + 部门级授权） */
    @RequiresPermissions("citms:dc:land")
    @GetMapping("/land/{id}")
    public AjaxResult landInfo(@PathVariable("id") Long id)
    {
        LandTransfer query = new LandTransfer();
        query.setId(id);
        return AjaxResult.success(datacenterService.selectLandById(query));
    }

    /** 土地导出（当前筛选结果写响应流） */
    @RequiresPermissions("citms:dc:land")
    @PostMapping("/land/export")
    public void landExport(HttpServletResponse response, LandTransfer landTransfer)
    {
        List<LandTransfer> list = datacenterService.selectLandListForExport(landTransfer);
        // P11-2 / 评审 P1-3：导出上限护栏（判定必须早于 util.exportExcel，见 ExportLimits 类注释）
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<LandTransfer> util = new ExcelUtil<LandTransfer>(LandTransfer.class);
        util.exportExcel(response, list, "土地数据中心");
    }
}
