package com.ruoyi.citms.service.impl;

import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.citms.domain.HomeQuery;
import com.ruoyi.citms.mapper.HomeMapper;
import com.ruoyi.citms.service.IHomeService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.stereotype.Service;

/**
 * 首页看板服务实现（P8-3，只读）。
 *
 * <p>架构：SQL 完整写在 HomeMapper.xml（#{} 参数化 + &lt;where&gt;/&lt;if&gt;），本层只负责
 * ① 传 HomeQuery（extends BaseEntity，满足 @DataScope 首参）；② enterpriseType 白名单校验；
 * ③ 5 分钟缓存，且缓存 key 必须含数据权限维度（deptId + dataScope + enterpriseType），
 * 否则「admin 先请求、leader1 立刻拿到全量」= 跨部门越权（本项目反复踩的静默越权家族）。
 *
 * <p>多表数据权限：一个 @DataScope 只能生成一个表别名的过滤条件，故 KPI/图表拆成 per-alias
 * 方法（招商 i / 建设 c / 土地 l / 税务 t），端点方法（无注解）按序调用。缓存读发生在切面
 * 注入 params.dataScope 之后，key 含 deptId+dataScope+enterpriseType，跨部门不串号。
 *
 * <p>口径约定（与 P8-2 对齐）：金额 /10000 归一万元；X 轴固定 1-12 月；MySQL 5.7 禁 CTE/窗口函数。
 * 只读铁律：本类与 HomeMapper 无任何 insert/update/delete。
 */
@Service
@EnableAspectJAutoProxy(exposeProxy = true)
public class HomeServiceImpl implements IHomeService
{
    private static final Logger log = LoggerFactory.getLogger(HomeServiceImpl.class);

    /** 企业类型白名单（与字典 citms_enterprise_type 一致，同 P8-2） */
    private static final String[] ENTERPRISE_TYPE_WHITELIST =
        { "STATE_OWNED", "PRIVATE", "FOREIGN", "JOINT" };

    /** 缓存有效期：5 分钟 */
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    /** 缓存 key → 结果（value 为 Object，含 data 与时间戳） */
    private final Map<String, CacheEntry> cache = new java.util.concurrent.ConcurrentHashMap<>();

    @Autowired
    private HomeMapper homeMapper;

    // ================================================================ KPI

    @Override
    public AjaxResult kpiCards(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        Object data = cached("kpi", q, () -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("invest", unwrap(proxy().investKpi(copy(q))));
            m.put("construct", unwrap(proxy().constructKpi(copy(q))));
            m.put("land", unwrap(proxy().landKpi(copy(q))));
            m.put("tax", unwrap(proxy().taxKpi(copy(q))));
            return m;
        });
        return AjaxResult.success(data);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public AjaxResult investKpi(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(homeMapper.selectInvestKpi(q));
    }

    @Override
    @DataScope(deptAlias = "c", userAlias = "c")
    public AjaxResult constructKpi(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(homeMapper.selectConstructKpi(q));
    }

    @Override
    @DataScope(deptAlias = "l", userAlias = "l")
    public AjaxResult landKpi(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(homeMapper.selectLandKpi(q));
    }

    @Override
    @DataScope(deptAlias = "t", userAlias = "t")
    public AjaxResult taxKpi(HomeQuery q)
    {
        return AjaxResult.success(homeMapper.selectTaxKpi(q));
    }

    // ================================================================ 待办

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public AjaxResult todoCount(HomeQuery q)
    {
        // 待办 = 当前用户自己的数据，按 userId 精确过滤，无权限维度差异 → 不缓存（始终新鲜）
        q.setUserId(ShiroUtils.getSysUser().getUserId());
        return AjaxResult.success(homeMapper.selectTodoCount(q));
    }

    @Override
    @DataScope(deptAlias = "a", userAlias = "a")
    public AjaxResult todoCalendar(HomeQuery q)
    {
        Object data = cached("calendar", q, () -> homeMapper.selectTodoCalendar(q));
        return AjaxResult.success(data);
    }

    // ================================================================ 图表

