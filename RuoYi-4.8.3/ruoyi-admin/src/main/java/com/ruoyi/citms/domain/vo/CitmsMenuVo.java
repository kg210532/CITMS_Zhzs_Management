package com.ruoyi.citms.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * CITMS 前端导航菜单节点
 *
 * <p>与若依 SysMenu 实体解耦：只暴露前端渲染菜单必需字段，
 * 不暴露 createBy/createTime 等审计字段，也不暴露 F（按钮）类型节点。</p>
 *
 * @author CITMS
 */
public class CitmsMenuVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 菜单ID */
    private Long id;

    /** 父菜单ID */
    private Long parentId;

    /** 菜单名称 */
    private String name;

    /** 路由地址（目录类型为空） */
    private String path;

    /** 菜单图标（若依库里存的是 Font Awesome 类名，如 fa fa-sitemap） */
    private String icon;

    /** 权限标识 */
    private String perms;

    /** 菜单类型 M=目录 C=菜单 */
    private String type;

    /** 显示顺序 */
    private String orderNum;

    /** 子菜单 */
    private List<CitmsMenuVo> children = new ArrayList<CitmsMenuVo>();

    public CitmsMenuVo()
    {
    }

    public CitmsMenuVo(Long id, Long parentId, String name, String path, String icon, String perms, String type,
            String orderNum)
    {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.path = path;
        this.icon = icon;
        this.perms = perms;
        this.type = type;
        this.orderNum = orderNum;
    }

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getName()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = name;
    }

    public String getPath()
    {
        return path;
    }

    public void setPath(String path)
    {
        this.path = path;
    }

    public String getIcon()
    {
        return icon;
    }

    public void setIcon(String icon)
    {
        this.icon = icon;
    }

    public String getPerms()
    {
        return perms;
    }

    public void setPerms(String perms)
    {
        this.perms = perms;
    }

    public String getType()
    {
        return type;
    }

    public void setType(String type)
    {
        this.type = type;
    }

    public String getOrderNum()
    {
        return orderNum;
    }

    public void setOrderNum(String orderNum)
    {
        this.orderNum = orderNum;
    }

    public List<CitmsMenuVo> getChildren()
    {
        return children;
    }

    public void setChildren(List<CitmsMenuVo> children)
    {
        this.children = children;
    }
}
