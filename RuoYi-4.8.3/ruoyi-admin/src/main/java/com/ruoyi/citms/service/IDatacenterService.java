package com.ruoyi.citms.service;

import java.util.List;
import com.ruoyi.citms.domain.ConstructionProject;
import com.ruoyi.citms.domain.InvestProject;
import com.ruoyi.citms.domain.LandTransfer;

/**
 * 数据中心 Service（三库只读）
 *
 * <p>本接口所有方法均为只读查询，<b>严禁</b>出现 insert / update / delete 方法。
 * 导出 = 查询 + 写响应流，不落库。
 *
 * @author CITMS
 */
public interface IDatacenterService
{
    /** 招商数据中心列表（分页由 Controller 层 startPage 处理） */
    List<InvestProject> selectInvestList(InvestProject query);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行 */
    List<InvestProject> selectInvestListForExport(InvestProject query);

    /** 招商数据中心详情（含部门级授权校验） */
    InvestProject selectInvestById(InvestProject query);

    /** 建设数据中心列表 */
    List<ConstructionProject> selectConstructList(ConstructionProject query);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行 */
    List<ConstructionProject> selectConstructListForExport(ConstructionProject query);

    /** 建设数据中心详情（含部门级授权校验） */
    ConstructionProject selectConstructById(ConstructionProject query);

    /** 土地数据中心列表 */
    List<LandTransfer> selectLandList(LandTransfer query);

    /** 导出专用查询（P11-2/P1-3）：只取「上限+1」行 */
    List<LandTransfer> selectLandListForExport(LandTransfer query);

    /** 土地数据中心详情（含部门级授权校验） */
    LandTransfer selectLandById(LandTransfer query);
}