    @Override
    public AjaxResult charts(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        Object data = cached("charts", q, () -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("investIndustry", unwrap(proxy().investIndustry(copy(q))));
            m.put("constructProgress", unwrap(proxy().constructProgress(copy(q))));
            m.put("landUsage", unwrap(proxy().landUsage(copy(q))));
            return m;
        });
        return AjaxResult.success(data);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public AjaxResult investIndustry(HomeQuery q)
    {
        normalizeEnterpriseType(q);
        return AjaxResult.success(homeMapper.selectInvestIndustry(q));
    }

    @Override
    @DataScope(deptAlias = "c", userAlias = "c")
    public AjaxResult constructProgress(HomeQuery q)
    {
        return AjaxResult.success(homeMapper.selectConstructProgress(q));
    }

    @Override
    @DataScope(deptAlias = "l", userAlias = "l")
    public AjaxResult landUsage(HomeQuery q)
    {
        return AjaxResult.success(homeMapper.selectLandUsage(q));
    }

    // ================================================================ 缓存

    /**
     * 5 分钟缓存，key 含数据权限维度（deptId + dataScope + enterpriseType + 端点）。
     * 必须在 @DataScope 切面之后调用（切面注入 params.dataScope 后本方法才被调用），
     * 此时 q.getParams().get("dataScope") 已是当前用户的数据权限 SQL 片段。
     */
    private Object cached(String endpoint, HomeQuery q, java.util.function.Supplier<Object> loader)
    {
        String key = cacheKey(endpoint, q);
        CacheEntry entry = cache.get(key);
        long now = System.currentTimeMillis();
        if (entry != null && now - entry.ts < CACHE_TTL_MS)
        {
            return entry.data;
        }
        Object data = loader.get();
        cache.put(key, new CacheEntry(data, now));
        // 简单容量保护：超过 512 条则清空（首页端点少、key 维度有限，不会频繁触发）
        if (cache.size() > 512)
        {
            cache.clear();
            cache.put(key, new CacheEntry(data, now));
        }
        return data;
    }

    private String cacheKey(String endpoint, HomeQuery q)
    {
        Long deptId = ShiroUtils.getSysUser().getDeptId();
        Object dataScope = q.getParams() == null ? null : q.getParams().get("dataScope");
        String et = q.getEnterpriseType() == null ? "" : q.getEnterpriseType();
        return endpoint + "|" + deptId + "|" + dataScope + "|" + et;
    }

    private static class CacheEntry
    {
        final Object data;
        final long ts;

        CacheEntry(Object data, long ts)
        {
            this.data = data;
            this.ts = ts;
        }
    }

    // ================================================================ 工具

    /** 从 per-alias 方法的 AjaxResult 中取 data（切面已在被调方法上注入对应别名的 dataScope） */
    private Object unwrap(AjaxResult r)
    {
        return r.get(AjaxResult.DATA_TAG);
    }

    /** 当前 Bean 的 AOP 代理（exposeProxy=true），用于让 per-alias 调用的 @DataScope 切面生效 */
    private IHomeService proxy()
    {
        return (IHomeService) AopContext.currentProxy();
    }

    /** 复制查询参数（仅 enterpriseType），为每个 per-alias 调用提供独立实体，
     *  避免共享同一 params.dataScope 导致多别名串号（切面 clear+set 的是同一对象） */
    private HomeQuery copy(HomeQuery q)
    {
        HomeQuery c = new HomeQuery();
        c.setEnterpriseType(q.getEnterpriseType());
        return c;
    }

    /** 企业类型白名单校验：非法值置 null（等价于"全部"），同 P8-2 normalizeEnterpriseType */
    private void normalizeEnterpriseType(HomeQuery q)
    {
        String et = q.getEnterpriseType();
        if (et != null && !et.isEmpty())
        {
            boolean ok = false;
            for (String w : ENTERPRISE_TYPE_WHITELIST)
            {
                if (w.equalsIgnoreCase(et))
                {
                    ok = true;
                    break;
                }
            }
            if (!ok)
            {
                log.warn("首页看板收到非法 enterpriseType={}，已按全部处理", et);
                q.setEnterpriseType(null);
            }
        }
    }
}
