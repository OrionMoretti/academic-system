package com.fdzcxy.jwc.system.dto;

import com.fdzcxy.jwc.common.api.PageQuery;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 系统管理 DTO 集合。使用嵌套类减少文件数量，Controller 引用 SystemDtos.XxxDTO。
 */
public final class SystemDtos {

    private SystemDtos() {
    }

    @Data
    public static class UserSaveDTO {
        @NotBlank(message = "登录名不能为空")
        @Size(min = 3, max = 50, message = "登录名长度 3-50")
        private String username;
        /** 新增时为空则使用默认密码 123456 */
        @Size(min = 6, max = 32, message = "密码长度 6-32")
        private String password;
        @NotBlank(message = "姓名不能为空")
        @Size(max = 50, message = "姓名过长")
        private String realName;
        @NotBlank(message = "用户类型不能为空")
        private String userType;
        private Long deptId;
        @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
        private String phone;
        @Email(message = "邮箱格式不正确")
        @Size(max = 100, message = "邮箱过长")
        private String email;
        private Integer gender;
        private Integer status;
        private String remark;
        private List<Long> roleIds;
    }

    @Data
    public static class RoleSaveDTO {
        @NotBlank(message = "角色编码不能为空")
        @Size(max = 50, message = "角色编码过长")
        private String roleCode;
        @NotBlank(message = "角色名称不能为空")
        @Size(max = 50, message = "角色名称过长")
        private String roleName;
        private String dataScope = "SELF";
        private Integer sortNo = 0;
        private Integer status = 1;
        private String remark;
        private List<Long> menuIds;
        private List<Long> deptIds;
    }

    @Data
    public static class MenuSaveDTO {
        private Long parentId = 0L;
        @NotBlank(message = "菜单名称不能为空")
        private String menuName;
        @NotBlank(message = "菜单类型不能为空")
        private String menuType;
        private String path;
        private String component;
        private String queryParam;
        private String perm;
        private String icon;
        private Integer sortNo = 0;
        private Integer visible = 1;
        private Integer keepAlive = 0;
        private Integer status = 1;
        private String remark;
    }

    @Data
    public static class DictTypeDTO {
        @NotBlank(message = "字典编码不能为空")
        @Size(max = 64, message = "字典编码过长")
        private String dictCode;
        @NotBlank(message = "字典名称不能为空")
        private String dictName;
        private Integer status = 1;
        private String remark;
    }

    @Data
    public static class DictDataDTO {
        private Long dictTypeId;
        @NotBlank(message = "字典标签不能为空")
        private String dictLabel;
        @NotBlank(message = "字典值不能为空")
        private String dictValue;
        private Integer dictSort = 0;
        private String cssClass;
        private Integer isDefault = 0;
        private Integer status = 1;
        private String remark;
    }

    @Data
    public static class RuleConfigUpdateDTO {
        @NotBlank(message = "参数值不能为空")
        private String configValue;
        @NotBlank(message = "修改原因不能为空")
        @Size(max = 500, message = "修改原因过长")
        private String changeReason;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class UserQuery extends PageQuery {
        private String keyword;
        private String userType;
        private Long deptId;
        private Integer status;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class RoleQuery extends PageQuery {
        private String keyword;
        private Integer status;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class LogQuery extends PageQuery {
        private String keyword;
        private Integer status;
        /** yyyy-MM-dd，可空 */
        private String startDate;
        private String endDate;
    }
}
