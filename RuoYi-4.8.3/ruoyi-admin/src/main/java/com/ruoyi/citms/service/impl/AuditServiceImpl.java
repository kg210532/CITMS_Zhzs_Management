package com.ruoyi.citms.service.impl;

import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.citms.domain.AuditRecord;
import com.ruoyi.citms.mapper.AuditMapper;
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
    @Autowired
    private AuditMapper auditMapper;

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

    @Override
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
        existing.setStatus("PENDING");
        existing.setApplyTime(new Date());
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        return auditMapper.updateAudit(existing);
    }

    @Override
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
        return auditMapper.updateAudit(existing);
    }

    @Override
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
        return auditMapper.updateAudit(existing);
    }
}
