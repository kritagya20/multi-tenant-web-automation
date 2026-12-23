package com.web.automation.api.endpoint;

/** Expected rate limit of an endpoint: at most {@code maxRequests} within {@code windowSeconds}. */
public enum RateLimitProfile {

    LOW(20, 60),
    MEDIUM(100, 60),
    HIGH(500, 60);

    private final int maxRequests;
    private final int windowSeconds;

    RateLimitProfile(int maxRequests, int windowSeconds) {
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
    }

    public int maxRequests() {
        return maxRequests;
    }

    public int windowSeconds() {
        return windowSeconds;
    }
}
