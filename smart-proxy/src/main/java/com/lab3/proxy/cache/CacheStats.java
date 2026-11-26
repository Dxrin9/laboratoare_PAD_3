package com.lab3.proxy.cache;

public record CacheStats(long hits, long misses, double hitRatio) {
}