package com.ruoyi.citms.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.citms.domain.Attachment;
import com.ruoyi.citms.service.IAttachmentService;

/**
 * 业务附件关联 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：
 * <ul>
 *   <li><b>R-12 权限泛化</b>：附件为跨模块共享能力，不再借用 {@code citms:invest:*}，
 *       改用专属权限——读 {@code citms:attachment:list}、写 {@code citms:attachment:report}。</li>
 *   <li>文件落盘复用 RuoYi /common/upload，本接口仅登记/查询/下载/删除关联元数据。</li>
 *   <li><b>R-11 / D-5=B</b>：下载走 {@code GET /citms/attachment/download/{id}}，
 *       经 Shiro 功能权限 + 部门数据权限双重校验，替代原先无鉴权的 {@code /profile/**} 静态映射。</li>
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
    @RequiresPermissions("citms:attachment:list")
    @GetMapping("/list")
    public TableDataInfo list(Attachment attachment)
    {
        startPage();
        List<Attachment> list = attachmentService.selectAttachmentList(attachment);
        return getDataTable(list);
    }

    /** 详情 */
    @RequiresPermissions("citms:attachment:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        Attachment attachment = new Attachment();
        attachment.setId(id);
        return AjaxResult.success(attachmentService.selectAttachmentById(attachment));
    }

    /**
     * 附件下载（R-11 / D-5=B：走接口鉴权，替代无鉴权的 /profile/** 静态映射）。
     *
     * <p>鉴权链路：① Shiro 功能权限 {@code citms:attachment:list}；
     * ② 服务层 {@code @DataScope} 部门数据权限越权守卫（越权抛 ServiceException，
     * 因前端请求 Accept 头含 application/json，异常经 GlobalExceptionHandler 返回 JSON）。
     * 双重校验通过后按元数据 file_path 定位物理文件并以附件形式写出。</p>
     */
    @RequiresPermissions("citms:attachment:list")
    @GetMapping("/download/{id}")
    public void download(@PathVariable("id") Long id, HttpServletResponse response) throws Exception
    {
        // 越权守卫 + 元数据完整性校验（失败抛 ServiceException -> JSON 提示）
        // 注意：必须传实体而非裸 id，否则 @DataScope 注入失效导致守卫被绕过
        Attachment query = new Attachment();
        query.setId(id);
        Attachment record = attachmentService.selectAttachmentForDownload(query);

        // 防目录上跳 / 非法扩展名（与 RuoYi 通用下载同一套白名单）
        if (!FileUtils.checkAllowDownload(record.getFileName()))
        {
            throw new ServiceException("文件名称非法，不允许下载：" + record.getFileName());
        }

        // file_path 为 /profile/... 相对路径，拼接 profile 根目录得到物理路径
        String downloadPath = RuoYiConfig.getProfile() + FileUtils.stripPrefix(record.getFilePath());

        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        // 以原始文件名作为下载名（内部做 RFC 5987 编码，兼容中文）
        FileUtils.setAttachmentResponseHeader(response, record.getFileName());
        FileUtils.writeBytes(downloadPath, response.getOutputStream());
    }

    /** 登记附件元数据（文件已由前端经 /common/upload 落盘） */
    @RequiresPermissions("citms:attachment:report")
    @Log(title = "业务附件", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(Attachment attachment)
    {
        return toAjax(attachmentService.insertAttachment(attachment));
    }

    /** 删除（逻辑删除，ids 逗号分隔） */
    @RequiresPermissions("citms:attachment:report")
    @Log(title = "业务附件", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        Attachment attachment = new Attachment();
        attachment.getParams().put("ids", ids);
        return toAjax(attachmentService.deleteAttachmentByIds(attachment));
    }
}
