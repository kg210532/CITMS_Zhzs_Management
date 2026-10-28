package com.ruoyi.citms.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.AuditCallbackRetry;

/**
 * 审核状态回流补偿 Mapper（CITMS，P11-1）
 *
 * <p>纯接口，由 {@code @MapperScan("com.ruoyi.**.mapper")} 统一扫描；
 * XML 位于 resources/mapper/citms/AuditCallbackRetryMapper.xml。</p>
 *
 * @author CITMS
 */
public interface AuditCallbackRetryMapper
{
    /**
     * 落一行补偿记录。命中唯一键 uk_type_biz_status 时重置为待重试
     * （retry_count 归零、status 回 WAITING），不堆叠重复行。
     */
    int insertOrResetRetry(AuditCallbackRetry retry);

    /** 取待重试记录（status='WAITING' 且 retry_count 未达上限） */
    List<AuditCallbackRetry> selectWaitingList(@Param("maxRetry") int maxRetry);

    /** 重试计数 +1，并刷新失败原因 / 补偿状态 / 更新时间 */
    int increaseRetry(@Param("id") Long id, @Param("lastError") String lastError,
            @Param("status") String status, @Param("updateTime") Date updateTime);

    /** 回流成功，删除补偿行 */
    int deleteById(@Param("id") Long id);

    /** 按业务对象统计补偿行数（供自测/排查使用） */
    int countByBusiness(@Param("businessType") String businessType, @Param("businessId") Long businessId);
}
