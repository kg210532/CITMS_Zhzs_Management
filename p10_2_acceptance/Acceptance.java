import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * CITMS P10-2 验收脚本 · 单元层（A1 / A2 / A4 + S0 / S1）
 *
 * 设计原则：
 *  1. 全程 **反射调用交付的源文件编译产物** —— 直接测交付的类，不读实现代码、不依赖任何自述结论。
 *  2. **禁止在本文件里重写被测算法** —— 断言用的是「独立推导出的期望值」与「宽裕区间」，
 *     而不是把算法再实现一遍
 *     —— 测试里出现被测逻辑的第二份实现时，它就不构成门禁。
 *  3. 反射探测参数个数，以便对「旧 3 参签名」与「新 4 参签名」都能给出有意义的诊断。
 *
 * 数据库连接参数经环境变量注入（见下），缺省值指向本地开发库。
 */
public class Acceptance
{
    static int pass = 0, fail = 0;
    static final SimpleDateFormat FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    static final String[] WD = { "周日", "周一", "周二", "周三", "周四", "周五", "周六" };

    /** 环境变量缺省回退 */
    static String envOr(String key, String dflt)
    {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? dflt : v;
    }

    static final String URL = envOr("CITMS_DB_URL",
            "jdbc:mysql://127.0.0.1:3307/ry?useUnicode=true&characterEncoding=utf8"
            + "&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false");
    static final String DB_USER = envOr("CITMS_DB_USER", "root");
    static final String DB_PWD = envOr("CITMS_DB_PWD", "password");

