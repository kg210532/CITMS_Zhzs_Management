package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.AuditChangeDetail;
import com.ruoyi.citms.domain.AuditFieldMeta;
import com.ruoyi.citms.domain.AuditRecord;
import com.ruoyi.citms.mapper.AuditChangeDetailMapper;
import com.ruoyi.citms.mapper.AuditMapper;
import com.ruoyi.citms.mapper.InvestProjectMapper;
import com.ruoyi.citms.mapper.ConstructionProjectMapper;
import com.ruoyi.citms.mapper.LandTransferMapper;
import com.ruoyi.citms.mapper.TaxDataMapper;
import com.ruoyi.citms.service.IAuditService;

/**
 * 审核记录 业务实现（CITMS）
 *
 * <p>工作流状态机：DRAFT → 提交 → PENDING → 通过(APPROVED) / 驳回(REJECTED)。
 * 职责分离：仅 PENDING 可审核；不能审核本人提交；驳回意见须≥10字。
 * 已审批通过(APPROVED)的记录不可删除（留痕）。</p>
 *
 * @author CITMS
 */
@Service
public class AuditServiceImpl implements IAuditService
{
    private static final Logger log = LoggerFactory.getLogger(AuditServiceImpl.class);

    @Autowired
    private AuditMapper auditMapper;

    @Autowired
    private AuditChangeDetailMapper auditChangeDetailMapper;

    @Autowired
    private AuditFieldRegistry auditFieldRegistry;

    // P5 T4: 审核状态回流——各业务模块 Mapper
    @Autowired
    private InvestProjectMapper investProjectMapper;

    @Autowired
    private ConstructionProjectMapper constructionProjectMapper;

    @Autowired
    private LandTransferMapper landTransferMapper;

