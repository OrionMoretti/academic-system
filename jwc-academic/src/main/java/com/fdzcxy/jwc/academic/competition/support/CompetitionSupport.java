package com.fdzcxy.jwc.academic.competition.support;

import com.fdzcxy.jwc.common.api.ErrorCode;
import com.fdzcxy.jwc.common.exception.BizException;
import com.fdzcxy.jwc.common.api.PageResult;
import com.fdzcxy.jwc.framework.security.LoginUser;
import com.fdzcxy.jwc.framework.security.SecurityUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块 7 竞赛通用查询与类型转换。
 */
@Component
public class CompetitionSupport {

    private final JdbcTemplate jdbc;

    public CompetitionSupport(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public PageResult<Map<String, Object>> page(String countSql, String dataSql, List<Object> args,
                                                long pageNum, long pageSize) {
        long page = Math.max(1, pageNum);
        long size = Math.min(Math.max(1, pageSize), 100);
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        long offset = (page - 1) * size;
        List<Map<String, Object>> rows = jdbc.queryForList(
                dataSql + " LIMIT " + size + " OFFSET " + offset, args.toArray());
        return PageResult.of(rows, total == null ? 0 : total, page, size);
    }

    public Long currentTermId() {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM base_term WHERE deleted=0 AND is_current=1 ORDER BY id DESC LIMIT 1", Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public Long currentUserId() {
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user.getUserId();
    }

    public Long currentStudentId() {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM base_student WHERE deleted=0 AND user_id=? LIMIT 1",
                Long.class, currentUserId());
        if (ids.isEmpty()) {
            throw new BizException(ErrorCode.STUDENT_NOT_FOUND);
        }
        return ids.get(0);
    }

    public Long currentYear() {
        return (long) LocalDate.now().getYear();
    }

    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    public Map<String, Object> camel(Map<String, Object> row) {
        if (row == null) {
            return null;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            result.put(toCamel(e.getKey()), e.getValue());
        }
        return result;
    }

    public String toCamel(String name) {
        if (name == null || !name.contains("_")) {
            return name;
        }
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : name.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public long asLong(Object value, long defaultValue) {
        Long v = asLong(value);
        return v == null ? defaultValue : v;
    }

    public String str(Object value) {
        return value == null ? null : value.toString();
    }
}