package com.ruoyi.citms.controller;

import java.io.File;
import java.io.FileInputStream;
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
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;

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
        // R2 P1-3（4-F）：按裁决 A-03 方案①关闭「手填新增」入口（同 LandTransferController）。
        // 依据：PRD 明确税务数据本期「仅预留上报入口、不交付表单」，且「保留导入」。
        // 导入（/importData → importTaxData）走独立方法，不受影响；编辑保留用于修正与审核回流。
        return AjaxResult.error("本期不开放手填表单，请使用「导入」上报税务数据");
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
    // R2 P1-7：删除是独立操作，不再与「新增/编辑/导入/导出」共用 report 权限位
    // （依据：把关结论 D-04「删除按钮按 OP_DELETE 权限隐藏（仅管理员）」）
    @RequiresPermissions("citms:tax:delete")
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
        // P11-2 / 评审 P1-3：导出上限护栏。
        // ★ 判定必须早于 util.exportExcel(...)：该方法内部 wb.write(response.getOutputStream())
        //   即提交响应，且其 catch 只 log 不抛，之后抛异常前端只会拿到 0 字节/半截 xlsx。
        List<TaxData> list = taxDataService.selectTaxDataListForExport(taxData);
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<TaxData> util = new ExcelUtil<TaxData>(TaxData.class);
        util.exportExcel(response, list, "税务数据");
    }

    /** P7-3: 缓存最近一次导入的错误报告文件（控制器级，跨请求） */
    private File lastErrorReport;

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
        // P7-3: 若有失败行，缓存文件引用供后续下载
        File report = taxDataService.getImportErrorReport();
        lastErrorReport = report;
        AjaxResult result = AjaxResult.success(message);
        if (report != null)
        {
            result.put("errorReport", true);
        }
        return result;
    }

    /** P7-3: 下载导入错误报告 */
    @RequiresPermissions("citms:tax:report")
    @GetMapping("/importErrorReport")
    public void downloadImportErrorReport(HttpServletResponse response)
    {
        File report = lastErrorReport;
        if (report == null || !report.exists())
        {
            response.setStatus(404);
            return;
        }
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-Disposition", "attachment; filename=tax-import-error.xlsx");
        try (FileInputStream fis = new FileInputStream(report))
        {
            byte[] buf = new byte[4096];
            int len;
            while ((len = fis.read(buf)) > 0)
            {
                response.getOutputStream().write(buf, 0, len);
            }
            response.getOutputStream().flush();
        }
        catch (Exception e)
        {
            response.setStatus(500);
        }
        finally
        {
            report.delete();
            lastErrorReport = null;
        }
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
