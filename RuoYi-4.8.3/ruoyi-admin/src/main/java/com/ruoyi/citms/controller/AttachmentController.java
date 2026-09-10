package com.ruoyi.citms.controller;

import java.util.List;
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
import com.ruoyi.citms.domain.Attachment;
import com.ruoyi.citms.service.IAttachmentService;

/**
 * 业务附件关联 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li>读权限 {@code citms:invest:list}（附件列表随业务列表可见）。</li>
 *   <li>写权限（登记/删除）统一 {@code citms:invest:report}。</li>
 *   <li>文件落盘复用 RuoYi /common/upload，本接口仅登记/查询/删除关联元数据。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/attachment")
public class AttachmentController extends BaseController
{
    @Autowired
    private IAttachmentService attachmentService;

    /** 列表（按 businessType + businessId 过滤，带数据权限） */
    @RequiresPermissions("citms:invest:list")
    @GetMapping("/list")
    public TableDataInfo list(Attachment attachment)
    {
        startPage();
        List<Attachment> list = attachmentService.selectAttachmentList(attachment);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:invest:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        Attachment attachment = new Attachment();
        attachment.setId(id);
        return AjaxResult.success(attachmentService.selectAttachmentById(attachment));
    }

    /** 登记附件元数据（文件已由前端经 /common/upload 落盘） */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "业务附件", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(Attachment attachment)
    {
        return toAjax(attachmentService.insertAttachment(attachment));
    }

    /** 删除（逻辑删除，ids 逗号分隔） */
    @RequiresPermissions("citms:invest:report")
    @Log(title = "业务附件", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        Attachment attachment = new Attachment();
        attachment.getParams().put("ids", ids);
        return toAjax(attachmentService.deleteAttachmentByIds(attachment));
    }
}
