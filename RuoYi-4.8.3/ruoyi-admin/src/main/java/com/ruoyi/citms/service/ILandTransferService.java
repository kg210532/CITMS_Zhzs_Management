package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.LandTransfer;

/**
 * 土地出让 业务层接口（CITMS 业务模块）
 *
 * @author CITMS
 */
public interface ILandTransferService
{
    /** 分页列表（带数据权限） */
    public List<LandTransfer> selectLandTransferList(LandTransfer landTransfer);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行，调用方须用 ExportLimits.overLimit 判定 */
    public List<LandTransfer> selectLandTransferListForExport(LandTransfer landTransfer);

    /** 按主键查询（带部门级数据权限，供 IDOR 越权守卫） */
    public LandTransfer selectLandTransferById(LandTransfer landTransfer);

    /** 新增 */
    public int insertLandTransfer(LandTransfer landTransfer);

    /** 更新（仅覆盖非空字段，保留系统归属字段） */
    public int updateLandTransfer(LandTransfer landTransfer);

    /** 逻辑删除（带数据权限实体以做越权守卫） */
    public int deleteLandTransferByIds(LandTransfer landTransfer);

    /** 导入（按地块编号去重）。返回消息；若有失败行则同时生成错误报告，reportId 存入 threadLocal 供控制器读取 */
    public String importLandTransfer(List<LandTransfer> landTransferList, boolean updateSupport, String operName);

    /** 获取最近一次导入的错误报告文件路径（由控制器调用后立即清除） */
    public java.io.File getImportErrorReport();
}
