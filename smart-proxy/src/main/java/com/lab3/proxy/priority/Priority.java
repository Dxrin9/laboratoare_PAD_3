package com.lab3.proxy.priority;

public enum Priority {
    HIGH(0),
    NORMAL(1),
    LOW(2);

    private final int level;

    Priority(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }

    public static Priority fromHeader(String header) {
        if (header == null) return NORMAL;
        return switch (header.toLowerCase()) {
            case "high", "critical", "urgent" -> HIGH;
            case "low", "background" -> LOW;
            default -> NORMAL;
        };
    }

    /** Prioritate după path (fallback dacă nu e header). */
    public static Priority fromPath(String path) {
        if (path.startsWith("/api/auth")) return HIGH;
        if (path.startsWith("/api/posts") && path.contains("/like")) return LOW;
        return NORMAL;
    }
}