import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;

import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * CITMS P10-2 验收脚本 · 集成层（A3 + S2）
 *
 * 做法：通过最小 MyBatis 装置 + 反射，**直接调用交付的 AuditTimeoutTask.remindPendingAudit()**，
 * 用真实 mapper 落到真实库，然后检查 citms_message 里到底哪几条被误报。
 *
 * 🔴 本文件**故意不复刻工作日算法**：
 *   A 行 = now - 2 自然日（最多只跨 2 个工作日 → 任何正确实现都不应命中）
 *   B 行 = now - 15 自然日（远超 3 个工作日 → 任何正确实现都必须命中）
 *   用宽裕区间做判据，就不必把被测逻辑再实现一遍
 *   —— 测试里出现被测逻辑的第二份实现时，它就不构成门禁。
 *
 * 数据库连接参数经环境变量注入（见下），缺省值指向本地开发库。
 */
public class TaskProbe
{
    static int pass = 0, fail = 0;
    static final SimpleDateFormat FMT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    /** 环境变量缺省回退 */
    static String envOr(String key, String dflt)
    {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? dflt : v;
    }

    static final String DB_URL = envOr("CITMS_DB_URL",
            "jdbc:mysql://127.0.0.1:3307/ry?useUnicode=true&characterEncoding=utf8"
            + "&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false");
    static final String DB_USER = envOr("CITMS_DB_USER", "root");
    static final String DB_PWD = envOr("CITMS_DB_PWD", "password");

    static final String URL = DB_URL;
    static final String MARK = "P10ACC_" + Math.abs(new java.util.Random().nextInt(90000) + 10000);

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

    /** 既能跑 SELECT 也能跑 INSERT/DELETE 的统一入口 */
    static String q1(Connection c, String sql)
    {
        try (Statement st = c.createStatement())
        {
            boolean hasRs = st.execute(sql);
            if (!hasRs) { return null; }
            try (ResultSet rs = st.getResultSet())
            {
                if (rs.next()) { return rs.getString(1); }
            }
        }
        catch (Throwable t) { return "ERR:" + t.getMessage(); }
        return null;
    }

