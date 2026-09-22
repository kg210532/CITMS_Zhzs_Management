package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.InvestProject;

/**
 * 招商引资项目 Mapper（纯接口，由 @MapperScan("com.ruoyi.**.mapper") 统一扫描）
 *
 * @author CITMS
 */
public interface InvestProjectMapper
{
    /** 按主键查询 */
    public InvestProject selectInvestmentProjectById(Long id);

    /** 按主键查询（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    public InvestProject selectInvestmentProjectByIdAuth(InvestProject investProject);

    /** 按项目编号查询（导入去重用，绕过数据权限） */
    public InvestProject selectInvestmentProjectByCode(String projectCode);

    /** 分页/条件列表查询（含数据权限过滤 ${params.dataScope}） */
    public List<InvestProject> selectInvestmentProjectList(InvestProject investProject);

    /** 新增 */
    public int insertInvestmentProject(InvestProject investProject);

    /** P9-4: 回收站恢复 — 将逻辑删除行恢复为活跃 */
    int undeleteById(Long id);

    /** 编辑（仅更新业务字段，保留上报人/部门/编号/创建信息） */
    public int updateInvestmentProject(InvestProject investProject);

    /** 逻辑删除（is_deleted=1） */
    public int deleteInvestmentProjectByIds(String[] ids);

    /** 取某前缀下最大项目编号（用于生成 ZS+YYYYMMDD+4位 序号） */
    public String selectMaxProjectCodeByPrefix(String prefix);

    /** P5 T4: 审核状态回流——按主键更新 audit_status */
    public int updateAuditStatusById(java.util.Map<String, Object> params);
}
