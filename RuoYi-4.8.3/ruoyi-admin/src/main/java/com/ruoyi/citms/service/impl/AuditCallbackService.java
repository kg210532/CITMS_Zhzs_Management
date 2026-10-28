package com.ruoyi.citms.service.impl;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.citms.mapper.ConstructionProjectMapper;
import com.ruoyi.citms.mapper.InvestProjectMapper;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.mapper.TaxDataMapper;

/**
 * 审核状态回流执行器（CITMS，P11-1 从 AuditServiceImpl 抽出）
 *
 * <p>把 citms_audit_record 的审核结果回写到业务主表的 audit_status。
 * 抽成独立组件的目的：{@code AuditServiceImpl} 与 {@code AuditCallbackRetryTask}
 * 共用同一份回流逻辑，避免定时补偿任务复制一遍 switch。</p>
 *
 * <p><b>与旧实现的差别</b>：本类<b>不吞异常</b>——回流失败原样抛出 / 返回 false，
 * 由调用方决定是落补偿表（在线审核路径）还是累加重试次数（定时任务路径）。</p>
 *
 * @author CITMS
 */
@Service
public class AuditCallbackService
{
    private static final Logger log = LoggerFactory.getLogger(AuditCallbackService.class);

    @Autowired
    private InvestProjectMapper investProjectMapper;

    @Autowired
    private ConstructionProjectMapper constructionProjectMapper;

    @Autowired
    private LandTransferMapper landTransferMapper;

    @Autowired
    private TaxDataMapper taxDataMapper;

    /**
     * 把审核状态回流到业务主表。
     *
     * @param businessType 业务类型（INVESTMENT/CONSTRUCTION/LAND/TAX）
     * @param businessId   业务主表主键
     * @param newStatus    目标审核状态（PENDING/APPROVED/REJECTED）
     * @return true=已送达或无需送达（未登记类型静默跳过）；false=SQL 未命中任何业务行
     * @throws RuntimeException 底层 SQL 执行异常原样抛出，交由调用方记录与补偿
     */
    public boolean callback(String businessType, Long businessId, String newStatus)
    {
        if (businessId == null || businessType == null || businessType.isEmpty())
        {
            return true;
        }
        Map<String, Object> params = new HashMap<String, Object>();
        params.put("id", businessId);
        params.put("auditStatus", newStatus);
        int rows;
        switch (businessType)
        {
            case "INVESTMENT":
                rows = investProjectMapper.updateAuditStatusById(params);
                break;
            case "CONSTRUCTION":
                rows = constructionProjectMapper.updateAuditStatusById(params);
                break;
            case "LAND":
                rows = landTransferMapper.updateAuditStatusById(params);
                break;
            case "TAX":
                rows = taxDataMapper.updateAuditStatusById(params);
                break;
            default:
                // 未登记的业务类型（如 NOTICE）无 audit_status 列，静默跳过
                return true;
        }
        if (rows <= 0)
        {
            // 未命中业务行（行被删除或 business_id 失效）＝状态未送达，必须交给补偿链路暴露
            log.warn("[P11-1] callbackAuditStatus 未命中业务行: type={}, id={}, status={}",
                    businessType, businessId, newStatus);
            return false;
        }
        return true;
    }
}
