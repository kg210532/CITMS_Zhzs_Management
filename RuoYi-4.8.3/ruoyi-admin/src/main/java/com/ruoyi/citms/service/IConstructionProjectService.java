package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.ConstructionProject;

/**
 * 建设项目 业务接口
 *
 * @author CITMS
 */
public interface IConstructionProjectService
{
    public ConstructionProject selectConstructionProjectById(ConstructionProject constructionProject);

    /** 列表查询（方法上加 @DataScope 以注入数据权限过滤） */
    public List<ConstructionProject> selectConstructionProjectList(ConstructionProject constructionProject);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行，调用方须用 ExportLimits.overLimit 判定 */
    public List<ConstructionProject> selectConstructionProjectListForExport(ConstructionProject constructionProject);

    public int insertConstructionProject(ConstructionProject constructionProject);

    public int updateConstructionProject(ConstructionProject constructionProject);

    /** 逻辑删除（按逗号分隔的 id 串，需带数据权限实体以做越权守卫） */
    public int deleteConstructionProjectByIds(ConstructionProject constructionProject);

    /** Excel 批量导入；返回处理结果描述信息 */
    public String importConstructionProject(List<ConstructionProject> constructionProjectList, boolean updateSupport, String operName);

    /**
     * P6-2 从招商项目带入：按 §四.3 显式字段映射（禁反射）从招商项目复制 12 个字段，
     * 返回预填 ConstructionProject 供前端填充表单（不落库草稿）。
     * 父项不存在或已逻辑删除时返回 null。
     */
    public ConstructionProject bringFromInvest(Long investmentProjectId);
}
