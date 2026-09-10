package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ShiroUtils;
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
    public int insertAttachment(Attachment attachment)
    {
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
        return attachmentMapper.insertAttachment(attachment);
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
}