    @Autowired
    private TaxDataMapper taxDataMapper;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<AuditRecord> selectAuditList(AuditRecord auditRecord)
    {
        return auditMapper.selectAuditList(auditRecord);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public AuditRecord selectAuditById(AuditRecord auditRecord)
    {
        AuditRecord record = auditMapper.selectAuditByIdAuth(auditRecord);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertAudit(AuditRecord auditRecord)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        auditRecord.setCreateBy(loginName);
        auditRecord.setCreateTime(now);
        auditRecord.setUpdateBy(loginName);
        auditRecord.setUpdateTime(now);
        auditRecord.setIsDeleted(0);
        if (StringUtils.isEmpty(auditRecord.getAuditId()))
        {
            auditRecord.setAuditId("AUD" + UUID.randomUUID().toString().replace("-", "").substring(0, 14));
        }
        if (StringUtils.isEmpty(auditRecord.getStatus()))
        {
            auditRecord.setStatus("DRAFT");
        }
        // 归属：当前登录人作为申请人，部门/用户列供数据权限过滤
        Long userId = ShiroUtils.getUserId();
        auditRecord.setApplicantId(userId);
        com.ruoyi.common.core.domain.entity.SysUser user = ShiroUtils.getSysUser();
        auditRecord.setDeptId(user != null ? user.getDeptId() : null);
        auditRecord.setUserId(userId);
        return auditMapper.insertAudit(auditRecord);
    }

    /**
     * R-08/R-09: 原子化 add+submit。
     * 单事务内：insert DRAFT → submit DRAFT→PENDING → computeAndStoreDiff → callbackAuditStatus。
     * 任一步失败则整体回滚，不留 DRAFT 残留。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addAndSubmit(AuditRecord auditRecord)
    {
        // Step 1: insert (sets auditRecord.id via useGeneratedKeys)
        int rows = insertAudit(auditRecord);
        if (rows <= 0 || auditRecord.getId() == null)
        {
            throw new ServiceException("创建审核记录失败");
        }
        // Step 2: submit (DRAFT → PENDING + diff + callback)
        int submitRows = submit(auditRecord.getId());
        if (submitRows <= 0)
        {
            throw new ServiceException("提交审核记录失败");
        }
        return auditRecord.getId();
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateAudit(AuditRecord auditRecord)
    {
        // 越权守卫：仅可编辑本部门（数据权限范围内）的记录，否则抛异常拦截
        AuditRecord existing = auditMapper.selectAuditByIdAuth(auditRecord);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        if (auditRecord.getBusinessId() != null)
        {
            existing.setBusinessId(auditRecord.getBusinessId());
        }
        if (StringUtils.isNotEmpty(auditRecord.getBusinessType()))
        {
            existing.setBusinessType(auditRecord.getBusinessType());
        }
        if (StringUtils.isNotEmpty(auditRecord.getApplyReason()))
        {
            existing.setApplyReason(auditRecord.getApplyReason());
        }
        if (auditRecord.getChangeDetail() != null)
        {
            existing.setChangeDetail(auditRecord.getChangeDetail());
        }
        if (auditRecord.getProposedData() != null)
        {
            existing.setProposedData(auditRecord.getProposedData());
        }
        if (StringUtils.isNotEmpty(auditRecord.getApplyType()))
        {
            existing.setApplyType(auditRecord.getApplyType());
        }
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        return auditMapper.updateAudit(existing);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int deleteAuditByIds(AuditRecord auditRecord)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) auditRecord.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            auditRecord.setId(Long.valueOf(idStr));
            if (auditMapper.selectAuditByIdAuth(auditRecord) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        // 仅逻辑删除未审批通过的记录（APPROVED 在 SQL 层被排除）
        return auditMapper.deleteAuditByIds(Convert.toLongArray(ids));
    }

    /**
     * 提交（P4）：DRAFT -> PENDING，并冻结逐字段前后值。
     * 加事务：状态变更与变更明细落库必须原子，避免「已提交但无对比数据」。
     * R-04: 提交后业务表 auditStatus 置 PENDING；同一 businessId 仅允许一条 PENDING 记录。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submit(Long id)
    {
        AuditRecord existing = auditMapper.selectAuditById(id);
        if (existing == null)
        {
            return 0;
        }
        if (!"DRAFT".equals(existing.getStatus()))
        {
            throw new ServiceException("仅 DRAFT 状态记录可提交");
        }
        // R-04: 防止同一 businessId 同时存在多条 PENDING 记录
        if (existing.getBusinessId() != null && StringUtils.isNotEmpty(existing.getBusinessType()))
        {
            AuditRecord query = new AuditRecord();
            query.setBusinessType(existing.getBusinessType());
            query.setBusinessId(existing.getBusinessId());
            query.setStatus("PENDING");
            List<AuditRecord> pendingList = auditMapper.selectAuditList(query);
            if (pendingList != null && !pendingList.isEmpty())
            {
                throw new ServiceException("该业务数据已有待审核记录，请等待审核完成后再提交");
            }
        }
        existing.setStatus("PENDING");
        existing.setApplyTime(new Date());
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        int rows = auditMapper.updateAudit(existing);
        // P4 审核引擎：提交瞬间冻结「旧值(业务表当前值) + 新值(proposed_data)」，
        // 逐字段写入 citms_audit_change_detail（is_effective=0），供审核页前后对比。
        computeAndStoreDiff(existing);
        // R-04: 业务表 auditStatus 置 PENDING
        callbackAuditStatus(existing.getBusinessType(), existing.getBusinessId(), "PENDING");
        return rows;
    }

    /**
     * 审核通过（P4 核心）：PENDING -> APPROVED，并把新值写回业务主表。
     * 加事务：状态变更与主表写回必须原子——否则会出现「审核已通过但主表未变」，
     * 直接违背 P4 验收标准（通过前不变、通过后才变）。写回失败时整体回滚。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int pass(Long id)
    {
        AuditRecord existing = auditMapper.selectAuditById(id);
        if (existing == null)
        {
            return 0;
        }
        if (!"PENDING".equals(existing.getStatus()))
        {
            throw new ServiceException("仅 PENDING 状态记录可审核");
        }
        Long current = ShiroUtils.getUserId();
        if (current.equals(existing.getApplicantId()))
        {
            throw new ServiceException("不能审核本人提交的申请");
        }
        existing.setStatus("APPROVED");
        existing.setAuditResult("PASS");
        existing.setAuditorId(current);
        existing.setAuditTime(new Date());
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        int rows = auditMapper.updateAudit(existing);
        // P4 核心：审核通过「之后」才把新值写回业务主表；在此之前主表始终保持不变。
        writeBackOnPass(existing);
        // P5 T4: 审核状态回流——业务表 auditStatus → APPROVED
        callbackAuditStatus(existing.getBusinessType(), existing.getBusinessId(), "APPROVED");
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int reject(Long id, String opinion)
    {
        if (opinion == null || opinion.trim().length() < 10)
        {
            throw new ServiceException("驳回意见不得少于10个字");
        }
        AuditRecord existing = auditMapper.selectAuditById(id);
        if (existing == null)
        {
            return 0;
        }
        if (!"PENDING".equals(existing.getStatus()))
        {
            throw new ServiceException("仅 PENDING 状态记录可审核");
        }
        Long current = ShiroUtils.getUserId();
        if (current.equals(existing.getApplicantId()))
        {
            throw new ServiceException("不能审核本人提交的申请");
        }
        existing.setStatus("REJECTED");
        existing.setAuditResult("REJECT");
        existing.setAuditorId(current);
        existing.setAuditTime(new Date());
        existing.setAuditOpinion(opinion.trim());
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        int rows = auditMapper.updateAudit(existing);
        // P5 T4: 审核状态回流——业务表 auditStatus → REJECTED
        callbackAuditStatus(existing.getBusinessType(), existing.getBusinessId(), "REJECTED");
        return rows;
    }

    @Override
    public List<AuditFieldMeta> getAuditFields(String businessType)
    {
        return auditFieldRegistry.getFields(businessType);
    }

    @Override
    public List<AuditChangeDetail> getChangeDetails(String auditId)
    {
        return auditChangeDetailMapper.selectByAuditId(auditId);
    }

    /**
     * 提交时冻结并存储逐字段前后值（diff 引擎）。
     *
     * <p>旧值取业务主表当前值（ADD 类业务行尚不存在，旧值记空）；
     * 新值取申请人提交的 proposed_data。仅记录发生变化的字段。</p>
     */
    private void computeAndStoreDiff(AuditRecord record)
    {
        Map<String, String> newValues = parseProposedData(record.getProposedData());
        if (newValues.isEmpty())
        {
            return;
        }
        List<AuditFieldMeta> fields = auditFieldRegistry.getFields(record.getBusinessType());
        if (fields.isEmpty())
        {
            return;
        }
        // R-03: 优先使用前端传入的 originalData 作为 diff 基线（解决 P5 "先改后审" 语义冲突）
        // 若 originalData 为空则回退到从主表读取当前值（兼容 P4 原有流程）
        Map<String, String> oldValues;
        if (StringUtils.isNotEmpty(record.getOriginalData()))
        {
            oldValues = parseProposedData(record.getOriginalData());
        }
        else if ("UPDATE".equals(record.getApplyType()))
        {
            oldValues = auditFieldRegistry.currentValues(record.getBusinessType(), record.getBusinessId());
        }
        else
        {
            oldValues = new HashMap<String, String>();
        }
        Date now = new Date();
        for (AuditFieldMeta meta : fields)
        {
            // 只处理申请人明确提交的字段：未提交的字段视为「不变更」，
            // 绝不能默认成空串——否则会被误判为「把该字段清空」写入变更明细（P4 实测修复）。
            if (!newValues.containsKey(meta.getName()))
            {
                continue;
            }
            String oldVal = oldValues.containsKey(meta.getName()) ? oldValues.get(meta.getName()) : "";
            String newVal = newValues.get(meta.getName());
            if (oldVal == null)
            {
                oldVal = "";
            }
            if (newVal == null)
            {
                newVal = "";
            }
            if (oldVal.trim().equals(newVal.trim()))
            {
                continue;
            }
            AuditChangeDetail detail = new AuditChangeDetail();
            detail.setAuditId(record.getAuditId());
            detail.setFieldName(meta.getName());
            detail.setFieldLabel(meta.getLabel());
            detail.setOldValue(oldVal);
            detail.setNewValue(newVal);
            // 展示值先与原始值一致；字典字段由前端按 field meta 的 dictType 用 dict-tag 翻译
            detail.setOldDisplay(oldVal);
            detail.setNewDisplay(newVal);
            detail.setIsEffective(0);
            detail.setCreateTime(now);
            auditChangeDetailMapper.insertAuditChangeDetail(detail);
        }
    }

    /**
     * 审核通过后的主表写回（P4 验收要点：通过前主表不变、通过后才变）。
     *
     * <p>仅处理 UPDATE 类：ADD 类业务主表行尚不存在，自动建行需生成业务编号等
     * 模块特有逻辑，超出 P4 最小闭环，留待 P10；ADD 的变更明细仍会记录（旧值为空）。</p>
     */
    private void writeBackOnPass(AuditRecord record)
    {
        if (!"UPDATE".equals(record.getApplyType()))
        {
            return;
        }
        if (record.getBusinessId() == null || StringUtils.isEmpty(record.getBusinessType()))
        {
            return;
        }
        Map<String, String> newValues = parseProposedData(record.getProposedData());
        if (newValues.isEmpty())
        {
            return;
        }
        if (auditFieldRegistry.getFields(record.getBusinessType()).isEmpty())
        {
            throw new ServiceException("该业务类型未登记可审核字段，无法写回：" + record.getBusinessType());
        }
        auditFieldRegistry.applyChanges(record.getBusinessType(), record.getBusinessId(), newValues, ShiroUtils.getLoginName());
        // 主表已写回，变更明细置为已生效
        auditChangeDetailMapper.updateEffectiveByAuditId(record.getAuditId());
    }

    /** 解析申请人提交的 proposed_data（JSON: {字段名: 新值}）为字符串 Map */
    private Map<String, String> parseProposedData(String proposedData)
    {
        Map<String, String> map = new HashMap<String, String>();
        if (StringUtils.isEmpty(proposedData))
        {
            return map;
        }
        try
        {
            JSONObject json = JSON.parseObject(proposedData);
            if (json != null)
            {
                for (Map.Entry<String, Object> entry : json.entrySet())
                {
                    map.put(entry.getKey(), entry.getValue() == null ? "" : String.valueOf(entry.getValue()));
                }
            }
        }
        catch (Exception e)
        {
            // proposed_data 非法 JSON 时不阻断审核流程，仅缺失逐字段明细
        }
        return map;
    }

    /**
     * P5 T4: 审核状态回流——按 businessType 联动更新业务表 auditStatus。
     * pass → APPROVED；reject → REJECTED。
     * 仅处理已登记的业务类型，未知类型静默跳过（不阻断审核流程）。
     */
    private void callbackAuditStatus(String businessType, Long businessId, String newStatus)
    {
        if (businessId == null || StringUtils.isEmpty(businessType))
        {
            return;
        }
        Map<String, Object> params = new HashMap<String, Object>();
        params.put("id", businessId);
        params.put("auditStatus", newStatus);
        try
        {
            switch (businessType)
            {
                case "INVESTMENT":
                    investProjectMapper.updateAuditStatusById(params);
                    break;
                case "CONSTRUCTION":
                    constructionProjectMapper.updateAuditStatusById(params);
                    break;
                case "LAND":
                    landTransferMapper.updateAuditStatusById(params);
                    break;
                case "TAX":
                    taxDataMapper.updateAuditStatusById(params);
                    break;
                default:
                    // 未登记的业务类型（如 NOTICE）无 audit_status 列，静默跳过
                    break;
            }
        }
        catch (Exception e)
        {
            // 状态回流失败不阻断审核主流程，仅记录日志
            log.error("[P5-T4] callbackAuditStatus failed: type={}, id={}, status={}, err={}",
                    businessType, businessId, newStatus, e.getMessage(), e);
        }
    }
}
