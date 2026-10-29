package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.common.core.domain.entity.SysDictData;
import com.ruoyi.citms.domain.Notice;

/**
 * 通知公告 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface INoticeService
{
    List<Notice> selectNoticeList(Notice notice);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行 */
    List<Notice> selectNoticeListForExport(Notice notice);

    Notice selectNoticeById(Notice notice);

    int insertNotice(Notice notice);

    int updateNotice(Notice notice);

    int deleteNoticeByIds(Notice notice);

    /** 发布：DRAFT/WITHDRAWN -> PUBLISHED，记录发布人/发布时间（带数据权限实体以做越权守卫） */
    int publish(Notice notice, String loginName);

    /** 撤回：PUBLISHED -> WITHDRAWN（带数据权限实体以做越权守卫） */
    int withdraw(Notice notice, String loginName);

    // ==================== 公告类型管理（字典 citms_notice_type） ====================

    /** 查询公告类型列表（字典数据，按 sort 排序） */
    List<SysDictData> selectNoticeTypeList();

    /** 新增公告类型（校验编码唯一性后写入字典） */
    int insertNoticeType(SysDictData dictData);

    /** 修改公告类型（仅允许改 label/sort/listClass/isDefault，锁定 dictType/value） */
    int updateNoticeType(SysDictData dictData);

    /** 删除公告类型（若已被公告引用则拒绝） */
    int deleteNoticeType(Long dictCode);
}
