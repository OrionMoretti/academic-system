package com.fdzcxy.jwc.system.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统管理 VO 集合。实体不直接透出，敏感字段（password）不进入 VO。
 */
public final class SystemVos {

    private SystemVos() {
    }

    @Data
    public static class UserVO {
        private Long id;
        private String username;
        private String realName;
        private String userType;
        private Long deptId;
        private String deptName;
        private String phone;
        private String email;
        private Integer gender;
        private Integer status;
        private String remark;
        private List<Long> roleIds = new ArrayList<>();
        private List<String> roleNames = new ArrayList<>();
        private LocalDateTime createTime;
    }

    @Data
    public static class RoleVO {
        private Long id;
        private String roleCode;
        private String roleName;
        private String dataScope;
        private Integer isBuiltin;
        private Integer sortNo;
        private Integer status;
        private String remark;
        private List<Long> menuIds = new ArrayList<>();
        private List<Long> deptIds = new ArrayList<>();
        private LocalDateTime createTime;
    }

    @Data
    public static class MenuVO {
        private Long id;
        private Long parentId;
        private String menuName;
        private String menuType;
        private String path;
        private String component;
        private String queryParam;
        private String perm;
        private String icon;
        private Integer sortNo;
        private Integer visible;
        private Integer keepAlive;
        private Integer status;
        private String remark;
        private List<MenuVO> children = new ArrayList<>();
    }

    @Data
    public static class DictTypeVO {
        private Long id;
        private String dictCode;
        private String dictName;
        private Integer status;
        private String remark;
        private LocalDateTime createTime;
    }

    @Data
    public static class DictDataVO {
        private Long id;
        private Long dictTypeId;
        private String dictLabel;
        private String dictValue;
        private Integer dictSort;
        private String cssClass;
        private Integer isDefault;
        private Integer status;
        private String remark;
    }

    @Data
    public static class RuleConfigVO {
        private Long id;
        private String ruleGroup;
        private String configKey;
        private String configName;
        private String configValue;
        private String valueType;
        private String unit;
        private Long effectiveTermId;
        private LocalDate effectiveDate;
        private Integer version;
        private Integer editable;
        private Integer status;
        private String remark;
        private LocalDateTime updateTime;
    }

    @Data
    public static class RuleConfigLogVO {
        private Long id;
        private Long configId;
        private String configKey;
        private String oldValue;
        private String newValue;
        private String changeReason;
        private Long operatorId;
        private LocalDateTime operateTime;
    }

    @Data
    public static class OperLogVO {
        private Long id;
        private String title;
        private String businessType;
        private String method;
        private String requestMethod;
        private Long operUserId;
        private String operName;
        private String deptName;
        private String operUrl;
        private String operIp;
        private String operLocation;
        private String operParam;
        private String jsonResult;
        private Integer status;
        private String errorMsg;
        private Long costTime;
        private LocalDateTime operTime;
    }

    @Data
    public static class LoginLogVO {
        private Long id;
        private String username;
        private String ip;
        private String location;
        private String browser;
        private String os;
        private Integer status;
        private String msg;
        private LocalDateTime loginTime;
    }
}
