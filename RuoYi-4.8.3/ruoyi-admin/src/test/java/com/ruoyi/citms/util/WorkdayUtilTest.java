package com.ruoyi.citms.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 工作日判据单测（P11-4，覆盖评审 P10-2 遗留的 WorkdayUtil）
 *
 * <p>断言全部由「日历事实」独立推导（哪天是周几、跳过哪些日），不复刻被测算法。</p>
 */
class WorkdayUtilTest
{
    private static Date at(int y, int m, int d, int hour, int min, int sec)
    {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d, hour, min, sec);
        return c.getTime();
    }

    private static String ymd(Date d)
    {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH));
    }

    @Test
    @DisplayName("base 为 null 抛 IllegalArgumentException")
    void nullBaseRejected()
    {
        assertThrows(IllegalArgumentException.class,
                () -> WorkdayUtil.addWorkdays(null, 1, new HashSet<Date>(), new HashSet<Date>()));
    }

    @Test
    @DisplayName("n <= 0 抛 IllegalArgumentException（0 与负数）")
    void nonPositiveNRejected()
    {
        Date base = at(2026, 10, 26, 9, 0, 0);
        assertThrows(IllegalArgumentException.class,
                () -> WorkdayUtil.addWorkdays(base, 0, new HashSet<Date>(), new HashSet<Date>()));
        assertThrows(IllegalArgumentException.class,
                () -> WorkdayUtil.addWorkdays(base, -3, new HashSet<Date>(), new HashSet<Date>()));
    }

    @Test
    @DisplayName("周一回退 5 个工作日 = 上周一（跨周末自动跳过）")
    void backFiveWorkdaysSkipsWeekend()
    {
        // 2026-10-26 是周一；往前 5 个工作日：23(五) 22(四) 21(三) 20(二) 19(一)
        Date result = WorkdayUtil.addWorkdays(at(2026, 10, 26, 9, 0, 0), 5,
                new HashSet<Date>(), new HashSet<Date>());
        assertEquals("2026-10-19", ymd(result));
    }

    @Test
    @DisplayName("nonWorkdays 命中的工作日被跳过（国庆/调休类）")
    void nonWorkdaySkipped()
    {
        Set<Date> nonWorkdays = new HashSet<Date>();
        nonWorkdays.add(at(2026, 10, 20, 0, 0, 0));
        // 跳过 10-20 后，5 个工作日落在 23 22 21 19 16
        Date result = WorkdayUtil.addWorkdays(at(2026, 10, 26, 9, 0, 0), 5, nonWorkdays,
                new HashSet<Date>());
        assertEquals("2026-10-16", ymd(result));
    }

    @Test
    @DisplayName("extraWorkdays（调休上班的周日）计入工作日")
    void extraWorkdayCounted()
    {
        Set<Date> extraWorkdays = new HashSet<Date>();
        extraWorkdays.add(at(2026, 10, 25, 0, 0, 0));   // 2026-10-25 是周日
        Date result = WorkdayUtil.addWorkdays(at(2026, 10, 26, 9, 0, 0), 1,
                new HashSet<Date>(), extraWorkdays);
        assertEquals("2026-10-25", ymd(result));
    }

    @Test
    @DisplayName("返回日期的时分秒与 base 保持一致")
    void timeOfDayPreserved()
    {
        Date base = at(2026, 10, 26, 13, 45, 30);
        Date result = WorkdayUtil.addWorkdays(base, 1, new HashSet<Date>(), new HashSet<Date>());
        Calendar c = Calendar.getInstance();
        c.setTime(result);
        assertEquals(13, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(45, c.get(Calendar.MINUTE));
        assertEquals(30, c.get(Calendar.SECOND));
    }

    @Test
    @DisplayName("n 超过 MAX_STEP 护栏时不死循环，仍返回结果")
    void hugeNDoesNotHang()
    {
        long t0 = System.currentTimeMillis();
        Date result = WorkdayUtil.addWorkdays(at(2026, 10, 26, 9, 0, 0), 5000,
                new HashSet<Date>(), new HashSet<Date>());
        long cost = System.currentTimeMillis() - t0;
        assertNotNull(result);
        assertTrue(cost < 5000, "护栏应让 5000 个工作日请求在毫秒级返回，实测 " + cost + "ms");
    }
}
