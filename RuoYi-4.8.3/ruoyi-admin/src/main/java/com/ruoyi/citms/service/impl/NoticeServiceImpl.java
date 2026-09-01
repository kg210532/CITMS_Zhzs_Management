package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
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
    public Notice selectNoticeById(Long id)
    {
        return noticeMapper.selectNoticeById(id);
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
    public int updateNotice(Notice notice)
    {
        Notice existing = noticeMapper.selectNoticeById(notice.getId());
        if (existing == null)
        {
            return 0;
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
        return noticeMapper.updateNotice(existing);
    }

    @Override
    public int deleteNoticeByIds(String ids)
    {
        return noticeMapper.deleteNoticeByIds(Convert.toLongArray(ids));
    }

    @Override
    public int publish(Long id, String loginName)
    {
        Notice existing = noticeMapper.selectNoticeById(id);
        if (existing == null)
        {
            return 0;
        }
        existing.setStatus("PUBLISHED");
        existing.setPublisherId(ShiroUtils.getUserId());
        existing.setPublishTime(new Date());
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        return noticeMapper.updateNotice(existing);
    }

    @Override
    public int withdraw(Long id, String loginName)
    {
        Notice existing = noticeMapper.selectNoticeById(id);
        if (existing == null)
        {
            return 0;
        }
        existing.setStatus("WITHDRAWN");
        existing.setUpdateBy(loginName);
        existing.setUpdateTime(new Date());
        return noticeMapper.updateNotice(existing);
    }
}
