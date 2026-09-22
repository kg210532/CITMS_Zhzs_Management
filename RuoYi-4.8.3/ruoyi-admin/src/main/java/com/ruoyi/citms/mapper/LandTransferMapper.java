package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.LandTransfer;

/**
 * 土地出让 Mapper 接口（CITMS 业务模块）
 *
 * @author CITMS
 */
public interface LandTransferMapper
{
    /** 按主键查询 */
    public LandTransfer selectLandTransferById(Long id);

    /** 按主键查询（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    public LandTransfer selectLandTransferByIdAuth(LandTransfer landTransfer);

    /** 按地块编号查询（导入去重用） */
    public LandTransfer selectLandTransferByPlotNumber(String plotNumber);

    /** 分页列表（带数据权限 ${params.dataScope}） */
    public List<LandTransfer> selectLandTransferList(LandTransfer landTransfer);

    /** 新增 */
    public int insertLandTransfer(LandTransfer landTransfer);

    /** P9-4: 回收站恢复 — 将逻辑删除行恢复为活跃 */
    int undeleteById(Long id);

    /** 更新（仅业务字段，保留上报人/编号/创建信息） */
    public int updateLandTransfer(LandTransfer landTransfer);

    /** 逻辑删除（按主键数组） */
    public int deleteLandTransferByIds(String[] ids);

    /** 按前缀取最大地块编号（自动编号用） */
    public String selectMaxPlotNumberByPrefix(String prefix);

    /** P5 T4: 审核状态回流——按主键更新 audit_status */
    public int updateAuditStatusById(java.util.Map<String, Object> params);
}
