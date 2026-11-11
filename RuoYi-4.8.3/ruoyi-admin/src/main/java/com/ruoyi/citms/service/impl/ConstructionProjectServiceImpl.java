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
import com.github.pagehelper.PageHelper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.text.Convert;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.alibaba.fastjson.JSON;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.mapper.ConstructionProjectMapper;
import com.ruoyi.citms.service.IConstructionProjectService;
import com.ruoyi.citms.service.IInvestProjectService;
import com.ruoyi.citms.service.IRecycleService;
import com.ruoyi.citms.util.AuditStatusGuard;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.util.StatusTransitionGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.citms.util.ImportErrorFormatter;

/**
 * 建设项目 业务实现
 *
 * @author CITMS
 */
@Service
public class ConstructionProjectServiceImpl implements IConstructionProjectService
{
    private static final Logger log = LoggerFactory.getLogger(ConstructionProjectServiceImpl.class);

    @Autowired
    private ConstructionProjectMapper constructionProjectMapper;

    /** P6-2 从招商带入：注入招商 Service 读取父项（只读，不做数据权限守卫——带入仅预填，提交时走 add/edit 守卫） */
    @Autowired
    private IInvestProjectService investProjectService;

    // P9-4: 回收站快照
    @Autowired
    private IRecycleService recycleService;

    // R2 P1-9（4-E）：状态流转守卫 —— 规则来自 citms_status_transition，禁止跨级回退
    @Autowired
    private StatusTransitionGuard statusTransitionGuard;

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<ConstructionProject> selectConstructionProjectList(ConstructionProject constructionProject)
    {
        return constructionProjectMapper.selectConstructionProjectList(constructionProject);
    }

