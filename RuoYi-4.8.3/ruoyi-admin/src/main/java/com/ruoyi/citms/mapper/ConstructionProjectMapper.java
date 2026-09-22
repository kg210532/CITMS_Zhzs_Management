package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.ConstructionProject;

/**
 * 建设项目 Mapper
 *
 * @author CITMS
 */
public interface ConstructionProjectMapper
{
    /** 按主键查询 */
    ConstructionProject selectConstructionProjectById(Long id);

    /** 按主键查询（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    ConstructionProject selectConstructionProjectByIdAuth(ConstructionProject constructionProject);

    /** 按项目编号查询（导入去重用） */
    ConstructionProject selectConstructionProjectByCode(String projectCode);

    /** 列表查询（带数据权限片段 ${params.dataScope}） */
    List<ConstructionProject> selectConstructionProjectList(ConstructionProject constructionProject);

    /** 新增 */
    int insertConstructionProject(ConstructionProject constructionProject);

    /** P9-4: 回收站恢复 — 将逻辑删除行恢复为活跃 */
    int undeleteById(Long id);

    /** 更新（仅业务字段，保留上报人/编号/创建信息） */
    int updateConstructionProject(ConstructionProject constructionProject);

    /** 逻辑删除（按主键批量） */
    int deleteConstructionProjectByIds(String[] ids);

    /** 取某前缀下的最大编号（用于生成当日序号） */
    String selectMaxProjectCodeByPrefix(String prefix);

    /** P5 T4: 审核状态回流——按主键更新 audit_status */
    int updateAuditStatusById(java.util.Map<String, Object> params);
}
