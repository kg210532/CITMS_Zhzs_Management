package com.ruoyi.citms.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.citms.domain.TaxData;
import com.ruoyi.citms.service.ITaxDataService;

/**
 * 税务数据 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li>所有写操作权限串统一为 {@code citms:tax:report}（与 PRD 菜单 2006 权限一致）。</li>
 *   <li>新增/编辑以表单（application/x-www-form-urlencoded）绑定实体，故不使用 @RequestBody。</li>
 *   <li>导入按「纳税人识别号 + 税款所属期 + 税种」三元组去重（uk_tax_triple，D-05）。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/tax")
public class TaxDataController extends BaseController
{
    @Autowired
    private ITaxDataService taxDataService;

    /** 列表（分页 + 数据权限） */
    @RequiresPermissions("citms:tax:list")
    @GetMapping("/list")
    public TableDataInfo list(TaxData taxData)
    {
        startPage();
        List<TaxData> list = taxDataService.selectTaxDataList(taxData);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:tax:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        TaxData taxData = new TaxData();
        taxData.setId(id);
        return AjaxResult.success(taxDataService.selectTaxDataById(taxData));
    }

    /** 新增 */
    @RequiresPermissions("citms:tax:report")
    @Log(title = "税务数据", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(TaxData taxData)
    {
        return toAjax(taxDataService.insertTaxData(taxData));
    }

    /** 编辑 */
    @RequiresPermissions("citms:tax:report")
    @Log(title = "税务数据", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(TaxData taxData)
    {
        return toAjax(taxDataService.updateTaxData(taxData));
    }

    /** 删除（逻辑删除） */
    @RequiresPermissions("citms:tax:report")
    @Log(title = "税务数据", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        TaxData taxData = new TaxData();
        taxData.getParams().put("ids", ids);
        return toAjax(taxDataService.deleteTaxDataByIds(taxData));
    }

    /** 导出 */
    @RequiresPermissions("citms:tax:report")
    @Log(title = "税务数据", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, TaxData taxData)
    {
        List<TaxData> list = taxDataService.selectTaxDataList(taxData);
        ExcelUtil<TaxData> util = new ExcelUtil<TaxData>(TaxData.class);
        util.exportExcel(response, list, "税务数据");
    }

    /** 导入 */
    @RequiresPermissions("citms:tax:report")
    @Log(title = "税务数据", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", defaultValue = "false") boolean updateSupport) throws Exception
    {
        ExcelUtil<TaxData> util = new ExcelUtil<TaxData>(TaxData.class);
        List<TaxData> taxDataList = util.importExcel(file.getInputStream());
        String message = taxDataService.importTaxData(taxDataList, updateSupport, ShiroUtils.getLoginName());
        return AjaxResult.success(message);
    }

    /** 下载导入模板 */
    @RequiresPermissions("citms:tax:report")
    @GetMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<TaxData> util = new ExcelUtil<TaxData>(TaxData.class);
        util.importTemplateExcel(response, "税务数据");
    }
}
