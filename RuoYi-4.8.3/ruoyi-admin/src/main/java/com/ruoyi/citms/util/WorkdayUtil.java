package com.ruoyi.citms.util;

import java.util.Calendar;
import java.util.Date;
import java.util.Set;

/**
 * 工作日计算工具（CITMS，P10-2）
 *
 * <p>无状态工具方法：给定基准日期，向前回退 N 个「工作日」。工作日三段判定（按天比较）：
 * <ol>
 *   <li>若落在调休上班日集合（<code>citms_holiday.is_workday = 1</code>）→ 是工作日</li>
 *   <li>否则若落在法定节假日集合（<code>citms_holiday.is_workday = 0</code>）→ 非工作日</li>
 *   <li>否则 → 周六、周日为非工作日，其余为工作日</li>
 * </ol>
 * 混装表必须用三段判定：简化写法「排除周六/周日 + 排除 is_workday=0」会把调休上班的周末
 * 误判为休息日。</p>
 *
 * <p>回步语义：从 base 起连续回退，每遇到一个非工作日不计数直接跳过，直到累计回退 N 个工作日止。
 * 返回日期的时分秒与 base 保持一致。</p>
 *
 * @author CITMS
 */
public final class WorkdayUtil
{
    private WorkdayUtil()
    {
    }

    /**
     * 从 base 回退 n 个工作日（n > 0）。
     *
     * @param base          基准日期（当日不计入回步起点）
     * @param n             需回退的工作日数量（正整数；n &lt;= 0 抛 IllegalArgumentException）
     * @param nonWorkdays   非工作日集合（citms_holiday 中 is_workday=0 的日期，按天比较）
     * @param extraWorkdays 调休上班日集合（citms_holiday 中 is_workday=1 的日期，按天比较）
     * @return 回退 n 个工作日后的日期（时分秒与 base 保持一致）
     */
    public static Date addWorkdays(Date base, int n, Set<Date> nonWorkdays, Set<Date> extraWorkdays)
    {
        if (base == null)
        {
            throw new IllegalArgumentException("addWorkdays: base 不能为 null");
        }
        if (n <= 0)
        {
            throw new IllegalArgumentException("addWorkdays: n 必须为正整数，收到 " + n);
        }
        Calendar cal = Calendar.getInstance();
        cal.setTime(base);
        int counted = 0;
        int guard = 0;
        final int MAX_STEP = 4000;
        while (counted < n)
        {
            cal.add(Calendar.DAY_OF_MONTH, -1);
            if (isWorkday(cal, nonWorkdays, extraWorkdays))
            {
                counted++;
            }
            if (++guard > MAX_STEP)
            {
                break;
            }
        }
        return cal.getTime();
    }

    /**
     * 三段工作日判据（按天比较，忽略时分秒）。
     */
    private static boolean isWorkday(Calendar cal, Set<Date> nonWorkdays, Set<Date> extraWorkdays)
    {
        Calendar probe = toDayStart(cal);
        if (extraWorkdays != null && containsDay(extraWorkdays, probe))
        {
            return true; // 调休上班日，要上班
        }
        if (nonWorkdays != null && containsDay(nonWorkdays, probe))
        {
            return false; // 法定节假日
        }
        int week = cal.get(Calendar.DAY_OF_WEEK);
        return !(week == Calendar.SATURDAY || week == Calendar.SUNDAY);
    }

    private static Calendar toDayStart(Calendar src)
    {
        Calendar c = Calendar.getInstance();
        c.setTime(src.getTime());
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    private static boolean containsDay(Set<Date> days, Calendar probe)
    {
        if (days == null || days.isEmpty())
        {
            return false;
        }
        Date probeDay = probe.getTime();
        for (Date d : days)
        {
            if (d == null)
            {
                continue;
            }
            Calendar dc = toDayStart(Calendar.getInstance());
            dc.setTime(d);
            if (dc.getTime().equals(probeDay))
            {
                return true;
            }
        }
        return false;
    }
}
