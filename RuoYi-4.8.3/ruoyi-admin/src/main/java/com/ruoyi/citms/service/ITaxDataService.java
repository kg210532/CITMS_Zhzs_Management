package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.TaxData;

/**
 * 税务数据 业务层接口（CITMS 业务模块）
 *
 * @author CITMS
 */
public interface ITaxDataService
{
    /** 分页列表（带数据权限） */
    public List<TaxData> selectTaxDataList(TaxData taxData);

    /** 按主键查询（带部门级数据权限，供 IDOR 越权守卫） */
    public TaxData selectTaxDataById(TaxData taxData);

    /** 新增 */
    public int insertTaxData(TaxData taxData);

    /** 更新（仅覆盖非空字段，保留系统归属字段） */
    public int updateTaxData(TaxData taxData);

    /** 逻辑删除（带数据权限实体以做越权守卫） */
    public int deleteTaxDataByIds(TaxData taxData);

    /** 导入（按 纳税人识别号+税款所属期+税种 三元组去重） */
    public String importTaxData(List<TaxData> taxDataList, boolean updateSupport, String operName);
}
