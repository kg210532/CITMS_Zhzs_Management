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

    /** 按主键查询 */
    public LandTransfer selectLandTransferById(Long id);

    /** 新增 */
    public int insertLandTransfer(LandTransfer landTransfer);

    /** 更新（仅覆盖非空字段，保留系统归属字段） */
    public int updateLandTransfer(LandTransfer landTransfer);

    /** 逻辑删除 */
    public int deleteLandTransferByIds(String ids);

    /** 导入（按地块编号去重） */
    public String importLandTransfer(List<LandTransfer> landTransferList, boolean updateSupport, String operName);
}
