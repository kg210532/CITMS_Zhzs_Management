package com.ruoyi.citms.mapper;

import java.util.Date;
import java.util.List;

/**
 * 节假日 Mapper（CITMS，P10-2）
 *
 * <p>对应表 citms_holiday。供超时提醒定时任务读取非工作日集合。</p>
 *
 * @author CITMS
 */
public interface HolidayMapper
{
    /**
     * 查询所有非工作日（is_workday = 0）的日期列表。
     *
     * @return 非工作日日期集合（java.util.Date，仅含年月日）
     */
    List<Date> selectNonWorkdayDates();

    /**
     * 查询所有调休上班日（is_workday = 1）的日期列表。
     *
     * @return 调休上班日日期集合（java.util.Date，仅含年月日）
     */
    List<Date> selectExtraWorkdayDates();
}
