package com.ruoyi.citms.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.citms.domain.StatusTransition;
import com.ruoyi.citms.mapper.StatusTransitionMapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;

/**
 * 状态流转守卫（R2 验收 P1-9，批次 4-E）
 *
 * <p><b>背景（先看这条）</b>：状态流转配置表 {@code citms_status_transition} 自 P0 起就在库里，
 * 但 {@code com.ruoyi.citms} 代码<b>从未读取它</b>——收窄前全库 grep 零命中。
 * 也就是说，此前「暂停/搁置可以回到任意正向状态」并非某段代码的 bug，
 * 而是<b>根本没有代码在执行这张表</b>：前端下拉框 7 个状态随便选，服务端照单全收。</p>
 *
 * <p><b>本守卫做两件事</b>：</p>
 * <ol>
 *   <li><b>拦截</b>：把「允许的流转」从配置表读出来，非法流转直接抛
 *       {@link ServiceException}（带中文说明与可选目标），而不是静默落库。</li>
 *   <li><b>维护 {@code prev_status}</b>：进入挂起态（PAUSED/SHELVED）时记下"挂起前的状态"，
 *       离开挂起态时只允许回到这个状态，并随即清空 —— 这就是裁决 C-01
 *       「不允许跨级回退，仅回到上一正向状态」的落地机制。</li>
 * </ol>
 *
 * <p><b>规则全部来自数据库</b>：正向边看 {@code FORWARD} 行，挂起态集合 = 所有
 * {@code REVERSE} 行的 {@code from_status}，回退边用哨兵 {@code to_status='PREV'} 表示。
 * 因此「改规则」＝改表（{@code sql/r4_03_transition_narrow.sql}），不需要改代码。</p>
 *
 * <p><b>不校验的三种情况</b>（避免把既有业务锁死）：</p>
 * <ul>
 *   <li>未提交状态（{@code toStatus} 为空）或状态未变 —— 只改其他字段，与流转无关；</li>
 *   <li>新增（{@code fromStatus} 为空）—— 初始状态不构成"流转"；</li>
 *   <li>该业务类型在表里<b>一条规则都没有</b> —— 视为未配置，放行并记 warn，
 *       免得配置缺失导致整块业务无法编辑。</li>
 * </ul>
 *
 * @author CITMS
 */
@Component
public class StatusTransitionGuard
{
    private static final Logger log = LoggerFactory.getLogger(StatusTransitionGuard.class);

    /** 逆向规则中「回到挂起前的状态」的哨兵目标值 */
    public static final String TARGET_PREV = "PREV";

    private final StatusTransitionMapper statusTransitionMapper;

    @Autowired
    public StatusTransitionGuard(StatusTransitionMapper statusTransitionMapper)
    {
        this.statusTransitionMapper = statusTransitionMapper;
    }

    /**
     * 校验状态流转，并返回<b>应写入的 {@code prev_status}</b>。
     *
     * @param businessType 业务类型 INVESTMENT / CONSTRUCTION / LAND
     * @param businessName 业务中文名（用于报错文案，如「招商项目」）
     * @param fromStatus   库内当前状态
     * @param toStatus     本次提交的状态（为空表示未提交状态）
     * @param prevStatus   库内当前 prev_status（可空）
     * @return 新的 prev_status：进入挂起态→返回 fromStatus；离开挂起态→返回 null（清空）；
     *         其余情况→原样返回
     * @throws ServiceException 流转不被允许
     */
    public String check(String businessType, String businessName,
                        String fromStatus, String toStatus, String prevStatus)
    {
        if (StringUtils.isEmpty(fromStatus) || StringUtils.isEmpty(toStatus)
                || fromStatus.equals(toStatus))
        {
            return prevStatus;
        }
        List<StatusTransition> rules = statusTransitionMapper.selectByBusinessType(businessType);
        if (rules == null || rules.isEmpty())
        {
            log.warn("[状态流转] 业务类型 {} 在 citms_status_transition 中无任何规则，已放行 {} -> {}（请核对配置）",
                    businessType, fromStatus, toStatus);
            return prevStatus;
        }
        return evaluate(rules, businessName, fromStatus, toStatus, prevStatus);
    }

