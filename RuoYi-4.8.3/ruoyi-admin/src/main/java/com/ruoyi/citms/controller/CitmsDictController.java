package com.ruoyi.citms.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.citms.domain.vo.CitmsDictDataVo;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.entity.SysDictData;
import com.ruoyi.system.service.ISysDictTypeService;

/**
 * CITMS 字典（只读接口）
 *
 * <p>若依非分离版没有 {@code /system/dict/data/type/{type}} 这种 JSON 接口，
 * 只有分页列表 {@code /system/dict/data/list}（需要 system:dict:list 权限，普通业务角色没有）。
 * 这里补一个只读的类型查询接口，让前端字典不必再在代码里抄一份死数据。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/dict")
public class CitmsDictController
{
    @Autowired
    private ISysDictTypeService dictTypeService;

    /**
     * 按字典类型取字典数据
     *
     * @param dictType 字典类型，如 citms_project_status
     */
    @GetMapping("/type/{dictType}")
    public AjaxResult dictType(@PathVariable("dictType") String dictType)
    {
        List<CitmsDictDataVo> result = new ArrayList<CitmsDictDataVo>();
        List<SysDictData> dataList = dictTypeService.selectDictDataByType(dictType);
        if (dataList != null)
        {
            for (SysDictData d : dataList)
            {
                result.add(new CitmsDictDataVo(d.getDictCode(), d.getDictSort(), d.getDictLabel(), d.getDictValue(),
                        d.getDictType(), d.getCssClass(), d.getListClass(), d.getIsDefault()));
            }
        }
        return AjaxResult.success(result);
    }
}
