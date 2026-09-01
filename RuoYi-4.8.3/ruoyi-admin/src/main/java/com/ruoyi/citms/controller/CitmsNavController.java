package com.ruoyi.citms.controller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.citms.constant.CitmsConstants;
import com.ruoyi.citms.domain.vo.CitmsMenuVo;
import com.ruoyi.citms.domain.vo.CitmsUserInfoVo;
import com.ruoyi.citms.domain.vo.CitmsUserInfoVo.CitmsRoleVo;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysMenu;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.ShiroUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.ISysMenuService;
import com.ruoyi.system.service.ISysRoleService;

/**
 * CITMS 导航与当前用户信息（只读接口）
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>菜单由 {@code sys_menu} + {@code sys_role_menu} 真实 RBAC 驱动，不再是前端硬编码。
 *       管理员（isAdmin）拿到全部菜单，其余用户按角色授权，后端统一裁剪到 menu_id &gt;= 2000。</li>
 *   <li><b>祖先补全</b>：若依 {@code selectMenuAll} / {@code selectMenusByUser} 只回「被授权的节点」，
 *       不回祖先菜单。角色授权时常常只勾叶子（如 2001~2006）而没勾其父目录（2000），
 *       若直接按 parentId 拼树，子节点找不到父节点就会整棵树丢失（表现为侧边栏空白）。
 *       因此这里先按 parentId 链向上追溯，把缺失的祖先目录补齐后再建树。</li>
 *   <li>不加 {@code @RequiresPermissions}，任何已登录用户都可取「自己的」信息与菜单；
 *       Shiro 过滤器链 {@code /** -> user} 已保证必须登录。</li>
 *   <li>只读，不写库，不改任何若依原生数据。</li>
 * </ul>
 *
 * @author CITMS
 */
@RestController
@RequestMapping("/citms")
public class CitmsNavController
{
    /** 向上追溯祖先的最大层数，防御脏数据造成的 parentId 成环 */
    private static final int MAX_ANCESTOR_DEPTH = 32;

    @Autowired
    private ISysMenuService menuService;

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysDeptService deptService;

    /**
     * 当前用户可见的 CITMS 菜单树（真实 RBAC）
     */
    @GetMapping("/menu/nav")
    public AjaxResult nav()
    {
        SysUser user = ShiroUtils.getSysUser();
        if (user == null)
        {
            return AjaxResult.error("会话已失效，请重新登录");
        }

        // 1) 该用户被授权的全部菜单（扁平列表；管理员取全表，普通用户按角色授权）
        List<SysMenu> granted = menuService.selectMenuAll(user.getUserId());

        // 2) 只保留 CITMS 号段（>= 2000），若依原生菜单天然屏蔽
        Map<Long, SysMenu> nodeMap = new HashMap<Long, SysMenu>();
        Set<Long> keepIds = new HashSet<Long>();
        if (granted != null)
        {
            for (SysMenu menu : granted)
            {
                if (menu == null || menu.getMenuId() == null || menu.getMenuId() < CitmsConstants.CITMS_MENU_ID_MIN)
                {
                    continue;
                }
                nodeMap.put(menu.getMenuId(), menu);
                keepIds.add(menu.getMenuId());
            }
        }

        // 3) 向上追溯缺失的祖先目录并补齐
        List<Long> seeds = new ArrayList<Long>(keepIds);
        for (Long menuId : seeds)
        {
            collectAncestors(menuId, nodeMap, keepIds);
        }

        // 4) 建树：parentId 为 0 或父节点不在保留集合中的，视为根
        List<SysMenu> roots = new ArrayList<SysMenu>();
        for (Long menuId : keepIds)
        {
            SysMenu menu = nodeMap.get(menuId);
            Long parentId = menu.getParentId();
            if (parentId == null || parentId.longValue() == 0L || !keepIds.contains(parentId))
            {
                roots.add(menu);
            }
        }

        return AjaxResult.success(buildVoTree(roots, nodeMap, keepIds));
    }

    /**
     * 当前登录用户信息（含角色、部门、按钮权限）
     */
    @GetMapping("/user/info")
    public AjaxResult info()
    {
        SysUser user = ShiroUtils.getSysUser();
        if (user == null)
        {
            return AjaxResult.error("会话已失效，请重新登录");
        }
        Long userId = user.getUserId();

        CitmsUserInfoVo vo = new CitmsUserInfoVo();
        vo.setUserId(userId);
        vo.setLoginName(user.getLoginName());
        vo.setUserName(user.getUserName());
        vo.setEmail(user.getEmail());
        vo.setPhonenumber(user.getPhonenumber());
        vo.setAdmin(user.isAdmin());

        // 部门
        if (user.getDeptId() != null)
        {
            SysDept dept = deptService.selectDeptById(user.getDeptId());
            if (dept != null)
            {
                vo.setDeptId(dept.getDeptId());
                vo.setDeptName(dept.getDeptName());
            }
        }

        // 角色
        List<SysRole> roles = roleService.selectRolesByUserId(userId);
        if (roles != null)
        {
            for (SysRole role : roles)
            {
                CitmsRoleVo rvo = new CitmsRoleVo();
                rvo.setRoleId(role.getRoleId());
                rvo.setRoleName(role.getRoleName());
                rvo.setRoleKey(role.getRoleKey());
                rvo.setDataScope(role.getDataScope());
                vo.getRoles().add(rvo);
            }
        }

        // 按钮级权限（供前端 v-permission 类指令使用）
        Set<String> perms = menuService.selectPermsByUserId(userId);
        if (perms != null)
        {
            vo.getPermissions().addAll(perms);
        }
        return AjaxResult.success(vo);
    }

