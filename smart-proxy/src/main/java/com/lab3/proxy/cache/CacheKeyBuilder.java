package com.lab3.proxy.cache;

import jakarta.servlet.http.HttpServletRequest;

public class CacheKeyBuilder {

    /** Construiește cheia: "GET:/api/posts/123" sau "GET:/api/posts?userId=user1" */
    public static String build(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        String query = request.getQueryString();

        StringBuilder sb = new StringBuilder();
        sb.append(method).append(":").append(path);
        if (query != null && !query.isEmpty()) {
            sb.append("?").append(query);
        }
        return sb.toString();
    }

    /** Cheia pentru un anumit path (util la invalidare). */
    public static String forPath(String path) {
        return "GET:" + path;
    }
}