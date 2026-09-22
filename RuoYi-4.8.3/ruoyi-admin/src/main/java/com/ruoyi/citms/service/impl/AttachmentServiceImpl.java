package com.ruoyi.citms.service.impl;

import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.file.FileTypeUtils;
import com.ruoyi.common.utils.uuid.IdUtils;
import com.ruoyi.citms.domain.Attachment;
import com.ruoyi.citms.mapper.AttachmentMapper;
import com.ruoyi.citms.service.IAttachmentService;

/**
 * 业务附件关联 业务实现（CITMS）
 *
 * <p>文件落盘复用 RuoYi /common/upload，本服务仅管理关联元数据。
 * 数据权限：上传人归属（dept_id / user_id），list/get/remove 走 @DataScope
 * 越权守卫，与其余业务模块一致。</p>
 *
 * @author CITMS
 */
@Service
public class AttachmentServiceImpl implements IAttachmentService
{
    /** CITMS 附件上传白名单（比 RuoYi 全局列表更严格：排除 html/htm 防 XSS） */
    private static final Set<String> ALLOWED_EXTENSIONS = new HashSet<>(Arrays.asList(
            "bmp", "gif", "jpg", "jpeg", "png",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt",
            "rar", "zip", "gz", "bz2",
            "mp4", "avi", "rmvb",
            "pdf"
    ));

    /** 单文件最大 10MB（与 Spring multipart max-file-size 一致） */
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024L;

    @Autowired
    private AttachmentMapper attachmentMapper;

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public List<Attachment> selectAttachmentList(Attachment attachment)
    {
        return attachmentMapper.selectAttachmentList(attachment);
    }

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public Attachment selectAttachmentById(Attachment attachment)
    {
        Attachment record = attachmentMapper.selectAttachmentByIdAuth(attachment);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public Attachment selectAttachmentForDownload(Attachment attachment)
    {
        // 必须传入实体（而非裸 id）：@DataScope 切面只为 BaseEntity 型首参注入
        // params.dataScope，否则数据权限条件会静默失效
        Attachment record = attachmentMapper.selectAttachmentByIdAuth(attachment);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        if (StringUtils.isEmpty(record.getFilePath()))
        {
            throw new ServiceException("附件存储路径缺失，无法下载");
        }
        return record;
    }

    @Override
    public int insertAttachment(Attachment attachment)
    {
        validateAttachment(attachment);

        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        attachment.setCreateBy(loginName);
        attachment.setCreateTime(now);
        attachment.setUpdateBy(loginName);
        attachment.setUpdateTime(now);
        attachment.setIsDeleted(0);
        if (attachment.getUploadBy() == null || attachment.getUploadBy().isEmpty())
        {
            attachment.setUploadBy(loginName);
        }
        if (attachment.getUploadTime() == null)
        {
            attachment.setUploadTime(now);
        }
        // 归属信息：以当前登录人为上传人（数据权限过滤专用列）
        Long userId = ShiroUtils.getUserId();
        SysUser user = ShiroUtils.getSysUser();
        attachment.setDeptId(user != null ? user.getDeptId() : null);
        attachment.setUserId(userId);

        // P1 旧列补齐（方案 A 保留旧结构，三列均为 NOT NULL，不写则 INSERT 失败）：
        // ① attachment_id —— 业务唯一标识（UNIQUE uk_attach_id，varchar(32)）
        //    必须用 fastSimpleUUID()：去横线 32 位，恰好填满列宽；
        //    fastUUID() 为带横线 36 位，会 trigger Data too long 截断 error
        if (StringUtils.isEmpty(attachment.getAttachmentId()))
        {
            attachment.setAttachmentId(IdUtils.fastSimpleUUID());
        }
        // ② file_type —— 文件名后缀，非法/无后缀时回退 octet-stream 语义占位
        if (StringUtils.isEmpty(attachment.getFileType()))
        {
            String ext = FileTypeUtils.getFileType(attachment.getFileName());
            attachment.setFileType(StringUtils.isEmpty(ext) ? "unknown" : ext.toLowerCase());
        }
        // ③ uploader_id —— 上传人用户ID
        if (attachment.getUploaderId() == null)
        {
            attachment.setUploaderId(userId);
        }
        return attachmentMapper.insertAttachment(attachment);
    }

    /** P9-3 附件上传校验：文件类型白名单 + 文件大小上限 */
    private void validateAttachment(Attachment attachment)
    {
        if (StringUtils.isEmpty(attachment.getFileName()))
        {
            throw new ServiceException("文件名不能为空");
        }
        if (StringUtils.isEmpty(attachment.getFilePath()))
        {
            throw new ServiceException("文件路径不能为空");
        }
        String ext = FileTypeUtils.getFileType(attachment.getFileName());
        if (StringUtils.isEmpty(ext) || !ALLOWED_EXTENSIONS.contains(ext.toLowerCase()))
        {
            throw new ServiceException("不支持的文件类型：" + ext + "（允许：" + String.join("/", ALLOWED_EXTENSIONS) + "）");
        }
        if (attachment.getFileSize() != null && attachment.getFileSize() > MAX_FILE_SIZE)
        {
            throw new ServiceException("文件大小超过限制（最大 10MB）");
        }
    }

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public int deleteAttachmentByIds(Attachment attachment)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) attachment.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            attachment.setId(Long.valueOf(idStr));
            if (attachmentMapper.selectAttachmentByIdAuth(attachment) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        return attachmentMapper.deleteAttachmentByIds(Convert.toLongArray(ids));
    }

    @Override
    public void deleteByBusiness(String businessType, Long businessId)
    {
        if (businessType == null || businessType.isEmpty() || businessId == null)
        {
            return;
        }
        attachmentMapper.deleteByBusiness(businessType, businessId);
    }

    @Override
    public int restoreByBusiness(String businessType, Long businessId)
    {
        if (businessType == null || businessType.isEmpty() || businessId == null)
        {
            return 0;
        }
        return attachmentMapper.restoreByBusiness(businessType, businessId);
    }
}
