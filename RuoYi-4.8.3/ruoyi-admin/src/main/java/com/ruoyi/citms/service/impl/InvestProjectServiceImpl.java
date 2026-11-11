package com.ruoyi.citms.service.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import java.beans.PropertyDescriptor;
import java.util.HashSet;
import java.util.Set;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ruoyi.common.annotation.DataScope;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.alibaba.fastjson.JSON;
import com.github.pagehelper.PageHelper;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.mapper.InvestProjectMapper;
import com.ruoyi.citms.service.IAttachmentService;
import com.ruoyi.citms.service.IInvestProjectService;
import com.ruoyi.citms.service.IRecycleService;
import com.ruoyi.citms.util.AuditStatusGuard;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.util.StatusTransitionGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.citms.util.ImportErrorFormatter;

/**
 * 招商引资项目 业务实现
 *
 * @author CITMS
 */
@Service
public class InvestProjectServiceImpl implements IInvestProjectService
{
    private static final Logger log = LoggerFactory.getLogger(InvestProjectServiceImpl.class);

    @Autowired
    private InvestProjectMapper investProjectMapper;

    // P5 T2: 业务记录删除时级联清理附件
    @Autowired
    private IAttachmentService attachmentService;

    // P9-4: 回收站快照
    @Autowired
    private IRecycleService recycleService;

