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
import com.ruoyi.citms.domain.AuditCallbackRetry;
import com.ruoyi.citms.mapper.AuditCallbackRetryMapper;
import com.ruoyi.citms.mapper.AuditChangeDetailMapper;
import com.ruoyi.citms.mapper.AuditMapper;
import com.ruoyi.citms.service.IAuditService;
import com.ruoyi.citms.util.ExportLimits;
import com.github.pagehelper.PageHelper;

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

    /**
     * P11-1b：当前唯一支持的申请类型。ADD（新增）类落表能力未实现，
     * 入口与通过环节一律拒绝，决策与口径见 docs/P11-1b_ADD入口处置_DECISION.md。
     */
    private static final String APPLY_TYPE_UPDATE = "UPDATE";

    @Autowired
    private AuditMapper auditMapper;

    @Autowired
    private AuditChangeDetailMapper auditChangeDetailMapper;

    @Autowired
    private AuditFieldRegistry auditFieldRegistry;

    // P5 T4: 审核状态回流——回流逻辑已抽到 AuditCallbackService（P11-1，供定时补偿任务复用）
    @Autowired
    private AuditCallbackService auditCallbackService;

    // P11-1: 回流失败补偿表
    @Autowired
    private AuditCallbackRetryMapper auditCallbackRetryMapper;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<AuditRecord> selectAuditList(AuditRecord auditRecord)
    {
        List<AuditRecord> list = auditMapper.selectAuditList(auditRecord);
        fillApplicantName(list);
        return list;
    }

    /**
     * R2 P2-3（3-C）：申请人姓名回落。
     *
     * <p>Mapper 已 LEFT JOIN sys_user 取 user_name；当用户被注销/删除（del_flag≠0）或
     * 外键指向不存在的用户时，姓名为空 —— 此处统一回落为「已注销用户(原ID:xxx)」，
     * 既满足 PRD 2.2.8「申请人（姓名）」的展示要求，又保留可追溯的原始 ID。</p>
     */
    private void fillApplicantName(List<AuditRecord> list)
    {
        if (list == null)
        {
            return;
        }
        for (AuditRecord record : list)
        {
            if (record == null)
            {
                continue;
            }
            if (StringUtils.isEmpty(record.getApplicantName()))
            {
                record.setApplicantName("已注销用户(原ID:" + record.getApplicantId() + ")");
            }
        }
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     * count=false 免去 count(*) 全表扫；clearPage() 放 finally 防止 ThreadLocal 分页参数污染后续查询。
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<AuditRecord> selectAuditListForExport(AuditRecord auditRecord)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            List<AuditRecord> list = auditMapper.selectAuditList(auditRecord);
            fillApplicantName(list);
            return list;
        }
        finally
        {
            PageHelper.clearPage();
        }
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
        fillApplicantName(java.util.Collections.singletonList(record));
        return record;
    }

    @Override
    public int insertAudit(AuditRecord auditRecord)
    {
        // P11-1b：新增入口只接受 UPDATE 类申请（拦截放在 Service，前端隐藏挡不住直接调接口）
        checkApplyTypeOpen(auditRecord.getApplyType());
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
            // P11-1b：编辑也不允许把单据改成 UPDATE 之外的类型（否则可绕过新增拦截制造 ADD 单）
            checkApplyTypeOpen(auditRecord.getApplyType());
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
        checkAuditable(existing);
        // P11-1b：非 UPDATE 类（历史 ADD）通过后不会写回业务主表，故一律不允许通过
        checkApplyTypePassable(existing);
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
        // P11-1：DB 级 CAS——只有把记录从 PENDING 改走的第一个请求能命中 1 行；
        // 并发下的后到者命中 0 行，必须立刻抛异常让整个事务回滚，
        // 绝不能在 rows==0 之后继续写回主表 / 回流状态（否则就是重复写业务表）。
        int rows = auditMapper.updateAuditStatusCas(existing);
        if (rows == 0)
        {
            throw new ServiceException("该记录已被他人审核，请刷新后重试");
        }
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
        checkAuditable(existing);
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
        // P11-1：同 pass()，驳回也必须走 CAS + rows==0 立即回滚
        int rows = auditMapper.updateAuditStatusCas(existing);
        if (rows == 0)
        {
            throw new ServiceException("该记录已被他人审核，请刷新后重试");
        }
        // P5 T4: 审核状态回流——业务表 auditStatus → REJECTED
        callbackAuditStatus(existing.getBusinessType(), existing.getBusinessId(), "REJECTED");
        return rows;
    }

    /**
     * P11-1：审核前置状态校验。
     *
     * <p>这里只是「快速失败 + 友好文案」，真正的并发互斥由 {@code updateAuditStatusCas}
     * 的 WHERE status='PENDING' 在数据库层保证。已出结论（APPROVED/REJECTED）时
     * 统一提示「已被他人审核」，与 CAS 命中 0 行的文案保持一致，前端无需区分两条路径。</p>
     */
    private void checkAuditable(AuditRecord record)
    {
        String status = record.getStatus();
        if ("PENDING".equals(status))
        {
            return;
        }
        if ("APPROVED".equals(status) || "REJECTED".equals(status))
        {
            throw new ServiceException("该记录已被他人审核，请刷新后重试");
        }
        throw new ServiceException("仅 PENDING 状态记录可审核");
    }

    /**
     * P11-1b：新增/编辑申请时的申请类型守卫。
     *
     * <p>当前唯一支持的申请类型是 {@code UPDATE}（变更）。ADD（新增）类在审核通过后
     * 不会写回业务主表 —— 落表能力依赖编号生成规则与必填字段口径，尚未实现，
     * 因此**入口直接拒绝**，避免产生「通过后主表无数据」的空洞单据。</p>
     *
     * <p>空值放行：历史调用方（含部分 e2e）未传 applyType 时保持原行为，
     * 这类记录在通过环节由 {@link #checkApplyTypePassable} 兜住。</p>
     *
     * @see #checkApplyTypePassable(AuditRecord)
     */
    private void checkApplyTypeOpen(String applyType)
    {
        if (StringUtils.isNotEmpty(applyType) && !APPLY_TYPE_UPDATE.equals(applyType))
        {
            throw new ServiceException("当前版本仅支持变更（UPDATE）类审核申请，新增（ADD）类申请暂未开放");
        }
    }

    /**
     * P11-1b：审核通过前的申请类型守卫。
     *
     * <p>与新增拦截的区别：这里**连空值也拦**。因为 {@code writeBackOnPass} 只在
     * applyType=UPDATE 时写回主表，其余情况会静默 return —— 若放行，就会出现
     * 「审核记录 APPROVED、业务主表毫无变化」的静默错乱（历史 ADD 种子数据正是这种形态）。</p>
     *
     * <p>驳回不受此限：拒绝一张无法落表的单据是合法操作。</p>
     */
    private void checkApplyTypePassable(AuditRecord record)
    {
        if (!APPLY_TYPE_UPDATE.equals(record.getApplyType()))
        {
            throw new ServiceException("该申请为新增（ADD）类，审核通过不会写回业务主表，暂不支持通过；如需处理请驳回");
        }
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
        else if (APPLY_TYPE_UPDATE.equals(record.getApplyType()))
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
     * <p>仅处理 UPDATE 类。ADD 类落表需生成业务编号等模块特有逻辑，**P11-1b 已决策暂不实现**
     * （见 docs/P11-1b_ADD入口处置_DECISION.md）：新增入口由 {@code checkApplyTypeOpen} 拒绝，
     * 历史 ADD 单据由 {@code checkApplyTypePassable} 拦住不予通过。
     * 故本方法的 early return 只是**防御性兜底**（原注释「留待 P10」是过期承诺，P10 并未实现）。</p>
     */
    private void writeBackOnPass(AuditRecord record)
    {
        if (!APPLY_TYPE_UPDATE.equals(record.getApplyType()))
        {
            log.warn("[P11-1b] 非 UPDATE 类记录进入写回环节，已跳过: id={}, applyType={}",
                    record.getId(), record.getApplyType());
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
     * pass → APPROVED；reject → REJECTED；submit → PENDING。
     * 仅处理已登记的业务类型，未知类型静默跳过（不阻断审核流程）。
     *
     * <p>P11-1：回流失败不再只写日志。失败时落一行 citms_audit_callback_retry，
     * 由 AuditCallbackRetryTask 每分钟重试，避免业务表 audit_status 永久停在旧值。</p>
     */
    private void callbackAuditStatus(String businessType, Long businessId, String newStatus)
    {
        if (businessId == null || StringUtils.isEmpty(businessType))
        {
            return;
        }
        try
        {
            if (auditCallbackService.callback(businessType, businessId, newStatus))
            {
                return;
            }
            recordCallbackFailure(businessType, businessId, newStatus,
                    "业务行未命中（rows=0），目标状态 " + newStatus + " 未送达");
        }
        catch (Exception e)
        {
            // 回流失败不阻断审核主流程，但必须落补偿表，交给定时任务重试
            log.error("[P11-1] callbackAuditStatus failed: type={}, id={}, status={}, err={}",
                    businessType, businessId, newStatus, e.getMessage(), e);
            recordCallbackFailure(businessType, businessId, newStatus, e.getMessage());
        }
    }

    /**
     * P11-1：把一次回流失败落到补偿表。
     *
     * <p>本方法在 {@code pass/reject/submit} 的事务内调用，因此补偿行与审核结论同事务：
     * 若事务随后回滚（如写回主表失败），补偿行随之消失——这是正确的，因为
     * 「审核没通过」本就不需要回流。落表自身失败只记日志，不影响主流程。</p>
     */
    private void recordCallbackFailure(String businessType, Long businessId, String newStatus, String error)
    {
        try
        {
            Date now = new Date();
            AuditCallbackRetry retry = new AuditCallbackRetry();
            retry.setBusinessType(businessType);
            retry.setBusinessId(businessId);
            retry.setTargetStatus(newStatus);
            retry.setRetryCount(0);
            retry.setStatus(AuditCallbackRetry.STATUS_WAITING);
            retry.setLastError(error == null ? null : (error.length() > 500 ? error.substring(0, 500) : error));
            retry.setCreateTime(now);
            retry.setUpdateTime(now);
            auditCallbackRetryMapper.insertOrResetRetry(retry);
            log.warn("[P11-1] 已登记回流补偿: type={}, id={}, targetStatus={}", businessType, businessId, newStatus);
        }
        catch (Exception ex)
        {
            // 补偿表本身写不进去（如事务已被标记回滚）时只能留日志，不能掩盖原始业务结果
            log.error("[P11-1] 登记回流补偿失败: type={}, id={}, targetStatus={}, err={}",
                    businessType, businessId, newStatus, ex.getMessage(), ex);
        }
    }
}
