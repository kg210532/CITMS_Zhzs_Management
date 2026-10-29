package com.ruoyi.citms.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.citms.domain.AuditChangeDetail;
import com.ruoyi.citms.domain.AuditFieldMeta;
import com.ruoyi.citms.domain.AuditRecord;
import com.ruoyi.citms.service.IAuditService;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;

/**
 * 审核记录 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：读权限 {@code citms:audit:list}；写权限（新增/编辑/删除/提交/通过/驳回/导出）
 * 统一 {@code citms:audit:report}。工作流状态机在 Service 层校验。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/audit")
public class AuditController extends BaseController
{
    @Autowired
    private IAuditService auditService;

    @RequiresPermissions("citms:audit:list")
    @GetMapping("/list")
    public TableDataInfo list(AuditRecord auditRecord)
    {
        startPage();
        List<AuditRecord> list = auditService.selectAuditList(auditRecord);
        return getDataTable(list);
    }

    @RequiresPermissions("citms:audit:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        AuditRecord auditRecord = new AuditRecord();
        auditRecord.setId(id);
        return AjaxResult.success(auditService.selectAuditById(auditRecord));
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(AuditRecord auditRecord)
    {
        int rows = auditService.insertAudit(auditRecord);
        return toAjax(rows);
    }

    /**
     * R-08/R-09: 原子化 add+submit 端点。
     * 业务页「提交审核」调用此端点，单事务内完成 insert+submit+diff+callback。
     * 返回新记录 ID，供前端后续操作（如查看变更明细）。
     */
    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.INSERT)
    @PostMapping("/addAndSubmit")
    public AjaxResult addAndSubmit(AuditRecord auditRecord)
    {
        Long newId = auditService.addAndSubmit(auditRecord);
        return AjaxResult.success(newId);
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(AuditRecord auditRecord)
    {
        return toAjax(auditService.updateAudit(auditRecord));
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        AuditRecord auditRecord = new AuditRecord();
        auditRecord.getParams().put("ids", ids);
        return toAjax(auditService.deleteAuditByIds(auditRecord));
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.OTHER)
    @PostMapping("/submit/{id}")
    public AjaxResult submit(@PathVariable("id") Long id)
    {
        return toAjax(auditService.submit(id));
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.OTHER)
    @PostMapping("/pass/{id}")
    public AjaxResult pass(@PathVariable("id") Long id)
    {
        return toAjax(auditService.pass(id));
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.OTHER)
    @PostMapping("/reject/{id}")
    public AjaxResult reject(@PathVariable("id") Long id, @RequestParam("opinion") String opinion)
    {
        return toAjax(auditService.reject(id, opinion));
    }

    /**
     * 取某业务类型可参与审核比对的字段清单，供前端动态渲染「填写新值」表单。
     * 注：字面量路径 /fields 优先于 /{id}，不会与详情接口冲突。
     */
    @RequiresPermissions("citms:audit:list")
    @GetMapping("/fields")
    public AjaxResult fields(@RequestParam("businessType") String businessType)
    {
        List<AuditFieldMeta> fields = auditService.getAuditFields(businessType);
        return AjaxResult.success(fields);
    }

    /** 取某次审核的逐字段变更明细（前后值），供 ChangeCompare 对比展示 */
    @RequiresPermissions("citms:audit:list")
    @GetMapping("/changes/{auditId}")
    public AjaxResult changes(@PathVariable("auditId") String auditId)
    {
        List<AuditChangeDetail> details = auditService.getChangeDetails(auditId);
        return AjaxResult.success(details);
    }

    @RequiresPermissions("citms:audit:report")
    @Log(title = "审核记录", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, AuditRecord auditRecord)
    {
        List<AuditRecord> list = auditService.selectAuditListForExport(auditRecord);
        // P11-2 / 评审 P1-3：导出上限护栏（判定必须早于 util.exportExcel，见 ExportLimits 类注释）
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<AuditRecord> util = new ExcelUtil<AuditRecord>(AuditRecord.class);
        util.exportExcel(response, list, "审核记录");
    }
}
