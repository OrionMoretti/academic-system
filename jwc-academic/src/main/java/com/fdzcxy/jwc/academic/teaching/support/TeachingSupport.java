package com.fdzcxy.jwc.academic.teaching.support;

import com.fdzcxy.jwc.common.api.PageResult;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模块 3 的教学运行通用工具。
 *
 * <p>这里集中处理分页、周次位图、当前学期、类型转换等细节，避免各 Service 重复写。
 * 周次统一用 1..30 的布尔数组表示，比较两个教学安排是否重叠时只需按位与。</p>
 */
public final class TeachingSupport {

    private TeachingSupport() {
    }

    public static PageResult<Map<String, Object>> page(JdbcTemplate jdbc, String countSql, String dataSql,
                                                       List<Object> args, long pageNum, long pageSize) {
        long page = Math.max(1, pageNum);
        long size = Math.min(Math.max(1, pageSize), 100);
        Long total = jdbc.queryForObject(countSql, Long.class, args.toArray());
        /*
         * 注意：MySQL 8.3 驱动 + 新版 MySQL 服务端组合下，LIMIT ?, ? 的占位符绑定会
         * 静默返回 0 行（不报错），因此这里把已校验过的分页数字直接拼进 SQL。
         * size 与 offset 均为服务端计算的 long，不接受外部字符串，无注入风险。
         */
        long offset = (page - 1) * size;
        List<Map<String, Object>> rows = jdbc.queryForList(dataSql + " LIMIT " + size + " OFFSET " + offset, args.toArray());
        return PageResult.of(rows, total == null ? 0 : total, page, size);
    }

    public static Long currentTermId(JdbcTemplate jdbc) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM base_term WHERE deleted=0 AND is_current=1 ORDER BY id DESC LIMIT 1", Long.class);
        return ids.isEmpty() ? null : ids.get(0);
    }

    public static Map<String, Object> currentTerm(JdbcTemplate jdbc) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, term_code AS termCode, academic_year AS academicYear, term_no AS termNo, " +
                        "start_date AS startDate, end_date AS endDate, teaching_weeks AS teachingWeeks, is_current AS isCurrent " +
                        "FROM base_term WHERE deleted=0 AND is_current=1 ORDER BY id DESC LIMIT 1");
        return rows.isEmpty() ? null : rows.get(0);
    }

    public static int asInt(Object value, int defaultValue) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        String s = value.toString().trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static long asLong(Object value, long defaultValue) {
        Long parsed = asLong(value);
        return parsed == null ? defaultValue : parsed;
    }

    public static BigDecimal asDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal d) {
            return d;
        }
        if (value instanceof Number n) {
            return new BigDecimal(n.toString());
        }
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }

    public static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    /** 把 DB 的 snake_case 列名转成前端使用的 camelCase。 */
    public static Map<String, Object> camel(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : row.entrySet()) {
            result.put(toCamel(e.getKey()), e.getValue());
        }
        return result;
    }

    public static List<Map<String, Object>> camel(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            result.add(camel(row));
        }
        return result;
    }

    public static String toCamel(String name) {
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

    /**
     * 解析周模式为 1..30 的布尔数组。
     * ALL 全周；ODD 单周；EVEN 双周；其余按 "1-8,10-16" 解析。
     */
    public static boolean[] weeks(String pattern, int start, int end) {
        boolean[] result = new boolean[31];
        int s = Math.max(1, start);
        int e = Math.min(30, Math.max(s, end));
        String p = pattern == null || pattern.isBlank() ? "ALL" : pattern.trim().toUpperCase();
        try {
            if ("ALL".equals(p)) {
                for (int i = s; i <= e; i++) {
                    result[i] = true;
                }
            } else if ("ODD".equals(p)) {
                for (int i = s; i <= e; i++) {
                    if (i % 2 == 1) {
                        result[i] = true;
                    }
                }
            } else if ("EVEN".equals(p)) {
                for (int i = s; i <= e; i++) {
                    if (i % 2 == 0) {
                        result[i] = true;
                    }
                }
            } else {
                for (String part : p.split(",")) {
                    String[] range = part.trim().split("-");
                    int a = Integer.parseInt(range[0].trim());
                    int b = range.length > 1 ? Integer.parseInt(range[1].trim()) : a;
                    for (int i = Math.max(s, a); i <= Math.min(e, b); i++) {
                        result[i] = true;
                    }
                }
            }
        } catch (RuntimeException ex) {
            // 非法格式按全周处理，保存前由控制层格式校验兜底
            for (int i = s; i <= e; i++) {
                result[i] = true;
            }
        }
        return result;
    }

    public static boolean overlap(boolean[] a, boolean[] b) {
        for (int i = 1; i < Math.min(a.length, b.length); i++) {
            if (a[i] && b[i]) {
                return true;
            }
        }
        return false;
    }

    public static String weekText(boolean[] weeks) {
        StringBuilder sb = new StringBuilder();
        int i = 1;
        while (i < weeks.length) {
            if (!weeks[i]) {
                i++;
                continue;
            }
            int j = i;
            while (j + 1 < weeks.length && weeks[j + 1]) {
                j++;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(i == j ? String.valueOf(i) : i + "-" + j);
            i = j + 1;
        }
        return sb.toString();
    }

    /** 日期落在学期第几教学周；不在范围返回 0。 */
    public static int weekOf(java.sql.Date termStart, LocalDate date) {
        if (termStart == null || date == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(termStart.toLocalDate(), date);
        if (days < 0) {
            return 0;
        }
        return (int) (days / 7) + 1;
    }

    public static int weekOf(LocalDate termStart, LocalDate date) {
        if (termStart == null || date == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(termStart, date);
        return days < 0 ? 0 : (int) (days / 7) + 1;
    }

    public static int dayOfWeek(LocalDate date) {
        return date.getDayOfWeek().getValue();
    }

    public static LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate d) {
            return d;
        }
        if (value instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (value instanceof LocalDateTime d) {
            return d.toLocalDate();
        }
        return value == null ? null : LocalDate.parse(value.toString().substring(0, 10));
    }
}