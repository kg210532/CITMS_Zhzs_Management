package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.InvestProject;

/**
 * 招商引资项目 业务接口
 *
 * @author CITMS
 */
public interface IInvestProjectService
{
    public InvestProject selectInvestmentProjectById(InvestProject investProject);

    /** 列表查询（方法上加 @DataScope 以注入数据权限过滤） */
    public List<InvestProject> selectInvestmentProjectList(InvestProject investProject);

    /**
     * 导出专用列表查询（P11-2 / 评审 P1-3）：只取「上限 + 1」行，保证内存有界
     * 且能区分「恰好等于上限」与「超限」。调用方须用 ExportLimits.overLimit 判定。
     */
    public List<InvestProject> selectInvestmentProjectListForExport(InvestProject investProject);

    public int insertInvestmentProject(InvestProject investProject);

    public int updateInvestmentProject(InvestProject investProject);

    /** 逻辑删除（按逗号分隔的 id 串，需带数据权限实体以做越权守卫） */
    public int deleteInvestmentProjectByIds(InvestProject investProject);

    /** Excel 批量导入；返回处理结果描述信息 */
    public String importInvestmentProject(List<InvestProject> investProjectList, boolean updateSupport, String operName);
}
