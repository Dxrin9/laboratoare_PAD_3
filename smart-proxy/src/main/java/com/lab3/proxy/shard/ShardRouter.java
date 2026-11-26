package com.lab3.proxy.shard;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ShardRouter {

    private static final int SHARD_COUNT = 3;

    public int getShardIndex(String userId) {
        if (userId == null || userId.isEmpty()) {
            return (int) (System.nanoTime() % SHARD_COUNT);
        }
        return Math.abs(userId.hashCode()) % SHARD_COUNT;
    }

    public String getBlocIdForUser(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;  // fallback: broadcast
        }
        int bloc = Math.abs(userId.hashCode()) % 3;
        return "bloc-" + (bloc + 1);  // bloc-1, bloc-2, bloc-3
    }

    public String extractUserId(String body, String queryString) {
        if (queryString != null) {
            for (String param : queryString.split("&")) {
                if (param.startsWith("userId=")) {
                    return param.substring("userId=".length());
                }
            }
        }
        if (body != null && body.contains("\"userId\"")) {
            int start = body.indexOf("\"userId\"");
            int colon = body.indexOf(":", start);
            int quote1 = body.indexOf("\"", colon);
            int quote2 = body.indexOf("\"", quote1 + 1);
            if (quote1 > 0 && quote2 > quote1) {
                return body.substring(quote1 + 1, quote2);
            }
        }
        return null;
    }
}