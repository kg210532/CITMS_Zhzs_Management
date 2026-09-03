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

    public int insertConstructionProject(ConstructionProject constructionProject);

    public int updateConstructionProject(ConstructionProject constructionProject);

    /** 逻辑删除（按逗号分隔的 id 串，需带数据权限实体以做越权守卫） */
    public int deleteConstructionProjectByIds(ConstructionProject constructionProject);

    /** Excel 批量导入；返回处理结果描述信息 */
    public String importConstructionProject(List<ConstructionProject> constructionProjectList, boolean updateSupport, String operName);
}
