package com.ruoyi.citms.constant;

/**
 * CITMS 综合治税系统 常量
 *
 * <p>说明：本项目的业务菜单由 P1 建库脚本（sql/p1_03_menu_org_user.sql）插入到若依
 * <code>sys_menu</code> 表，统一使用 menu_id &gt;= 2000 的号段，根节点为 2000「综合治税」。
 * 前端通过 {@code /citms/menu/nav} 取菜单时，后端只返回该号段的节点，
 * 从而天然屏蔽若依自带的演示菜单（系统管理 id=1、若依官网 id=4 等），
 * 无需改动任何若依原生数据，遵守「只增不改原生表」红线。</p>
 *
 * @author CITMS
 */
public class CitmsConstants
{
    /** CITMS 菜单根节点 menu_id（综合治税） */
    public static final Long CITMS_MENU_ROOT_ID = 2000L;

    /** CITMS 菜单号段起始 menu_id，小于该值的视为若依原生/演示菜单，前端不展示 */
    public static final Long CITMS_MENU_ID_MIN = 2000L;

    /** 菜单类型：目录 */
    public static final String MENU_TYPE_DIR = "M";

    /** 菜单类型：菜单（内容页） */
    public static final String MENU_TYPE_MENU = "C";

    /** 菜单类型：按钮 */
    public static final String MENU_TYPE_BUTTON = "F";

    /** 菜单显示状态：显示 */
    public static final String MENU_VISIBLE_SHOW = "0";
}
