package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.Notice;

/**
 * 通知公告 Mapper（CITMS 业务）
 *
 * @author CITMS
 */
public interface NoticeMapper
{
    /** 列表（带数据权限，别名 i + ${params.dataScope}） */
    List<Notice> selectNoticeList(Notice notice);

    /** 详情 */
    Notice selectNoticeById(Long id);

    /** 详情（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    Notice selectNoticeByIdAuth(Notice notice);

    /** 按 notice_id 查询（导入/去重用） */
    Notice selectNoticeByNoticeId(String noticeId);

    /** 插入（仅业务字段） */
    int insertNotice(Notice notice);

    /** 更新（保留归属字段） */
    int updateNotice(Notice notice);

    /** 逻辑删除 */
    int deleteNoticeByIds(Long[] ids);
}
