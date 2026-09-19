package com.ruoyi.citms.controller;

import java.util.List;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.citms.domain.RecycleBin;
import com.ruoyi.citms.service.IRecycleService;

/**
 * 回收站（CITMS）
 *
 * <p>P9-4：已删除业务记录的快照列表、详情、恢复、彻底清除。仅管理员可见。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/recycle")
public class RecycleController extends BaseController
{
    @Autowired
    private IRecycleService recycleService;

    /** 回收站列表（分页，支持 businessType/restoreStatus/keyword 筛选） */
    @RequiresPermissions("citms:recycle:list")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "10") int pageSize,
                              @RequestParam(required = false) String businessType,
                              @RequestParam(required = false) String restoreStatus,
                              @RequestParam(required = false) String keyword)
    {
        List<RecycleBin> rows = recycleService.selectRecycleList(pageNum, pageSize, businessType, restoreStatus, keyword);
        int total = recycleService.countRecycleList(businessType, restoreStatus, keyword);
        TableDataInfo rsp = new TableDataInfo();
        rsp.setCode(0);
        rsp.setMsg("查询成功");
        rsp.setRows(rows);
        rsp.setTotal(total);
        return rsp;
    }

    /** 回收站详情（含 JSON 快照） */
    @RequiresPermissions("citms:recycle:query")
    @GetMapping("/{recycleId}")
    public AjaxResult detail(@PathVariable String recycleId)
    {
        RecycleBin bin = recycleService.selectByRecycleId(recycleId);
        if (bin == null)
        {
            return AjaxResult.error("记录不存在或已清除");
        }
        return AjaxResult.success(bin);
    }

    /** 恢复业务记录 + 附件关联 */
    @RequiresPermissions("citms:recycle:restore")
    @PutMapping("/restore/{recycleId}")
    public AjaxResult restore(@PathVariable String recycleId)
    {
        recycleService.restore(recycleId);
        return AjaxResult.success("恢复成功");
    }

    /** 彻底删除（不可逆） */
    @RequiresPermissions("citms:recycle:purge")
    @DeleteMapping("/purge/{recycleId}")
    public AjaxResult purge(@PathVariable String recycleId)
    {
        recycleService.purge(recycleId);
        return AjaxResult.success("已彻底删除");
    }
}
