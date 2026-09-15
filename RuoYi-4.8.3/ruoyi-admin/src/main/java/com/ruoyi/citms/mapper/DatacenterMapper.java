package com.ruoyi.citms.mapper;

import java.util.List;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.domain.LandTransfer;

/**
 * 数据中心 Mapper（三库只读）
 *
 * <p>本接口所有方法均为只读查询，<b>严禁</b>出现 insert / update / delete 方法。
 * 高级筛选条件由各 domain 实体的查询字段承载（继承 BaseEntity，含 params.dataScope）。
 *
 * @author CITMS
 */
public interface DatacenterMapper
{
    /** 招商数据中心列表（只读 + 数据权限） */
    List<InvestProject> selectInvestList(InvestProject query);

    /** 招商数据中心详情（部门级授权） */
    InvestProject selectInvestById(InvestProject query);

    /** 建设数据中心列表（只读 + 数据权限） */
    List<ConstructionProject> selectConstructList(ConstructionProject query);

    /** 建设数据中心详情（部门级授权） */
    ConstructionProject selectConstructById(ConstructionProject query);

    /** 土地数据中心列表（只读 + 数据权限） */
    List<LandTransfer> selectLandList(LandTransfer query);

    /** 土地数据中心详情（部门级授权） */
    LandTransfer selectLandById(LandTransfer query);
}
