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
import com.ruoyi.citms.domain.LandTransfer;
import com.ruoyi.citms.service.ILandTransferService;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;

/**
 * 土地出让 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li>所有写操作权限串统一为 {@code citms:land:report}（与 PRD 菜单 2005 权限一致）。</li>
 *   <li>新增/编辑以表单（application/x-www-form-urlencoded）绑定实体，故不使用 @RequestBody。</li>
 *   <li>导出/模板下载直接写 HttpServletResponse；导入走 MultipartFile。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/land")
public class LandTransferController extends BaseController
{
    @Autowired
    private ILandTransferService landTransferService;

    /** 列表（分页 + 数据权限） */
    @RequiresPermissions("citms:land:list")
    @GetMapping("/list")
    public TableDataInfo list(LandTransfer landTransfer)
    {
        startPage();
        List<LandTransfer> list = landTransferService.selectLandTransferList(landTransfer);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:land:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        LandTransfer landTransfer = new LandTransfer();
        landTransfer.setId(id);
        return AjaxResult.success(landTransferService.selectLandTransferById(landTransfer));
    }

    /** 新增 */
    @RequiresPermissions("citms:land:report")
    @Log(title = "土地出让", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(LandTransfer landTransfer)
    {
        // R2 P1-3（4-F）：按裁决 A-03 方案①关闭「手填新增」入口。
        // 依据：PRD §1.5 / 2.1 / 2.2.3(3)(4) / 10.4 四处写明土地出让「仅预留上报入口
        // （按钮置灰/占位），不交付表单」，且明确「保留导入」。
        // 因此：手填新增一律拒绝；导入（/importData → importLandTransfer）走独立方法，不受影响。
        // 编辑（/edit）**保留**：用于修正导入数据与审核回流，不属「手填新增」范畴；
        // 若后续裁决要求彻底禁写，在此并同 /edit 加守卫即可（一行）。
        return AjaxResult.error("本期不开放手填表单，请使用「导入」上报土地数据");
    }

    /** 编辑 */
    @RequiresPermissions("citms:land:report")
    @Log(title = "土地出让", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(LandTransfer landTransfer)
    {
        return toAjax(landTransferService.updateLandTransfer(landTransfer));
    }

    /** 删除（逻辑删除） */
    // R2 P1-7：删除是独立操作，不再与「新增/编辑/导入/导出」共用 report 权限位
    // （依据：把关结论 D-04「删除按钮按 OP_DELETE 权限隐藏（仅管理员）」）
    @RequiresPermissions("citms:land:delete")
    @Log(title = "土地出让", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        LandTransfer landTransfer = new LandTransfer();
        landTransfer.getParams().put("ids", ids);
        return toAjax(landTransferService.deleteLandTransferByIds(landTransfer));
    }

    /** 导出 */
    @RequiresPermissions("citms:land:report")
    @Log(title = "土地出让", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, LandTransfer landTransfer)
    {
        // P11-2 / 评审 P1-3：导出上限护栏。
        // ★ 判定必须早于 util.exportExcel(...)：该方法内部 wb.write(response.getOutputStream())
        //   即提交响应，且其 catch 只 log 不抛，之后抛异常前端只会拿到 0 字节/半截 xlsx。
        List<LandTransfer> list = landTransferService.selectLandTransferListForExport(landTransfer);
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<LandTransfer> util = new ExcelUtil<LandTransfer>(LandTransfer.class);
        util.exportExcel(response, list, "土地出让");
    }

    /** P7-3: 缓存最近一次导入的错误报告文件（控制器级，跨请求） */
    private File lastErrorReport;

    /** 导入 */
    @RequiresPermissions("citms:land:report")
    @Log(title = "土地出让", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", defaultValue = "false") boolean updateSupport) throws Exception
    {
        ExcelUtil<LandTransfer> util = new ExcelUtil<LandTransfer>(LandTransfer.class);
        List<LandTransfer> landTransferList = util.importExcel(file.getInputStream());
        String message = landTransferService.importLandTransfer(landTransferList, updateSupport, ShiroUtils.getLoginName());
        // P7-3: 若有失败行，缓存文件引用供后续下载
        File report = landTransferService.getImportErrorReport();
        lastErrorReport = report;
        AjaxResult result = AjaxResult.success(message);
        if (report != null)
        {
            result.put("errorReport", true);
        }
        return result;
    }

    /** P7-3: 下载导入错误报告 */
    @RequiresPermissions("citms:land:report")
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
        response.setHeader("Content-Disposition", "attachment; filename=land-import-error.xlsx");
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
    @RequiresPermissions("citms:land:report")
    @GetMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<LandTransfer> util = new ExcelUtil<LandTransfer>(LandTransfer.class);
        util.importTemplateExcel(response, "土地出让");
    }
}