    public static void main(String[] args) throws Exception
    {
        System.out.println("======================================================");
        System.out.println("P10-2 验收 · 集成层（真实 AuditTimeoutTask + 真实库）");
        System.out.println("======================================================");

        Connection c = DriverManager.getConnection(URL, DB_USER, DB_PWD);
        c.setAutoCommit(true);
        long msgMaxIdBefore = Long.parseLong(q1(c, "SELECT IFNULL(MAX(id),0) FROM citms_message"));

        // ---------- S2 HolidayMapper 必须提供 extraWorkdays 查询 ----------
        boolean hasExtra = false;
        try
        {
            Class<?> hm = Class.forName("com.ruoyi.citms.mapper.HolidayMapper");
            for (Method m : hm.getMethods())
            {
                if (m.getName().equals("selectExtraWorkdayDates")) { hasExtra = true; }
            }
        }
        catch (Throwable t) { /* 下面统一报 */ }
        check("S2", "HolidayMapper 提供 selectExtraWorkdayDates()（is_workday=1 查询）", hasExtra,
                hasExtra ? "" : "未找到该方法 —— 调休上班日无法进入判据");

        // ---------- 准备两行待审单 ----------
        Date now = new Date();
        String applyA = FMT.format(new Date(now.getTime() - 2L * 86400000L));    // 至多 2 个工作日
        String applyB = FMT.format(new Date(now.getTime() - 15L * 86400000L));   // 远超 3 个工作日
        info("now = " + FMT.format(now));
        info("A 行 apply_time = " + applyA + "（now-2d，最多 2 个工作日 → 期望【不】命中）");
        info("B 行 apply_time = " + applyB + "（now-15d，远超 3 个工作日 → 期望【必须】命中）");

        String ins = "INSERT INTO citms_audit_record (audit_id,business_id,business_type,apply_reason,apply_type,"
                + "applicant_id,apply_time,status,is_deleted,dept_id,user_id,create_time) VALUES";
        q1(c, "DELETE FROM citms_audit_record WHERE audit_id LIKE '" + MARK + "%'");
        q1(c, ins + "('" + MARK + "A',900001,'INVESTMENT','P10-2 验收用','UPDATE',101,'" + applyA
                + "','PENDING',0,2031,101,NOW())");
        q1(c, ins + "('" + MARK + "B',900002,'INVESTMENT','P10-2 验收用','UPDATE',102,'" + applyB
                + "','PENDING',0,2031,102,NOW())");
        long idA = Long.parseLong(q1(c, "SELECT id FROM citms_audit_record WHERE audit_id='" + MARK + "A'"));
        long idB = Long.parseLong(q1(c, "SELECT id FROM citms_audit_record WHERE audit_id='" + MARK + "B'"));
        info("测试行 id: A=" + idA + "  B=" + idB);

        // ---------- 反射调用真实 AuditTimeoutTask ----------
        boolean invoked = false;
        String invokeErr = "";
        try
        {
            Reader r = Resources.getResourceAsReader("mb-config.xml");
            // mb-config.xml 用 ${db.*} 占位符 → 在此注入（缺省见本类常量）
            java.util.Properties dbProps = new java.util.Properties();
            dbProps.setProperty("db.url", DB_URL);
            dbProps.setProperty("db.user", DB_USER);
            dbProps.setProperty("db.pwd", DB_PWD);
            SqlSessionFactory factory = new SqlSessionFactoryBuilder().build(r, dbProps);
            SqlSession session = factory.openSession(true);

            Class<?> taskCls = Class.forName("com.ruoyi.citms.task.AuditTimeoutTask");
            Object task = taskCls.getDeclaredConstructor().newInstance();

            // 按字段类型注入 mapper（不依赖字段名，避免被改名影响）
            String[] mapperNames = { "AuditMapper", "MessageMapper", "HolidayMapper" };
            for (String mn : mapperNames)
            {
                Class<?> mc = Class.forName("com.ruoyi.citms.mapper." + mn);
                Object proxy = session.getMapper(mc);
                boolean injected = false;
                for (Field f : taskCls.getDeclaredFields())
                {
                    if (f.getType().isAssignableFrom(mc))
                    {
                        f.setAccessible(true);
                        f.set(task, proxy);
                        injected = true;
                        break;
                    }
                }
                if (!injected)
                {
                    throw new IllegalStateException("AuditTimeoutTask 里找不到可注入 " + mn + " 的字段");
                }
            }

            Method run = taskCls.getMethod("remindPendingAudit");
            run.invoke(task);
            invoked = true;
            session.close();
        }
        catch (Throwable t)
        {
            Throwable cause = (t instanceof java.lang.reflect.InvocationTargetException && t.getCause() != null)
                    ? t.getCause() : t;
            invokeErr = cause.getClass().getName() + ": " + cause.getMessage();
        }
        check("A3-0", "真实 AuditTimeoutTask.remindPendingAudit() 可被调用（真实 mapper + 真实库）",
                invoked, invoked ? "" : invokeErr);

        // ---------- 检查落库结果 ----------
        if (invoked)
        {
            String cntA = q1(c, "SELECT COUNT(*) FROM citms_message WHERE business_id=" + idA
                    + " AND msg_type='AUDIT' AND id > " + msgMaxIdBefore);
            String cntB = q1(c, "SELECT COUNT(*) FROM citms_message WHERE business_id=" + idB
                    + " AND msg_type='AUDIT' AND id > " + msgMaxIdBefore);
            info("A 行命中数 = " + cntA + "   B 行命中数 = " + cntB);

            check("A3", "2 个工作日前的待审单【不】应命中超时",
                    "0".equals(cntA),
                    "命中 " + cntA + " 条" + ("0".equals(cntA) ? "" : "  [beforeTime=now 的特征 = P0]"));

            check("A3b", "15 个自然日前的待审单【必须】命中超时",
                    !"0".equals(cntB),
                    "命中 " + cntB + " 条");
        }

        // ---------- 清理（恢复原状） ----------
        StringBuilder msgIds = new StringBuilder();
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT msg_id FROM citms_message WHERE id > " + msgMaxIdBefore))
        {
            while (rs.next())
            {
                if (msgIds.length() > 0) { msgIds.append("','"); }
                msgIds.append(rs.getString(1));
            }
        }
        if (msgIds.length() > 0)
        {
            q1(c, "DELETE FROM citms_message_receiver WHERE msg_id IN ('" + msgIds + "')");
            q1(c, "DELETE FROM citms_message WHERE id > " + msgMaxIdBefore);
        }
        q1(c, "DELETE FROM citms_audit_record WHERE audit_id LIKE '" + MARK + "%'");

        String residue = q1(c, "SELECT COUNT(*) FROM citms_audit_record WHERE audit_id LIKE '" + MARK + "%'");
        String msgNow = q1(c, "SELECT IFNULL(MAX(id),0) FROM citms_message");
        info("清理后：测试行残留 " + residue + " 条；citms_message 最大 id 回到 " + msgNow
                + "（调用前为 " + msgMaxIdBefore + "）");
        check("A3-clean", "测试数据已完全清理，库恢复原状",
                "0".equals(residue) && msgNow.equals(String.valueOf(msgMaxIdBefore)),
                "残留 " + residue + " 条");

        c.close();
        System.out.println("------------------------------------------------------");
        int total = pass + fail;
        System.out.println("集成层结果: " + pass + "/" + total + " PASS");
        System.out.println("======================================================");
        System.exit(fail == 0 ? 0 : 1);
    }
}
