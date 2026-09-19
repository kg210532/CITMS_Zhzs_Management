package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.RecycleBin;

/**
 * 回收站 业务接口（CITMS）
 *
 * @author CITMS
 */
public interface IRecycleService
{
    /** 写入删除快照（业务 Service 删除前调用） */
    void snapshotAndDelete(String businessType, Long businessId, String entityJson);

    /** 分页列表 */
    List<RecycleBin> selectRecycleList(int pageNum, int pageSize, String businessType, String restoreStatus, String keyword);

    /** 总数 */
    int countRecycleList(String businessType, String restoreStatus, String keyword);

    /** 按 recycleId 查详情 */
    RecycleBin selectByRecycleId(String recycleId);

    /** 恢复：反序列化 JSON → 重新 insert 业务行 → 附件关联恢复 → 更新状态 */
    void restore(String recycleId);

    /** 彻底删除（hard delete 回收站行） */
    void purge(String recycleId);
}
