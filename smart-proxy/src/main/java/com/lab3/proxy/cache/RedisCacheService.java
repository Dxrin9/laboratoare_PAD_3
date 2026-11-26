package com.lab3.proxy.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisCacheService implements CacheService {

    private final RedisTemplate<String, byte[]> redisTemplate;

    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);

    @Override
    public byte[] get(String key) {
        try {
            byte[] value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                hits.incrementAndGet();
                log.debug("Cache HIT: {}", key);
            } else {
                misses.incrementAndGet();
                log.debug("Cache MISS: {}", key);
            }
            return value;
        } catch (Exception e) {
            log.warn("Redis GET failed for {}: {}", key, e.getMessage());
            misses.incrementAndGet();
            return null;
        }
    }

    @Override
    public void put(String key, byte[] value, long ttlSeconds) {
        try {
            redisTemplate.opsForValue().set(key, value, ttlSeconds, TimeUnit.SECONDS);
            log.debug("Cache SET: {} (ttl: {}s)", key, ttlSeconds);
        } catch (Exception e) {
            log.warn("Redis SET failed for {}: {}", key, e.getMessage());
        }
    }

    @Override
    public void invalidate(String key) {
        try {
            redisTemplate.delete(key);
            log.debug("Cache INVALIDATE: {}", key);
        } catch (Exception e) {
            log.warn("Redis DEL failed for {}: {}", key, e.getMessage());
        }
    }

    @Override
    public void invalidatePattern(String pattern) {
        try {
            var keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.debug("Cache INVALIDATE pattern: {} ({} keys)", pattern, keys.size());
            }
        } catch (Exception e) {
            log.warn("Redis DEL pattern failed for {}: {}", pattern, e.getMessage());
        }
    }

    @Override
    public CacheStats getStats() {
        long h = hits.get();
        long m = misses.get();
        long total = h + m;
        double ratio = total == 0 ? 0.0 : (double) h / total;
        return new CacheStats(h, m, ratio);
    }
}