    // ------------------------------------------------------------------
    // 私有辅助
    // ------------------------------------------------------------------

    /**
     * 沿 parentId 链向上追溯，把缺失的祖先目录补进 nodeMap / keepIds。
     * 遇到已在集合中的节点、parentId 为 0、越过 CITMS 号段下界或菜单不存在时停止。
     */
    private void collectAncestors(Long menuId, Map<Long, SysMenu> nodeMap, Set<Long> keepIds)
    {
        SysMenu current = nodeMap.get(menuId);
        if (current == null)
        {
            return;
        }
        Long cursor = current.getParentId();
        int depth = 0;
        while (cursor != null && cursor.longValue() != 0L && depth++ < MAX_ANCESTOR_DEPTH)
        {
            if (keepIds.contains(cursor))
            {
                // 该祖先已存在，其上层此前也追溯过了，直接结束
                break;
            }
            if (cursor.longValue() < CitmsConstants.CITMS_MENU_ID_MIN)
            {
                // 已越过 CITMS 号段下界（理论上根 2000 的 parent 就是 0），不再引入若依原生菜单
                break;
            }
            SysMenu parent = nodeMap.get(cursor);
            if (parent == null)
            {
                parent = menuService.selectMenuById(cursor);
            }
            if (parent == null)
            {
                break;
            }
            nodeMap.put(cursor, parent);
            keepIds.add(cursor);
            cursor = parent.getParentId();
        }
    }

    /**
     * 递归构建前端导航树。
     */
    private List<CitmsMenuVo> buildVoTree(List<SysMenu> nodes, Map<Long, SysMenu> nodeMap, Set<Long> keepIds)
    {
        List<CitmsMenuVo> result = new ArrayList<CitmsMenuVo>();
        if (nodes == null || nodes.isEmpty())
        {
            return result;
        }

        List<SysMenu> sorted = new ArrayList<SysMenu>(nodes);
        Collections.sort(sorted, new Comparator<SysMenu>()
        {
            @Override
            public int compare(SysMenu a, SysMenu b)
            {
                int oa = parseOrderNum(a.getOrderNum());
                int ob = parseOrderNum(b.getOrderNum());
                if (oa != ob)
                {
                    return oa - ob;
                }
                return safeCompareId(a.getMenuId(), b.getMenuId());
            }
        });

        for (SysMenu menu : sorted)
        {
            CitmsMenuVo vo = toVo(menu);
            if (vo == null)
            {
                continue;
            }
            List<SysMenu> children = new ArrayList<SysMenu>();
            for (Long id : keepIds)
            {
                SysMenu candidate = nodeMap.get(id);
                if (candidate != null && java.util.Objects.equals(candidate.getParentId(), menu.getMenuId()))
                {
                    children.add(candidate);
                }
            }
            if (!children.isEmpty())
            {
                vo.setChildren(buildVoTree(children, nodeMap, keepIds));
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * 单个菜单节点转 VO。返回 null 表示不参与导航（非 CITMS 号段 / 按钮 / 隐藏菜单），予以剔除。
     */
    private CitmsMenuVo toVo(SysMenu menu)
    {
        if (menu == null || menu.getMenuId() == null || menu.getMenuId() < CitmsConstants.CITMS_MENU_ID_MIN)
        {
            return null;
        }
        String type = menu.getMenuType();
        // 只保留目录(M)与菜单(C)，按钮(F)不进导航
        if (!CitmsConstants.MENU_TYPE_DIR.equals(type) && !CitmsConstants.MENU_TYPE_MENU.equals(type))
        {
            return null;
        }
        // 隐藏菜单不展示
        if (StringUtils.isNotEmpty(menu.getVisible()) && !CitmsConstants.MENU_VISIBLE_SHOW.equals(menu.getVisible()))
        {
            return null;
        }

        String path = null;
        if (CitmsConstants.MENU_TYPE_MENU.equals(type) && StringUtils.isNotEmpty(menu.getUrl())
                && !"#".equals(menu.getUrl()))
        {
            path = menu.getUrl();
        }

        return new CitmsMenuVo(menu.getMenuId(), menu.getParentId(), menu.getMenuName(), path, menu.getIcon(),
                menu.getPerms(), type, menu.getOrderNum());
    }

    private int parseOrderNum(String orderNum)
    {
        if (StringUtils.isEmpty(orderNum))
        {
            return 0;
        }
        try
        {
            return Integer.parseInt(orderNum.trim());
        }
        catch (NumberFormatException e)
        {
            return 0;
        }
    }

    private int safeCompareId(Long a, Long b)
    {
        long la = a == null ? 0L : a.longValue();
        long lb = b == null ? 0L : b.longValue();
        return la < lb ? -1 : (la == lb ? 0 : 1);
    }
}
