package com.ruoyi.citms.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.citms.domain.TaxData;

/**
 * 税务数据 Mapper 接口（CITMS 业务模块）
 *
 * @author CITMS
 */
public interface TaxDataMapper
{
    /** 按主键查询 */
    public TaxData selectTaxDataById(Long id);

    /** 按主键查询（带部门级数据权限，供 IDOR 修复的越权守卫使用） */
    public TaxData selectTaxDataByIdAuth(TaxData taxData);

    /** 按三元组查询（导入去重用）：tax_id_number + tax_period + tax_type（uk_tax_triple，D-05） */
    public TaxData selectTaxDataByTriple(@Param("taxIdNumber") String taxIdNumber,
                                         @Param("taxPeriod") String taxPeriod,
                                         @Param("taxType") String taxType);

    /** 分页列表（带数据权限 ${params.dataScope}） */
    public List<TaxData> selectTaxDataList(TaxData taxData);

    /** 新增 */
    public int insertTaxData(TaxData taxData);

    /** P9-4: 回收站恢复 — 将逻辑删除行恢复为活跃 */
    int undeleteById(Long id);

    /** 更新（仅业务字段，保留上报人/编号/创建信息） */
    public int updateTaxData(TaxData taxData);

    /** 逻辑删除（按主键数组） */
    public int deleteTaxDataByIds(String[] ids);

    /** P5 T4: 审核状态回流——按主键更新 audit_status */
    public int updateAuditStatusById(java.util.Map<String, Object> params);
}