    /**
     * P11-2 / 评审 P1-3：导出专用查询——只取「上限 + 1」行。
     *
     * <p>{@code count=false} 避免为导出多付一次 count(*) 全表扫；{@code clearPage()} 必须放在
     * finally，否则 PageHelper 的 ThreadLocal 分页参数会污染同线程后续查询。</p>
     */
    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public List<ConstructionProject> selectConstructionProjectListForExport(ConstructionProject constructionProject)
    {
        PageHelper.startPage(1, ExportLimits.MAX_ROWS + 1, false);
        try
        {
            return constructionProjectMapper.selectConstructionProjectList(constructionProject);
        }
        finally
        {
            PageHelper.clearPage();
        }
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public ConstructionProject selectConstructionProjectById(ConstructionProject constructionProject)
    {
        ConstructionProject record = constructionProjectMapper.selectConstructionProjectByIdAuth(constructionProject);
        if (record == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        return record;
    }

    @Override
    public int insertConstructionProject(ConstructionProject constructionProject)
    {
        String loginName = ShiroUtils.getLoginName();
        Date now = new Date();
        constructionProject.setCreateBy(loginName);
        constructionProject.setCreateTime(now);
        constructionProject.setUpdateBy(loginName);
        constructionProject.setUpdateTime(now);
        constructionProject.setIsDeleted(0);
        if (constructionProject.getIsArchived() == null)
        {
            constructionProject.setIsArchived(0);
        }
        // 归属信息：以当前登录人为上报人（数据权限过滤专用列）
        Long userId = ShiroUtils.getUserId();
        constructionProject.setReporterId(userId);
        SysUser user = ShiroUtils.getSysUser();
        constructionProject.setDeptId(user != null ? user.getDeptId() : null);
        constructionProject.setUserId(userId);
        constructionProject.setReportTime(now);
        if (StringUtils.isEmpty(constructionProject.getProjectId()))
        {
            constructionProject.setProjectId(UUID.randomUUID().toString().replace("-", ""));
        }
        if (StringUtils.isEmpty(constructionProject.getProjectCode()))
        {
            constructionProject.setProjectCode(genProjectCode());
        }
        if (StringUtils.isEmpty(constructionProject.getProjectStatus()))
        {
            // 建设项目默认「建设中」
            constructionProject.setProjectStatus("IN_PROGRESS");
        }
        // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
        // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
        constructionProject.setAuditStatus(AuditStatusGuard.applyOnInsert(constructionProject.getAuditStatus()));
        if (constructionProject.getIsCompleted() == null)
        {
            constructionProject.setIsCompleted(0);
        }
        return constructionProjectMapper.insertConstructionProject(constructionProject);
    }

    @Override
    @DataScope(deptAlias = "i", userAlias = "i")
    public int updateConstructionProject(ConstructionProject constructionProject)
    {
        // 越权守卫：仅可修改本部门（数据权限范围内）的数据，否则抛异常拦截
        ConstructionProject existing = constructionProjectMapper.selectConstructionProjectByIdAuth(constructionProject);
        if (existing == null)
        {
            throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
        }
        // R2 P1-9（4-E）：先取库内状态，作为流转校验的起点（copyProperties 之后就被覆盖了）
        String oldStatus = existing.getProjectStatus();
        BeanUtils.copyProperties(constructionProject, existing, getNullPropertyNames(constructionProject));
        // R2 P1-9（4-E）：状态流转校验 + prev_status 维护（跨级推进/跨级回退一律拒绝）
        existing.setPrevStatus(statusTransitionGuard.check("CONSTRUCTION", "建设项目", oldStatus,
                constructionProject.getProjectStatus() != null ? constructionProject.getProjectStatus() : oldStatus,
                existing.getPrevStatus()));
        // R2 P0-2：审核态是流程态，业务表单不得写入 ——
        // 允许回写 DRAFT/REJECTED；传 APPROVED 则回退为库内真值（并记 warn 留痕）
        existing.setAuditStatus(AuditStatusGuard.applyOnEdit(
                constructionProject.getAuditStatus(), existing.getAuditStatus()));
        existing.setUpdateBy(ShiroUtils.getLoginName());
        existing.setUpdateTime(new Date());
        // 上报人/部门/编号/创建信息为系统归属字段，编辑时保持不变
        int rows = constructionProjectMapper.updateConstructionProject(existing);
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
    public int deleteConstructionProjectByIds(ConstructionProject constructionProject)
    {
        // 越权守卫：逐个校验 ID 是否在本部门（数据权限范围）内，任一越权即整批拒绝
        String ids = (String) constructionProject.getParams().get("ids");
        String[] idArray = Convert.toStrArray(ids);
        for (String idStr : idArray)
        {
            constructionProject.setId(Long.valueOf(idStr));
            if (constructionProjectMapper.selectConstructionProjectByIdAuth(constructionProject) == null)
            {
                throw new ServiceException("您没有该数据的权限，请联系管理员添加权限");
            }
        }
        // P9-4: 删除前写入回收站快照
        for (String idStr : idArray)
        {
            ConstructionProject entity = constructionProjectMapper.selectConstructionProjectById(Long.valueOf(idStr));
            if (entity != null)
            {
                recycleService.snapshotAndDelete("CONSTRUCTION", Long.valueOf(idStr), JSON.toJSONString(entity));
            }
        }
        return constructionProjectMapper.deleteConstructionProjectByIds(Convert.toStrArray(ids));
    }

    @Override
    public String importConstructionProject(List<ConstructionProject> constructionProjectList, boolean updateSupport, String operName)
    {
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();

        for (ConstructionProject p : constructionProjectList)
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
                if (StringUtils.isEmpty(p.getProjectStatus()))
                {
                    p.setProjectStatus("IN_PROGRESS");
                }
                // R2 P0-2：审核态是流程态，业务表单不得写入 —— 无条件置 DRAFT
                // （原为「仅当为空才置 DRAFT」，前端可传 APPROVED 伪造审核通过）
                p.setAuditStatus(AuditStatusGuard.applyOnInsert(p.getAuditStatus()));

                ConstructionProject exist = constructionProjectMapper.selectConstructionProjectByCode(p.getProjectCode());
                if (exist == null)
                {
                    if (StringUtils.isEmpty(p.getProjectCode()))
                    {
                        p.setProjectCode(genProjectCode());
                    }
                    constructionProjectMapper.insertConstructionProject(p);
                    successNum++;
                }
                else if (updateSupport)
                {
                    p.setId(exist.getId());
                    constructionProjectMapper.updateConstructionProject(p);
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
                log.error("[导入] 建设 项目编号={} 错误码={}", p.getProjectCode(), traceCode, e);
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

    /** 生成项目编号 JS+YYYYMMDD+4位当日序号 */
    private String genProjectCode()
    {
        String datePart = new SimpleDateFormat("yyyyMMdd").format(new Date());
        String prefix = "JS" + datePart;
        String maxCode = constructionProjectMapper.selectMaxProjectCodeByPrefix(prefix);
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

    /**
     * P6-2 从招商项目带入（§四.3 显式字段映射，禁反射）。
     * <p>返回预填 ConstructionProject 供前端填充表单（不落库草稿）。
     * 父项不存在或已逻辑删除时返回 null。</p>
     *
     * <p>映射表（建设目标 ← 招商源）：</p>
     * <ul>
     *   <li>projectName ← projectName（同名）</li>
     *   <li>constructionUnit ← constructionUnitName（⚠️改名）</li>
     *   <li>projectAddress ← projectAddress（同名）</li>
     *   <li>totalInvestment ← investmentAmount（⚠️改名）</li>
     *   <li>receivedAmount ← receivedAmount（同名）</li>
     *   <li>paidAmount ← paidAmount（同名）</li>
     *   <li>inputUnit ← inputUnit（同名）</li>
     *   <li>industryType ← industryType（同名，D-19）</li>
     *   <li>generalContractor ← generalContractorPerson（⚠️改名）</li>
     *   <li>generalContractorContract ← generalContractorContract（同名）</li>
     *   <li>generalContractorReceived ← generalContractorReceived（同名）</li>
     *   <li>generalContractorPaid ← generalContractorPaid（同名）</li>
     * </ul>
     * <p>不复制：招商 generalContractorProgress / generalContractorInputUnit（建设无对应）；
     * 建设 progressPercent(D-19) 招商无，留手工填。</p>
     */
    @Override
    public ConstructionProject bringFromInvest(Long investmentProjectId)
    {
        if (investmentProjectId == null)
        {
            return null;
        }
        InvestProject query = new InvestProject();
        query.setId(investmentProjectId);
        InvestProject invest = investProjectService.selectInvestmentProjectById(query);
        if (invest == null)
        {
            return null;
        }
        ConstructionProject prefilled = new ConstructionProject();
        prefilled.setInvestmentProjectId(investmentProjectId);
        // —— §四.3 显式字段映射（禁反射、禁凭记忆）——
        prefilled.setProjectName(invest.getProjectName());
        prefilled.setConstructionUnit(invest.getConstructionUnitName());          // ⚠️改名
        prefilled.setProjectAddress(invest.getProjectAddress());
        prefilled.setTotalInvestment(invest.getInvestmentAmount());                // ⚠️改名
        prefilled.setReceivedAmount(invest.getReceivedAmount());
        prefilled.setPaidAmount(invest.getPaidAmount());
        prefilled.setInputUnit(invest.getInputUnit());
        prefilled.setIndustryType(invest.getIndustryType());                       // D-19 同名
        prefilled.setGeneralContractor(invest.getGeneralContractorPerson());       // ⚠️改名
        prefilled.setGeneralContractorContract(invest.getGeneralContractorContract());
        prefilled.setGeneralContractorReceived(invest.getGeneralContractorReceived());
        prefilled.setGeneralContractorPaid(invest.getGeneralContractorPaid());
        // progressPercent 不复制（招商无对应字段，D-19 手工填）
        return prefilled;
    }
}
