package com.lab3.proxy.cache;

public interface CacheService {
    byte[] get(String key);
    void put(String key, byte[] value, long ttlSeconds);
    void invalidate(String key);
    void invalidatePattern(String pattern);
    CacheStats getStats();
}