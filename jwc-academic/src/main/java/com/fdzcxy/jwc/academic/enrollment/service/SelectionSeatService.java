package com.fdzcxy.jwc.academic.enrollment.service;

import com.fdzcxy.jwc.framework.security.RedisProperties;
import com.fdzcxy.jwc.framework.security.RedisTokenClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 选课余量 Redis 预扣服务（模块 4 技术亮点）。
 *
 * <p>核心思路：</p>
 * <ol>
 *   <li>选课静态校验全部通过后才操作 Redis，避免无效流量写缓存；</li>
 *   <li>每个“轮次 + 教学班”一个余量 key，Lua 脚本把 GET/DECR 做成原子操作；</li>
 *   <li>缓存未初始化返回 -1，由应用查 DB 计算余量后 SETEX 再重试；</li>
 *   <li>Redis 异常时降级为纯 DB 乐观锁，不阻断选课；</li>
 *   <li>DB 事务失败必须 INCRBY 补偿，定时对账任务兜底。</li>
 * </ol>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SelectionSeatService {

    private static final String SEAT_KEY = "jwc:enroll:seat:%s:%s";
    private static final String LOCK_KEY = "jwc:enroll:lock:%s:%s:%s";

    private static final String LUA_OCCUPY = """
            local left = tonumber(redis.call('GET', KEYS[1]) or '-1')
            if left < 0 then return -1 end
            if left < tonumber(ARGV[1]) then return 0 end
            redis.call('DECRBY', KEYS[1], ARGV[1])
            return 1
            """;

    private final RedisTokenClient redis;
    private final RedisProperties properties;

    /** 预扣结果。degraded=true 表示 Redis 不可用，已交给 DB 乐观锁兜底。 */
    public record SeatResult(boolean success, boolean degraded, int availableBefore) {
    }

    /**
     * 原子预扣 1 个座位。
     *
     * <p>available 由调用方根据 DB 计算（capacity - selected_count - reserved），
     * 仅在 Redis key 不存在时用于初始化。</p>
     */
    public SeatResult tryOccupy(Long roundId, Long classId, int available, int ttlSeconds) {
        if (!properties.isEnabled()) {
            return new SeatResult(true, true, available);
        }
        String key = seatKey(roundId, classId);
        try {
            for (int attempt = 0; attempt < 2; attempt++) {
                String result = redis.command("EVAL", LUA_OCCUPY, "1", key, "1");
                if ("1".equals(result)) {
                    return new SeatResult(true, false, available);
                }
                if ("0".equals(result)) {
                    return new SeatResult(false, false, 0);
                }
                // -1：key 未初始化，回源 DB 余量后初始化再重试一次
                redis.command("SETEX", key, String.valueOf(Math.max(ttlSeconds, 30)),
                        String.valueOf(Math.max(available, 0)));
            }
            return new SeatResult(false, false, available);
        } catch (Exception e) {
            log.warn("Redis 选课余量预扣失败，降级为 DB 乐观锁：{}", e.getMessage());
            return new SeatResult(true, true, available);
        }
    }

    /** DB 事务失败或退选释放时归还座位。失败只记日志，由对账任务修复。 */
    public void release(Long roundId, Long classId) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            redis.command("INCRBY", seatKey(roundId, classId), "1");
        } catch (Exception e) {
            log.warn("Redis 余量补偿失败 roundId={} classId={}: {}", roundId, classId, e.getMessage());
        }
    }

    /** 对账：以 DB 余量为准重置 Redis key。 */
    public void reset(Long roundId, Long classId, int available, int ttlSeconds) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            redis.command("SETEX", seatKey(roundId, classId), String.valueOf(Math.max(ttlSeconds, 30)),
                    String.valueOf(Math.max(available, 0)));
        } catch (Exception e) {
            log.warn("Redis 余量重置失败 roundId={} classId={}: {}", roundId, classId, e.getMessage());
        }
    }

    /** 幂等锁：防止同一学生同一轮次重复提交。返回 true 表示拿到锁。 */
    public boolean tryLock(Long roundId, Long classId, Long studentId) {
        if (!properties.isEnabled()) {
            return true;
        }
        String key = LOCK_KEY.formatted(roundId, classId, studentId);
        try {
            String r = redis.command("SET", key, "1", "NX", "EX", "10");
            return "OK".equalsIgnoreCase(r);
        } catch (Exception e) {
            return true;
        }
    }

    public void unlock(Long roundId, Long classId, Long studentId) {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            redis.command("DEL", LOCK_KEY.formatted(roundId, classId, studentId));
        } catch (Exception ignored) {
            // 锁 10 秒自动过期，无需强依赖删除
        }
    }

    private String seatKey(Long roundId, Long classId) {
        return SEAT_KEY.formatted(roundId, classId);
    }

    /** 供单元测试/对账任务使用：Redis 中当前余量，未初始化返回 -1。 */
    public int left(Long roundId, Long classId) {
        try {
            String v = redis.command("GET", seatKey(roundId, classId));
            return v == null ? -1 : new BigDecimal(v).intValue();
        } catch (Exception e) {
            return -1;
        }
    }

    /** 对账任务用：列出当前轮次所有 seat key 的剩余量。 */
    public Map<String, Integer> snapshot(List<Long> classIds, Long roundId) {
        return classIds.stream().collect(java.util.stream.Collectors.toMap(
                id -> String.valueOf(id), id -> left(roundId, id), (a, b) -> a));
    }
}