    static String wd(Date d)
    {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return WD[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    static Date at(String s) throws Exception
    {
        return FMT.parse(s);
    }

    static String fmt(Date d)
    {
        return d == null ? "null" : FMT.format(d);
    }

    static void check(String id, String desc, boolean ok, String detail)
    {
        System.out.println((ok ? "  [PASS] " : "  [FAIL] ") + id + "  " + desc
                + (detail == null || detail.isEmpty() ? "" : "   -> " + detail));
        if (ok) { pass++; } else { fail++; }
    }

    static void info(String s)
    {
        System.out.println("         " + s);
    }

    /** 从真实库读取日期集合（真数据，不是硬编码） */
    static Set<Date> loadDateSet(String where)
    {
        Set<Date> out = new HashSet<>();
        try (Connection c = DriverManager.getConnection(URL, DB_USER, DB_PWD);
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT holiday_date FROM citms_holiday WHERE " + where))
        {
            Calendar cal = Calendar.getInstance();
            while (rs.next())
            {
                Date sd = rs.getDate(1);
                cal.setTime(sd);
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                out.add(cal.getTime());
            }
        }
        catch (Throwable t)
        {
            System.out.println("  [WARN] 读 citms_holiday 失败（A4 将无法验证）：" + t);
        }
        return out;
    }

    static boolean hasDay(Set<Date> set, String ymd)
    {
        for (Date d : set)
        {
            Calendar c = Calendar.getInstance();
            c.setTime(d);
            String s = String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                    c.get(Calendar.DAY_OF_MONTH));
            if (s.equals(ymd)) { return true; }
        }
        return false;
    }

    static Method findAddWorkdays() throws Exception
    {
        Class<?> wu = Class.forName("com.ruoyi.citms.util.WorkdayUtil");
        Method best = null;
        for (Method m : wu.getMethods())
        {
            if (m.getName().equals("addWorkdays") && Modifier.isStatic(m.getModifiers())
                    && Date.class.equals(m.getReturnType()))
            {
                if (best == null || m.getParameterCount() > best.getParameterCount()) { best = m; }
            }
        }
        return best;
    }

    static Date call(Method m, Date base, int n, Set<Date> nonWd, Set<Date> extraWd) throws Exception
    {
        Object[] args;
        if (m.getParameterCount() == 3) { args = new Object[] { base, n, nonWd }; }
        else if (m.getParameterCount() == 4) { args = new Object[] { base, n, nonWd, extraWd }; }
        else { throw new IllegalStateException("addWorkdays 参数个数不受支持: " + m.getParameterCount()); }
        try
        {
            return (Date) m.invoke(null, args);
        }
        catch (java.lang.reflect.InvocationTargetException e)
        {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) { throw (Exception) cause; }
            throw new RuntimeException(cause);
        }
    }

    /** 把 double 形式的“自然日差”打出来，差 0 就是本次 P0 的特征 */
    static long dayDiff(Date a, Date b)
    {
        return Math.round((a.getTime() - b.getTime()) / 86400000.0);
    }

    public static void main(String[] args) throws Exception
    {
        System.out.println("======================================================");
        System.out.println("P10-2 验收 · 单元层");
        System.out.println("======================================================");

        Method m;
        try
        {
            m = findAddWorkdays();
        }
        catch (Throwable t)
        {
            System.out.println("  [FAIL] S0  WorkdayUtil.addWorkdays 不存在：" + t);
            System.out.println("结果: 0/" + 1 + " PASS");
            System.exit(1);
            return;
        }
        if (m == null)
        {
            System.out.println("  [FAIL] S0  找不到 public static Date addWorkdays(...)");
            System.exit(1);
            return;
        }

        // ---------- S0 签名 ----------
        boolean sigOk = (m.getParameterCount() == 4);
        check("S0", "签名符合规格 addWorkdays(Date,int,Set,Set)",
                sigOk,
                "实际签名: " + m.getName() + "(" + m.getParameterCount() + " params)"
                        + (sigOk ? "" : "  [规格 §139 要求 4 参：nonWorkdays + extraWorkdays]"));

        Set<Date> empty = new HashSet<>();

        // ---------- S1 n<=0 必须显形，禁止静默返回 ----------
        for (int badN : new int[] { 0, -3 })
        {
            boolean threw = false;
            String detail;
            try
            {
                Date r = call(m, at("2026-09-21 10:00:00"), badN, empty, empty);
                detail = "返回了 " + fmt(r) + "（静默返回 = 本次事故的放大器）";
            }
            catch (IllegalArgumentException e)
            {
                threw = true;
                detail = "抛 IllegalArgumentException: " + e.getMessage();
            }
            catch (Throwable t)
            {
                threw = true;
                detail = "抛出 " + t.getClass().getSimpleName() + "（可接受，但规格要求 IllegalArgumentException）";
            }
            check("S1", "n=" + badN + " 必须抛异常（禁止 return base）", threw, detail);
        }

        // ---------- A1 回退量必须真实生效 ----------
        Date base1 = at("2026-09-21 10:00:00");
        Date r1 = call(m, base1, 3, empty, empty);
        long diff1 = dayDiff(base1, r1);
        check("A1", "addWorkdays('2026-09-21 10:00', 3, 空, 空) 严格早于 base 且 >=3 自然日",
                r1.before(base1) && diff1 >= 3,
                "结果 " + fmt(r1) + "（" + wd(r1) + "），回退 " + diff1 + " 自然日"
                        + (diff1 == 0 ? "  [回退 0 天 = P0 特征]" : ""));

        // ---------- A2 精确值：纯工作日回退，不涉及节假日 ----------
        check("A2", "同一调用结果 == 2026-09-16 10:00（周三）",
                fmt(r1).startsWith("2026-09-16"),
                "结果 " + fmt(r1) + "（" + wd(r1) + "）");

        // ---------- A4 调休判据（本库真实数据） ----------
        Set<Date> nonWd = loadDateSet("is_workday = 0");
        Set<Date> extraWd = loadDateSet("is_workday = 1");
        info("真实库加载：nonWorkdays = " + nonWd.size() + " 条，extraWorkdays = " + extraWd.size() + " 条");
        info("前置校验：2026-02-15 in 调休集 = " + hasDay(extraWd, "2026-02-15")
                + "；2026-10-10 in 调休集 = " + hasDay(extraWd, "2026-10-10")
                + "；2026-02-17 in 非工作日集 = " + hasDay(nonWd, "2026-02-17"));

        Date base4a = at("2026-02-16 10:00:00");
        Date r4a = call(m, base4a, 1, nonWd, extraWd);
        check("A4a", "addWorkdays('2026-02-16 10:00', 1) == 2026-02-15（周日，但属调休上班日）",
                fmt(r4a).startsWith("2026-02-15"),
                "结果 " + fmt(r4a) + "（" + wd(r4a) + "）"
                        + (fmt(r4a).startsWith("2026-02-13") ? "  [把调休周日当休息日排掉了 = 简化判据特征]" : ""));

        Date base4b = at("2026-10-12 10:00:00");
        Date r4b = call(m, base4b, 1, nonWd, extraWd);
        check("A4b", "addWorkdays('2026-10-12 10:00', 1) == 2026-10-10（周六，但属调休上班日）",
                fmt(r4b).startsWith("2026-10-10"),
                "结果 " + fmt(r4b) + "（" + wd(r4b) + "）"
                        + (fmt(r4b).startsWith("2026-10-09") ? "  [把调休周六当休息日排掉了 = 简化判据特征]" : ""));

        System.out.println("------------------------------------------------------");
        int total = pass + fail;
        System.out.println("单元层结果: " + pass + "/" + total + " PASS");
        System.out.println("======================================================");
        System.exit(fail == 0 ? 0 : 1);
    }
}
