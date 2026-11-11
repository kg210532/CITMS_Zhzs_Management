package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.StatusTransition;

/**
 * 状态流转配置 Mapper（R2 P1-9 / 批次 4-E）
 *
 * <p>只读：规则由 SQL 增量脚本维护（{@code sql/r4_03_transition_narrow.sql}），
 * 应用侧不写入，避免代码与配置互相覆盖。</p>
 *
 * @author CITMS
 */
public interface StatusTransitionMapper
{
    /**
     * 按业务类型取全部规则（含 FORWARD 与 REVERSE）
     *
     * @param businessType INVESTMENT / CONSTRUCTION / LAND
     * @return 规则列表；无配置时返回空列表（调用方需按「未配置」处理）
     */
    List<StatusTransition> selectByBusinessType(@Param("businessType") String businessType);
}
