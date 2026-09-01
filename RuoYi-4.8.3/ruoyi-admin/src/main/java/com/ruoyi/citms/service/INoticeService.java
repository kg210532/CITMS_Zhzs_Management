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

    Notice selectNoticeById(Long id);

    int insertNotice(Notice notice);

    int updateNotice(Notice notice);

    int deleteNoticeByIds(String ids);

    /** 发布：DRAFT/WITHDRAWN -> PUBLISHED，记录发布人/发布时间 */
    int publish(Long id, String loginName);

    /** 撤回：PUBLISHED -> WITHDRAWN */
    int withdraw(Long id, String loginName);
}
