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
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.service.IConstructionProjectService;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;

/**
 * 建设项目 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li>所有写操作权限串统一为 {@code citms:construct:report}（与 PRD 菜单 2004 权限一致）。</li>
 *   <li>新增/编辑以表单（application/x-www-form-urlencoded）绑定实体，故不使用 @RequestBody。</li>
 *   <li>导出/模板下载直接写 HttpServletResponse；导入走 MultipartFile。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/construct")
public class ConstructionProjectController extends BaseController
{
    @Autowired
    private IConstructionProjectService constructionProjectService;

    /** 列表（分页 + 数据权限） */
    @RequiresPermissions("citms:construct:list")
    @GetMapping("/list")
    public TableDataInfo list(ConstructionProject constructionProject)
    {
        startPage();
        List<ConstructionProject> list = constructionProjectService.selectConstructionProjectList(constructionProject);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:construct:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        ConstructionProject constructionProject = new ConstructionProject();
        constructionProject.setId(id);
        return AjaxResult.success(constructionProjectService.selectConstructionProjectById(constructionProject));
    }

    /** 新增 */
    @RequiresPermissions("citms:construct:report")
    @Log(title = "建设项目", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(ConstructionProject constructionProject)
    {
        return toAjax(constructionProjectService.insertConstructionProject(constructionProject));
    }

    /** 编辑 */
    @RequiresPermissions("citms:construct:report")
    @Log(title = "建设项目", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(ConstructionProject constructionProject)
    {
        return toAjax(constructionProjectService.updateConstructionProject(constructionProject));
    }

    /** 删除（逻辑删除） */
    // R2 P1-7：删除是独立操作，不再与「新增/编辑/导入/导出」共用 report 权限位
    // （依据：把关结论 D-04「删除按钮按 OP_DELETE 权限隐藏（仅管理员）」）
    @RequiresPermissions("citms:construct:delete")
    @Log(title = "建设项目", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        ConstructionProject constructionProject = new ConstructionProject();
        constructionProject.getParams().put("ids", ids);
        return toAjax(constructionProjectService.deleteConstructionProjectByIds(constructionProject));
    }

    /** 导出 */
    @RequiresPermissions("citms:construct:report")
    @Log(title = "建设项目", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ConstructionProject constructionProject)
    {
        // P11-2 / 评审 P1-3：导出上限护栏。
        // ★ 判定必须早于 util.exportExcel(...)：该方法内部 wb.write(response.getOutputStream())
        //   即提交响应，且其 catch 只 log 不抛，之后抛异常前端只会拿到 0 字节/半截 xlsx。
        List<ConstructionProject> list = constructionProjectService.selectConstructionProjectListForExport(constructionProject);
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<ConstructionProject> util = new ExcelUtil<ConstructionProject>(ConstructionProject.class);
        util.exportExcel(response, list, "建设项目");
    }

    /** 导入 */
    @RequiresPermissions("citms:construct:report")
    @Log(title = "建设项目", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", defaultValue = "false") boolean updateSupport) throws Exception
    {
        ExcelUtil<ConstructionProject> util = new ExcelUtil<ConstructionProject>(ConstructionProject.class);
        List<ConstructionProject> constructionProjectList = util.importExcel(file.getInputStream());
        String message = constructionProjectService.importConstructionProject(constructionProjectList, updateSupport, ShiroUtils.getLoginName());
        return AjaxResult.success(message);
    }

    /** 下载导入模板 */
    @RequiresPermissions("citms:construct:report")
    @GetMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<ConstructionProject> util = new ExcelUtil<ConstructionProject>(ConstructionProject.class);
        util.importTemplateExcel(response, "建设项目");
    }

    /**
     * P6-2 从招商项目带入：按 §四.3 显式字段映射返回预填 DTO（不落库）。
     * 前端选父项后调用，填充表单，用户确认后再走 /add 或 /edit 提交。
     */
    @RequiresPermissions("citms:construct:report")
    @GetMapping("/bringFromInvest/{investId}")
    public AjaxResult bringFromInvest(@PathVariable("investId") Long investId)
    {
        ConstructionProject prefilled = constructionProjectService.bringFromInvest(investId);
        if (prefilled == null)
        {
            return AjaxResult.error("招商项目不存在或已删除，无法带入");
        }
        return AjaxResult.success(prefilled);
    }
}
