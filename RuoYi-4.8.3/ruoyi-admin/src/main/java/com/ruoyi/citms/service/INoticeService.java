package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.Notice;

/**
 * 通知公告 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface INoticeService
{
    List<Notice> selectNoticeList(Notice notice);

    Notice selectNoticeById(Notice notice);

    int insertNotice(Notice notice);

    int updateNotice(Notice notice);

    int deleteNoticeByIds(Notice notice);

    /** 发布：DRAFT/WITHDRAWN -> PUBLISHED，记录发布人/发布时间（带数据权限实体以做越权守卫） */
    int publish(Notice notice, String loginName);

    /** 撤回：PUBLISHED -> WITHDRAWN（带数据权限实体以做越权守卫） */
    int withdraw(Notice notice, String loginName);
}
