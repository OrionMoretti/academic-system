package com.fdzcxy.jwc.academic.portal.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * MyBatis 返回 Map 时的取值与脱敏工具。
 * 所有数值统一转 BigDecimal，避免 double 精度问题。
 */
public final class PortalValueUtils {

    private PortalValueUtils() {
    }

    public static String str(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public static Long longVal(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }

    public static Integer intVal(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.valueOf(String.valueOf(value));
    }

    public static BigDecimal dec(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            // 用字符串构造 BigDecimal，避免 doubleValue() 引入二进制浮点误差。
            return new BigDecimal(number.toString());
        }
        return new BigDecimal(String.valueOf(value));
    }

    public static boolean bool(Map<String, Object> row, String key) {
        Object value = row == null ? null : row.get(key);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        return Boolean.parseBoolean(String.valueOf(value));
    }

    public static BigDecimal scale(BigDecimal value, int scale) {
        return value == null ? null : value.setScale(scale, RoundingMode.HALF_UP);
    }

    public static BigDecimal rate(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }

    /** 身份证：保留前 4 后 4。 */
    public static String maskIdCard(String value) {
        return mask(value, 4, 4);
    }

    /** 手机号：保留前 3 后 4。 */
    public static String maskPhone(String value) {
        return mask(value, 3, 4);
    }

    /** 银行卡：保留前 4 后 4。 */
    public static String maskBankAccount(String value) {
        return mask(value, 4, 4);
    }

    private static String mask(String value, int prefix, int suffix) {
        if (value == null || value.isBlank()) {
            return value;
        }
        if (value.length() <= prefix + suffix) {
            return "*".repeat(value.length());
        }
        return value.substring(0, prefix)
                + "*".repeat(value.length() - prefix - suffix)
                + value.substring(value.length() - suffix);
    }
}