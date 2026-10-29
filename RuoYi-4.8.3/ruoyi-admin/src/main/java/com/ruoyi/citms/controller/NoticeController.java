package com.ruoyi.citms.controller;

import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.poi.ExcelUtil;
import com.ruoyi.common.core.domain.entity.SysDictData;
import com.ruoyi.citms.domain.Notice;
import com.ruoyi.citms.service.INoticeService;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.citms.util.ExportLimits;
import com.ruoyi.citms.util.HtmlSanitizer;

/**
 * 通知公告 控制器（CITMS 业务模块，RESTful JSON，供 citms-ui 调用）
 *
 * <p>约定：读权限 {@code citms:notice:list}；写权限（新增/编辑/删除/发布/撤回）统一 {@code citms:notice:report}。
 * content 富文本在 Service 层经 Jsoup 白名单清洗。</p>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms/notice")
public class NoticeController extends BaseController
{
    @Autowired
    private INoticeService noticeService;

    @RequiresPermissions("citms:notice:list")
    @GetMapping("/list")
    public TableDataInfo list(Notice notice)
    {
        startPage();
        List<Notice> list = noticeService.selectNoticeList(notice);
        return getDataTable(list);
    }

    @RequiresPermissions("citms:notice:list")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        Notice notice = new Notice();
        notice.setId(id);
        return AjaxResult.success(noticeService.selectNoticeById(notice));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.INSERT)
    @PostMapping("/add")
    public AjaxResult add(Notice notice)
    {
        return toAjax(noticeService.insertNotice(notice));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.UPDATE)
    @PostMapping("/edit")
    public AjaxResult edit(Notice notice)
    {
        return toAjax(noticeService.updateNotice(notice));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.DELETE)
    @PostMapping("/remove")
    public AjaxResult remove(@RequestParam("ids") String ids)
    {
        Notice notice = new Notice();
        notice.getParams().put("ids", ids);
        return toAjax(noticeService.deleteNoticeByIds(notice));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.OTHER)
    @PostMapping("/publish/{id}")
    public AjaxResult publish(@PathVariable("id") Long id)
    {
        Notice notice = new Notice();
        notice.setId(id);
        return toAjax(noticeService.publish(notice, ShiroUtils.getLoginName()));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.OTHER)
    @PostMapping("/withdraw/{id}")
    public AjaxResult withdraw(@PathVariable("id") Long id)
    {
        Notice notice = new Notice();
        notice.setId(id);
        return toAjax(noticeService.withdraw(notice, ShiroUtils.getLoginName()));
    }

    /**
     * 富文本预览清洗（P11-3 / 评审 P2-10）。
     *
     * <p>前端预览不再自己用正则做安全判定，改为把待预览内容交本接口，
     * 由服务端用与入库完全相同的 {@link HtmlSanitizer}（Jsoup Safelist）清洗后返回。
     * 这样连「历史直插、未经清洗」的公告也会在预览时被净化。</p>
     */
    @RequiresPermissions("citms:notice:list")
    @PostMapping("/preview")
    public AjaxResult preview(@RequestParam(value = "content", required = false) String content)
    {
        return AjaxResult.success(HtmlSanitizer.sanitize(content == null ? "" : content));
    }

    @RequiresPermissions("citms:notice:report")
    @Log(title = "通知公告", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Notice notice)
    {
        List<Notice> list = noticeService.selectNoticeListForExport(notice);
        // P11-2 / 评审 P1-3：导出上限护栏（判定必须早于 util.exportExcel，见 ExportLimits 类注释）
        if (ExportLimits.overLimit(list))
        {
            throw new ServiceException(ExportLimits.overLimitMessage(list.size()));
        }
        ExcelUtil<Notice> util = new ExcelUtil<Notice>(Notice.class);
        util.exportExcel(response, list, "通知公告");
    }

    // ==================== 公告类型管理（字典 citms_notice_type） ====================

    @RequiresPermissions("citms:notice:type")
    @GetMapping("/type/list")
    public AjaxResult typeList()
    {
        return AjaxResult.success(noticeService.selectNoticeTypeList());
    }

    @RequiresPermissions("citms:notice:type")
    @Log(title = "公告类型", businessType = BusinessType.INSERT)
    @PostMapping("/type/add")
    public AjaxResult typeAdd(SysDictData dictData)
    {
        return toAjax(noticeService.insertNoticeType(dictData));
    }

    @RequiresPermissions("citms:notice:type")
    @Log(title = "公告类型", businessType = BusinessType.UPDATE)
    @PostMapping("/type/edit")
    public AjaxResult typeEdit(SysDictData dictData)
    {
        return toAjax(noticeService.updateNoticeType(dictData));
    }

    @RequiresPermissions("citms:notice:type")
    @Log(title = "公告类型", businessType = BusinessType.DELETE)
    @PostMapping("/type/remove")
    public AjaxResult typeRemove(@RequestParam("dictCode") Long dictCode)
    {
        return toAjax(noticeService.deleteNoticeType(dictCode));
    }
}