    /**
     * 纯逻辑判定（不依赖 Spring/DB，便于单测）。
     *
     * @return 应写入的 prev_status
     * @throws ServiceException 流转不被允许
     */
    static String evaluate(List<StatusTransition> rules, String businessName,
                           String fromStatus, String toStatus, String prevStatus)
    {
        Set<String> holds = holdStatuses(rules);
        String name = StringUtils.isEmpty(businessName) ? "该记录" : businessName;

        if (holds.contains(toStatus))
        {
            // ① 进入挂起态：必须是配置中允许的正向边，并记下"挂起前的状态"
            requireForward(rules, name, fromStatus, toStatus);
            return fromStatus;
        }
        if (holds.contains(fromStatus))
        {
            // ② 离开挂起态：只允许回到挂起前的那个状态（C-01）
            requireReversePrev(rules, name, fromStatus);
            if (StringUtils.isEmpty(prevStatus))
            {
                throw new ServiceException(String.format(
                        "%s处于%s，但未记录挂起前的状态，无法回退；请按正向链路继续推进，或联系管理员补录 prev_status",
                        name, label(fromStatus)));
            }
            if (!toStatus.equals(prevStatus))
            {
                throw new ServiceException(String.format(
                        "不允许跨级回退：%s%s → %s；%s只能回到挂起前的状态 %s",
                        name, label(fromStatus), label(toStatus), label(fromStatus), label(prevStatus)));
            }
            // 回到挂起前状态后，prev_status 使命结束，清空
            return null;
        }
        // ③ 普通正向推进：走配置里的 FORWARD 边，prev_status 不变
        requireForward(rules, name, fromStatus, toStatus);
        return prevStatus;
    }

    /** 挂起态集合 = 所有 REVERSE 行的 from_status */
    static Set<String> holdStatuses(List<StatusTransition> rules)
    {
        Set<String> holds = new LinkedHashSet<String>();
        for (StatusTransition r : rules)
        {
            if (r.reverse() && r.allowed() && StringUtils.isNotEmpty(r.getFromStatus()))
            {
                holds.add(r.getFromStatus());
            }
        }
        return holds;
    }

    /** 校验存在允许的正向边 from -> to */
    private static void requireForward(List<StatusTransition> rules, String name,
                                       String fromStatus, String toStatus)
    {
        for (StatusTransition r : rules)
        {
            if (r.forward() && r.allowed()
                    && fromStatus.equals(r.getFromStatus()) && toStatus.equals(r.getToStatus()))
            {
                return;
            }
        }
        List<String> allowed = new ArrayList<String>();
        for (StatusTransition r : rules)
        {
            if (r.forward() && r.allowed() && fromStatus.equals(r.getFromStatus()))
            {
                allowed.add(label(r.getToStatus()));
            }
        }
        throw new ServiceException(String.format(
                "不允许的状态流转：%s%s → %s；当前状态只允许流转到：%s",
                name, label(fromStatus), label(toStatus),
                allowed.isEmpty() ? "无（配置中该状态没有可用流转）" : String.join("、", allowed)));
    }

    /** 校验挂起态存在「回到上一正向状态」的逆向规则 */
    private static void requireReversePrev(List<StatusTransition> rules, String name, String fromStatus)
    {
        for (StatusTransition r : rules)
        {
            if (r.reverse() && r.allowed()
                    && fromStatus.equals(r.getFromStatus()) && TARGET_PREV.equals(r.getToStatus()))
            {
                return;
            }
        }
        throw new ServiceException(String.format(
                "%s%s 未配置回退规则，无法离开该状态；请联系管理员核对 citms_status_transition",
                name, label(fromStatus)));
    }

    /** 状态/方向编码转中文（文案用；未知编码原样返回） */
    static String label(String code)
    {
        if (code == null)
        {
            return "";
        }
        switch (code)
        {
            case "IN_TALK":     return "在谈(IN_TALK)";
            case "SIGNED":      return "签约(SIGNED)";
            case "STARTED":     return "开工(STARTED)";
            case "PRODUCING":   return "投产(PRODUCING)";
            case "COMPLETED":   return "完结(COMPLETED)";
            case "SHELVED":     return "搁置(SHELVED)";
            case "PAUSED":      return "暂停(PAUSED)";
            case "IN_PROGRESS": return "建设中(IN_PROGRESS)";
            case "LISTING":     return "挂牌(LISTING)";
            case "DEAL":        return "成交(DEAL)";
            case "PAYMENT":     return "付款(PAYMENT)";
            case "FAILED":      return "流拍(FAILED)";
            case TARGET_PREV:   return "挂起前状态(PREV)";
            default:            return code;
        }
    }
}
