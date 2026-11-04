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
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.service.IInvestProjectService;

/**
 * 招商引资项目 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li>所有写操作权限串统一为 {@code citms:invest:report}（与 PRD 菜单 2003 权限一致）。</li>
 *   <li>新增/编辑以表单（application/x-www-form-urlencoded）绑定实体，故不使用 @RequestBody。</li>
 *   <li>导出/模板下载直接写 HttpServletResponse；导入走 MultipartFile。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/invest")
public class InvestProjectController extends BaseController
{
    @Autowired
    private IInvestProjectService investProjectService;

    /** 列表（分页 + 数据权限） */
    @RequiresPermissions("citms:invest:list")
    @GetMapping("/list")
    public TableDataInfo list(InvestProject investProject)
    {
        startPage();
        List<InvestProject> list = investProjectService.selectInvestmentProjectList(investProject);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:invest:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        InvestProject investProject = new InvestProject();
        investProject.setId(id);
        return AjaxResult.success(investProjectService.selectInvestmentProjectById(investProject));
    }

    /** 新增 */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "招商引资项目", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(InvestProject investProject)
    {
        int rows = investProjectService.insertInvestmentProject(investProject);
        // R2 P2-2（3-B）：回传新记录主键 —— 新增保存成功后前端自动切到编辑态，
        // 附件区随即出现（附件 business_id 必须指向已存在的业务行）。
        if (rows > 0 && investProject.getId() != null)
        {
            return AjaxResult.success("新增成功", investProject.getId());
        }
        return toAjax(rows);
    }

    /** 编辑 */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "招商引资项目", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(InvestProject investProject)
    {
        return toAjax(investProjectService.updateInvestmentProject(investProject));
    }

    /** 删除（逻辑删除） */
    // R2 P1-7：删除是独立操作，不再与「新增/编辑/导入/导出」共用 report 权限位
    // （依据：把关结论 D-04「删除按钮按 OP_DELETE 权限隐藏（仅管理员）」）
    @RequiresPermissions("citms:invest:delete")
    @Log(title = "招商引资项目", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        InvestProject investProject = new InvestProject();
        investProject.getParams().put("ids", ids);
        return toAjax(investProjectService.deleteInvestmentProjectByIds(investProject));
    }

    /** 导出 */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "招商引资项目", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, InvestProject investProject)
    {
        // P11-2 / 评审 P1-3：导出上限护栏。
        // ★ 判定必须早于 util.exportExcel(...)：该方法内部 wb.write(response.getOutputStream())
        //   即提交响应，且其 catch 只 log 不抛，之后抛异常前端只会拿到 0 字节/半截 xlsx。
        List<InvestProject> list = investProjectService.selectInvestmentProjectListForExport(investProject);
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<InvestProject> util = new ExcelUtil<InvestProject>(InvestProject.class);
        util.exportExcel(response, list, "招商引资项目");
    }

    /** 导入 */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "招商引资项目", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", defaultValue = "false") boolean updateSupport) throws Exception
    {
        ExcelUtil<InvestProject> util = new ExcelUtil<InvestProject>(InvestProject.class);
        List<InvestProject> investProjectList = util.importExcel(file.getInputStream());
        String message = investProjectService.importInvestmentProject(investProjectList, updateSupport, ShiroUtils.getLoginName());
        return AjaxResult.success(message);
    }

    /** 下载导入模板 */
    @RequiresPermissions("citms:invest:report")
    @GetMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<InvestProject> util = new ExcelUtil<InvestProject>(InvestProject.class);
        util.importTemplateExcel(response, "招商引资项目");
    }
}
