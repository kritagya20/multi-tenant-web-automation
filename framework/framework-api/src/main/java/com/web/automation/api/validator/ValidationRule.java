package com.web.automation.api.validator;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Generic expectations on a response: allowed and disallowed status codes, text that must or must not appear, and
 * response-time limits. Immutable; build with {@link #builder()}. Checked by {@link ApiValidator}.
 */
public final class ValidationRule {

    private final Set<Integer> allowedStatusCodes;
    private final Set<Integer> disallowedStatusCodes;
    private final Set<String> requiredTexts;
    private final Set<String> forbiddenTexts;
    private final Long maxResponseTimeMs;
    private final Long minResponseTimeMs;

    private ValidationRule(Builder builder) {
        this.allowedStatusCodes = Set.copyOf(builder.allowedStatusCodes);
        this.disallowedStatusCodes = Set.copyOf(builder.disallowedStatusCodes);
        this.requiredTexts = Set.copyOf(builder.requiredTexts);
        this.forbiddenTexts = Set.copyOf(builder.forbiddenTexts);
        this.maxResponseTimeMs = builder.maxResponseTimeMs;
        this.minResponseTimeMs = builder.minResponseTimeMs;
    }

    public static Builder builder() {
        return new Builder();
    }

    // Empty means any status is allowed
    public Set<Integer> allowedStatusCodes() {
        return allowedStatusCodes;
    }

    public Set<Integer> disallowedStatusCodes() {
        return disallowedStatusCodes;
    }

    public Set<String> requiredTexts() {
        return requiredTexts;
    }

    // Compared ignoring case: a leak such as "PostgreSQL" must be found whatever its spelling
    public Set<String> forbiddenTexts() {
        return forbiddenTexts;
    }

    public Long maxResponseTimeMs() {
        return maxResponseTimeMs;
    }

    public Long minResponseTimeMs() {
        return minResponseTimeMs;
    }

    public static final class Builder {

        private final Set<Integer> allowedStatusCodes = new LinkedHashSet<>();
        private final Set<Integer> disallowedStatusCodes = new LinkedHashSet<>();
        private final Set<String> requiredTexts = new LinkedHashSet<>();
        private final Set<String> forbiddenTexts = new LinkedHashSet<>();
        private Long maxResponseTimeMs;
        private Long minResponseTimeMs;

        private Builder() {
        }

        public Builder allowedStatusCodes(Integer... codes) {
            allowedStatusCodes.addAll(Arrays.asList(codes));
            return this;
        }

        public Builder disallowedStatusCodes(Integer... codes) {
            disallowedStatusCodes.addAll(Arrays.asList(codes));
            return this;
        }

        public Builder requiredTexts(String... texts) {
            requiredTexts.addAll(Arrays.asList(texts));
            return this;
        }

        public Builder forbiddenTexts(String... texts) {
            forbiddenTexts.addAll(Arrays.asList(texts));
            return this;
        }

        public Builder maxResponseTime(long milliseconds) {
            this.maxResponseTimeMs = milliseconds;
            return this;
        }

        public Builder minResponseTime(long milliseconds) {
            this.minResponseTimeMs = milliseconds;
            return this;
        }

        public ValidationRule build() {
            Set<Integer> both = new LinkedHashSet<>(allowedStatusCodes);
            both.retainAll(disallowedStatusCodes);
            if (!both.isEmpty()) {
                throw new IllegalStateException("Status codes " + both + " are both allowed and disallowed");
            }
            if (maxResponseTimeMs != null && minResponseTimeMs != null && minResponseTimeMs > maxResponseTimeMs) {
                throw new IllegalStateException("Minimum response time " + minResponseTimeMs + " ms exceeds maximum " + maxResponseTimeMs + " ms");
            }
            return new ValidationRule(this);
        }
    }
}
