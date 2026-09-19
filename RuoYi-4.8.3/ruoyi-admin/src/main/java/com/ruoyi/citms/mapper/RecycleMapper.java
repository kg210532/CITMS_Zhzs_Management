package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.RecycleBin;

/**
 * 回收站 Mapper（CITMS）
 *
 * @author CITMS
 */
public interface RecycleMapper
{
    /** 插入回收站记录 */
    int insertRecycleBin(RecycleBin recycleBin);

    /** 按 recycle_id 查询单条 */
    RecycleBin selectByRecycleId(String recycleId);

    /** 分页列表（is_deleted=0，支持筛选） */
    List<RecycleBin> selectRecycleList(@Param("businessType") String businessType,
                                       @Param("restoreStatus") String restoreStatus,
                                       @Param("keyword") String keyword,
                                       @Param("offset") int offset,
                                       @Param("limit") int limit);

    /** 总数（与 selectRecycleList 同条件） */
    int countRecycleList(@Param("businessType") String businessType,
                         @Param("restoreStatus") String restoreStatus,
                         @Param("keyword") String keyword);

    /** 更新恢复状态 */
    int updateRestoreStatus(@Param("recycleId") String recycleId,
                            @Param("restoreStatus") String restoreStatus,
                            @Param("updateBy") String updateBy);

    /** 彻底删除（hard delete by recycle_id） */
    int hardDeleteByRecycleId(String recycleId);
}