    // R2 P1-9（4-E）：状态流转守卫 —— 规则来自 citms_status_transition，禁止跨级回退
    @Autowired
    private StatusTransitionGuard statusTransitionGuard;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<InvestProject> selectInvestmentProjectList(InvestProject investProject)
    {
        return investProjectMapper.selectInvestmentProjectList(investProject);
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     *
     * <p>{@code count=false} 避免为导出多付一次 count(*) 全表扫（导出不需要总数）；
     * {@code clearPage()} 必须放在 finally，否则 PageHelper 的 ThreadLocal 分页参数
     * 会污染同线程后续查询。</p>
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<InvestProject> selectInvestmentProjectListForExport(InvestProject investProject)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return investProjectMapper.selectInvestmentProjectList(investProject);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public InvestProject selectInvestmentProjectById(InvestProject investProject)
    {
        InvestProject record = investProjectMapper.selectInvestmentProjectByIdAuth(investProject);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertInvestmentProject(InvestProject investProject)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        investProject.setCreateBy(loginName);
        investProject.setCreateTime(now);
        investProject.setUpdateBy(loginName);
        investProject.setUpdateTime(now);
        investProject.setIsDeleted(0);
        if (investProject.getIsArchived() == null)
        {
            investProject.setIsArchived(0);
        }
        // 归属信息：以当前登录人为上报人（数据权限过滤专用列）
        Long userId = ShiroUtils.getUserId();
        investProject.setReporterId(userId);
        SysUser user = ShiroUtils.getSysUser();
        investProject.setDeptId(user != null ? user.getDeptId() : null);
        investProject.setUserId(userId);
        investProject.setReportTime(now);
        if (StringUtils.isEmpty(investProject.getProjectId()))
        {
            investProject.setProjectId(UUID.randomUUID().toString().replace("-", ""));
        }
        if (StringUtils.isEmpty(investProject.getProjectCode()))
        {
            investProject.setProjectCode(genProjectCode());
        }
        if (StringUtils.isEmpty(investProject.getProjectStatus()))
        {
            investProject.setProjectStatus("IN_TALK");
        }
        // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
        // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
        investProject.setAuditStatus(AuditStatusGuard.applyOnInsert(investProject.getAuditStatus()));
        if (investProject.getIsCompleted() == null)
        {
            investProject.setIsCompleted(0);
        }
        if (investProject.getIsIntendedContract() == null)
        {
            investProject.setIsIntendedContract(0);
        }
        return investProjectMapper.insertInvestmentProject(investProject);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateInvestmentProject(InvestProject investProject)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        InvestProject existing = investProjectMapper.selectInvestmentProjectByIdAuth(investProject);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        // R2 P1-9（4-E）：先取库内状态，作为流转校验的起点（copyProperties 之后就被覆盖了）
        String oldStatus = existing.getProjectStatus();
        // 仅用入参中的非空字段覆盖，避免部分更新把其他列置空
        BeanUtils.copyProperties(investProject, existing, getNullPropertyNames(investProject));
        // R2 P1-9（4-E）：状态流转校验 + prev_status 维护
        // 非法流转（如 在谈→投产 跨级、暂停→投产 跨级回退）直接抛异常，不落库
        existing.setPrevStatus(statusTransitionGuard.check("INVESTMENT", "招商项目", oldStatus,
                investProject.getProjectStatus() != null ? investProject.getProjectStatus() : oldStatus,
                existing.getPrevStatus()));
        // R2 P0-2：审核态是流程态，业务表单不得写入 ——
        // 允许回写 DRAFT/REJECTED；传 APPROVED 则回退为库内真值（并记 warn 留痕）
        existing.setAuditStatus(AuditStatusGuard.applyOnEdit(
                investProject.getAuditStatus(), existing.getAuditStatus()));
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        // 上报人/部门/编号/创建信息为系统归属字段，编辑时保持不变
        int rows = investProjectMapper.updateInvestmentProject(existing);
        // P5-修复② 乐观锁：version 不匹配说明并发修改，抛异常回滚
        if (rows == 0 && existing.getVersion() != null)
        {
            throw new ServiceException("数据已被其他用户修改，请刷新后重试");
        }
        return rows;
    }

    /** 收集源对象中为 null 的属性名，供 BeanUtils 复制时忽略（保留目标已有值） */
    private static String[] getNullPropertyNames(Object source)
    {
        final BeanWrapper src = new BeanWrapperImpl(source);
        PropertyDescriptor[] pds = src.getPropertyDescriptors();
        Set<String> empty = new HashSet<String>();
        for (PropertyDescriptor pd : pds)
        {
            Object value = src.getPropertyValue(pd.getName());
            if (value == null)
            {
                empty.add(pd.getName());
            }
        }
        return empty.toArray(new String[0]);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int deleteInvestmentProjectByIds(InvestProject investProject)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) investProject.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            investProject.setId(Long.valueOf(idStr));
            if (investProjectMapper.selectInvestmentProjectByIdAuth(investProject) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        // P9-4: 删除前写入回收站快照
        for (String idStr : idArray)
        {
            InvestProject entity = investProjectMapper.selectInvestmentProjectById(Long.valueOf(idStr));
            if (entity != null)
            {
                recycleService.snapshotAndDelete("INVESTMENT", Long.valueOf(idStr), JSON.toJSONString(entity));
            }
        }
        int rows = investProjectMapper.deleteInvestmentProjectByIds(Convert.toStrArray(ids));
        // P5 T2: 级联逻辑删除被删项目的附件（businessType=INVESTMENT）
        for (String idStr : idArray)
        {
            attachmentService.deleteByBusiness("INVESTMENT", Long.valueOf(idStr));
        }
        return rows;
    }

    @Override
    public String importInvestmentProject(List<InvestProject> investProjectList, boolean updateSupport, String operName)
    {
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();

        for (InvestProject p : investProjectList)
        {
            try
            {
                // 导入数据归属当前操作人
                Long userId = ShiroUtils.getUserId();
                p.setReporterId(userId);
                SysUser user = ShiroUtils.getSysUser();
                p.setDeptId(user != null ? user.getDeptId() : null);
                p.setUserId(userId);
                p.setCreateBy(operName);
                p.setUpdateBy(operName);
                p.setReportTime(new Date());
                if (StringUtils.isEmpty(p.getProjectId()))
                {
                    p.setProjectId(UUID.randomUUID().toString().replace("-", ""));
                }
                if (p.getIsDeleted() == null)
                {
                    p.setIsDeleted(0);
                }
                if (p.getIsCompleted() == null)
                {
                    p.setIsCompleted(0);
                }
                if (p.getIsIntendedContract() == null)
                {
                    p.setIsIntendedContract(0);
                }
                if (p.getIsArchived() == null)
                {
                    p.setIsArchived(0);
                }
                if (StringUtils.isEmpty(p.getProjectStatus()))
                {
                    p.setProjectStatus("IN_TALK");
                }
                // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
                // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
                p.setAuditStatus(AuditStatusGuard.applyOnInsert(p.getAuditStatus()));

                InvestProject exist = investProjectMapper.selectInvestmentProjectByCode(p.getProjectCode());
                if (exist == null)
                {
                    if (StringUtils.isEmpty(p.getProjectCode()))
                    {
                        p.setProjectCode(genProjectCode());
                    }
                    investProjectMapper.insertInvestmentProject(p);
                    successNum++;
                }
                else if (updateSupport)
                {
                    p.setId(exist.getId());
                    investProjectMapper.updateInvestmentProject(p);
                    successNum++;
                }
                else
                {
                    failureNum++;
                    failureMsg.append("<br/>").append(failureNum).append("、项目编号 ").append(p.getProjectCode()).append(" 已存在");
                }
            }
            catch (Exception e)
            {
                failureNum++;
                // P11-3/P2-8：异常原文只进日志，前端只见受控文案 + 错误码
                String traceCode = ImportErrorFormatter.newTraceCode();
                log.error("[导入] 招商 项目编号={} 错误码={}", p.getProjectCode(), traceCode, e);
                failureMsg.append("<br/>").append(failureNum).append("、项目编号 ").append(p.getProjectCode())
                        .append(" 导入异常：").append(ImportErrorFormatter.describe(e, traceCode));
            }
        }

        if (failureNum > 0)
        {
            failureMsg.insert(0, "很抱歉，导入失败！共 " + failureNum + " 条数据格式错误或已存在：");
            return failureMsg.toString();
        }
        else
        {
            successMsg.insert(0, "恭喜您，数据已全部导入成功！共 " + successNum + " 条");
            return successMsg.toString();
        }
    }

    /** 生成项目编号 ZS+YYYYMMDD+4位当日序号 */
    private String genProjectCode()
    {
        String datePart = new SimpleDateFormat("yyyyMMdd").format(new Date());
        String prefix = "ZS" + datePart;
        String maxCode = investProjectMapper.selectMaxProjectCodeByPrefix(prefix);
        int seq = 1;
        if (StringUtils.isNotBlank(maxCode) && maxCode.length() >= prefix.length())
        {
            try
            {
                seq = Integer.parseInt(maxCode.substring(prefix.length())) + 1;
            }
            catch (NumberFormatException e)
            {
                seq = 1;
            }
        }
        return prefix + String.format("%04d", seq);
    }
}
