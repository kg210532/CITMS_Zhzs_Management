package com.ruoyi.citms.util;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 审核态守卫（R2 验收 P0-2，批次 1-B）
 *
 * <p><b>背景</b>：审核状态（{@code audit_status}）是<b>流程态</b>——按 PRD 3.1.1
 * 「审核通过后数据正式入库，进入数据中心」，它只能由<b>审核引擎</b>改写，
 * 业务表单（新增/编辑/导入）一律不得写入。</p>
 *
 * <p><b>原漏洞</b>：4 个业务服务的新增/导入路径都是「仅当为空才置 DRAFT」，
 * 于是前端只要带上 {@code auditStatus=APPROVED} 就能让数据一入库就是「已通过」，
 * 绕过审核环节直接进入数据中心（R2 验收实测复现：
 * {@code POST /citms/invest/add} 带 {@code auditStatus=APPROVED} → 落库 {@code APPROVED}）。</p>
 *
 * <p><b>本守卫的统一语义</b>：</p>
 * <ul>
 *   <li><b>新增（insert）</b>：<b>无条件</b>置 {@code DRAFT}——业务表单不能创建
 *       「已通过」的数据，也不需要读库内值。</li>
 *   <li><b>编辑（update）</b>：允许业务表单写回 {@code DRAFT} / {@code REJECTED}
 *       （被驳回后重新编辑，仍处于待审状态）；若传入 {@code APPROVED}，
 *       <b>强制回退为库内当前值</b>并记 warn 日志——<b>不能静默吞掉</b>
 *       （前端伪造审核态属异常行为，须留痕可追溯）。</li>
 * </ul>
 *
 * <p><b>为什么编辑要「回退到库内值」而不是「一律置 DRAFT」</b>：编辑路径用
 * {@code BeanUtils.copyProperties} 把入参非空字段覆盖到库内实体上，若这里强行置
 * {@code DRAFT}，会把已被审核通过的记录（{@code APPROVED}）改回待审——等于让
 * 上报人每次编辑都「撤销」审核结论。故正确做法是<b>保留库内真值</b>。</p>
 *
 * @author CITMS
 */
public final class AuditStatusGuard
{
    private static final Logger log = LoggerFactory.getLogger(AuditStatusGuard.class);

    /** 草稿：待提交/待审核 */
    public static final String DRAFT = "DRAFT";

    /** 已驳回：可由业务表单编辑后重新提交 */
    public static final String REJECTED = "REJECTED";

    /** 已通过：仅审核引擎可写入 */
    public static final String APPROVED = "APPROVED";

    private AuditStatusGuard()
    {
    }

    /**
     * 新增入口：<b>无条件</b>置 {@code DRAFT}。
     *
     * @param incoming 前端传入的审核态（忽略其值，仅用于日志留痕）
     * @return 应当落库的审核态（恒为 {@code DRAFT}）
     */
    public static String applyOnInsert(String incoming)
    {
        if (APPROVED.equalsIgnoreCase(incoming))
        {
            // 伪造审核态属异常行为，记 warn 留痕（不阻断业务：数据仍以 DRAFT 落库）
            log.warn("[审核态守卫] 新增请求试图指定审核态 APPROVED，已强制回落为 DRAFT（操作人={}）",
                    currentOperator());
        }
        return DRAFT;
    }

    /**
     * 编辑入口：白名单放行 {@code DRAFT} / {@code REJECTED}；
     * 传入 {@code APPROVED}（或其它非法值）时<b>强制回退为库内当前值</b>。
     *
     * @param incoming      前端传入的审核态（可为空）
     * @param currentInDb   库内当前审核态（编辑路径的 existing 实体取值）
     * @return 应当落库的审核态
     */
    public static String applyOnEdit(String incoming, String currentInDb)
    {
        if (StringUtils.isEmpty(incoming))
        {
            // 未传：保持库内值不变（部分更新语义，不得置空）
            return currentInDb;
        }
        String upper = incoming.trim().toUpperCase();
        if (DRAFT.equals(upper) || REJECTED.equals(upper))
        {
            return upper;
        }
        if (APPROVED.equals(upper))
        {
            // 前端伪造「已通过」：回退为库内真值并留痕
            log.warn("[审核态守卫] 编辑请求试图指定审核态 APPROVED，已强制回退为库内值 {}（操作人={}）",
                    currentInDb, currentOperator());
            return currentInDb;
        }
        // 其它非法值：同样回退为库内值（不抛异常，避免打断正常编辑）
        log.warn("[审核态守卫] 编辑请求传入非法审核态 {}，已强制回退为库内值 {}（操作人={}）",
                incoming, currentInDb, currentOperator());
        return currentInDb;
    }

    /**
     * 取当前登录人（仅用于日志留痕；取不到不影响主流程）。
     */
    private static String currentOperator()
    {
        try
        {
            return com.ruoyi.common.utils.ShiroUtils.getLoginName();
        }
        catch (Exception e)
        {
            return "unknown";
        }
    }

    /**
     * 断言入库前的审核态合法（供自检/单测使用）。
     *
     * @param auditStatus 审核态
     * @throws ServiceException 非法时抛出
     */
    public static void assertLegal(String auditStatus)
    {
        if (!DRAFT.equals(auditStatus) && !REJECTED.equals(auditStatus) && !APPROVED.equals(auditStatus))
        {
            throw new ServiceException("非法审核状态：" + auditStatus);
        }
    }
}
