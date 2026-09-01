package com.ruoyi.citms.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * CITMS 当前登录用户信息（给前端 nav / 个人信息展示用）
 *
 * @author CITMS
 */
public class CitmsUserInfoVo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 登录名 */
    private String loginName;

    /** 用户昵称 */
    private String userName;

    /** 邮箱 */
    private String email;

    /** 手机号 */
    private String phonenumber;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 是否超级管理员 */
    private boolean admin;

    /** 角色列表 */
    private List<CitmsRoleVo> roles = new ArrayList<CitmsRoleVo>();

    /** 按钮级权限标识集合（如 citms:invest:report） */
    private List<String> permissions = new ArrayList<String>();

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }

    public String getLoginName()
    {
        return loginName;
    }

    public void setLoginName(String loginName)
    {
        this.loginName = loginName;
    }

    public String getUserName()
    {
        return userName;
    }

    public void setUserName(String userName)
    {
        this.userName = userName;
    }

    public String getEmail()
    {
        return email;
    }

    public void setEmail(String email)
    {
        this.email = email;
    }

    public String getPhonenumber()
    {
        return phonenumber;
    }

    public void setPhonenumber(String phonenumber)
    {
        this.phonenumber = phonenumber;
    }

    public Long getDeptId()
    {
        return deptId;
    }

    public void setDeptId(Long deptId)
    {
        this.deptId = deptId;
    }

    public String getDeptName()
    {
        return deptName;
    }

    public void setDeptName(String deptName)
    {
        this.deptName = deptName;
    }

    public boolean isAdmin()
    {
        return admin;
    }

    public void setAdmin(boolean admin)
    {
        this.admin = admin;
    }

    public List<CitmsRoleVo> getRoles()
    {
        return roles;
    }

    public void setRoles(List<CitmsRoleVo> roles)
    {
        this.roles = roles;
    }

    public List<String> getPermissions()
    {
        return permissions;
    }

    public void setPermissions(List<String> permissions)
    {
        this.permissions = permissions;
    }

    /**
     * 角色简要信息
     */
    public static class CitmsRoleVo implements Serializable
    {
        private static final long serialVersionUID = 1L;

        private Long roleId;

        private String roleName;

        private String roleKey;

        /** 数据范围（1全部 2自定义 3本部门 4本部门及以下 5仅本人） */
        private String dataScope;

        public Long getRoleId()
        {
            return roleId;
        }

        public void setRoleId(Long roleId)
        {
            this.roleId = roleId;
        }

        public String getRoleName()
        {
            return roleName;
        }

        public void setRoleName(String roleName)
        {
            this.roleName = roleName;
        }

        public String getRoleKey()
        {
            return roleKey;
        }

        public void setRoleKey(String roleKey)
        {
            this.roleKey = roleKey;
        }

        public String getDataScope()
        {
            return dataScope;
        }

        public void setDataScope(String dataScope)
        {
            this.dataScope = dataScope;
        }
    }
}
