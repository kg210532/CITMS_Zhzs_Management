package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.Notice;
import com.ruoyi.citms.mapper.NoticeMapper;
import com.ruoyi.citms.service.INoticeService;
import com.ruoyi.citms.util.HtmlSanitizer;

/**
 * 通知公告 业务实现（CITMS）
 *
 * @author CITMS
 */
@Service
public class NoticeServiceImpl implements INoticeService
{
    @Autowired
    private NoticeMapper noticeMapper;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<Notice> selectNoticeList(Notice notice)
    {
        return noticeMapper.selectNoticeList(notice);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public Notice selectNoticeById(Notice notice)
    {
        Notice record = noticeMapper.selectNoticeByIdAuth(notice);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertNotice(Notice notice)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        notice.setCreateBy(loginName);
        notice.setCreateTime(now);
        notice.setUpdateBy(loginName);
        notice.setUpdateTime(now);
        notice.setIsDeleted(0);
        // 富文本入库前白名单清洗，防存储型 XSS
        if (StringUtils.isNotEmpty(notice.getContent()))
        {
            notice.setContent(HtmlSanitizer.sanitize(notice.getContent()));
        }
        if (StringUtils.isEmpty(notice.getNoticeId()))
        {
            notice.setNoticeId("NOT" + UUID.randomUUID().toString().replace("-", "").substring(0, 14));
        }
        if (StringUtils.isEmpty(notice.getStatus()))
        {
            notice.setStatus("DRAFT");
        }
        // 归属：当前登录人作为发布人，部门/用户列供数据权限过滤
        Long userId = ShiroUtils.getUserId();
        notice.setPublisherId(userId);
        com.ruoyi.common.core.domain.entity.SysUser user = ShiroUtils.getSysUser();
        notice.setDeptId(user != null ? user.getDeptId() : null);
        notice.setUserId(userId);
        return noticeMapper.insertNotice(notice);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateNotice(Notice notice)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        // 仅覆盖非空字段（content 同样清洗），保留归属字段
        if (StringUtils.isNotEmpty(notice.getTitle()))
        {
            existing.setTitle(notice.getTitle());
        }
        if (StringUtils.isNotEmpty(notice.getNoticeType()))
        {
            existing.setNoticeType(notice.getNoticeType());
        }
        if (notice.getContent() != null)
        {
            existing.setContent(HtmlSanitizer.sanitize(notice.getContent()));
        }
        if (notice.getRemindMethod() != null)
        {
            existing.setRemindMethod(notice.getRemindMethod());
        }
        if (StringUtils.isNotEmpty(notice.getStatus()))
        {
            existing.setStatus(notice.getStatus());
        }
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        int rows = noticeMapper.updateNotice(existing);
        // P5-修复② 乐观锁：version 不匹配说明并发修改，抛异常回滚
        if (rows == 0 && existing.getVersion() != null)
        {
            throw new ServiceException("数据已被其他用户修改，请刷新后重试");
        }
        return rows;
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int deleteNoticeByIds(Notice notice)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) notice.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            notice.setId(Long.valueOf(idStr));
            if (noticeMapper.selectNoticeByIdAuth(notice) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        return noticeMapper.deleteNoticeByIds(Convert.toLongArray(ids));
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int publish(Notice notice, String loginName)
    {
        // 越权守卫：仅可发布本部门（数据权限范围内）的公告
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        existing.setStatus("PUBLISHED");
        existing.setPublisherId(ShiroUtils.getUserId());
        existing.setPublishTime(new Date());
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        return noticeMapper.updateNotice(existing);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int withdraw(Notice notice, String loginName)
    {
        // 越权守卫：仅可撤回本部门（数据权限范围内）的公告
        Notice existing = noticeMapper.selectNoticeByIdAuth(notice);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        existing.setStatus("WITHDRAWN");
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        return noticeMapper.updateNotice(existing);
    }
}
