package com.web.automation.database.query;

import com.web.automation.core.config.Config;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.database.connection.DataSourceRegistry;

/**
 * How queries of the current run behave: whether a plain read retries an empty result, how long a required row is awaited,
 * the statement timeout and the pool limits.
 *
 * <p>Tenant/app runs read {@code framework.database.*} from configuration: plain reads run once, required rows are awaited
 * for {@code awaitRow.timeoutMs}. Runs that still use the deprecated {@code platform} parameter keep the original behaviour
 * (every read on the default database retries an empty result 4 times, 2.5 s apart) until they are migrated.</p>
 *
 * @param readAttempts    attempts of a plain read on the default database while its result is empty (1 = no retry)
 * @param awaitAttempts   attempts while waiting for a required row
 * @param intervalMs      pause between attempts
 * @param queryTimeoutSec statement timeout in seconds; 0 = none
 */
public record QueryPolicy(int readAttempts, int awaitAttempts, long intervalMs, int queryTimeoutSec,
                          DataSourceRegistry.PoolSettings pool) {

    /** Used only when no run is bound to the calling thread (a query outside any {@code <test>} block). */
    public static final QueryPolicy WITHOUT_RUN = new QueryPolicy(4, 4, 2_500, 0, new DataSourceRegistry.PoolSettings(4, 30_000));

    public QueryPolicy {
        if (readAttempts < 1 || awaitAttempts < 1) {
            throw new IllegalArgumentException("attempts must be at least 1");
        }
        if (intervalMs < 0 || queryTimeoutSec < 0) {
            throw new IllegalArgumentException("interval and timeout must not be negative");
        }
    }

    // The policy of the run bound to the calling thread; WITHOUT_RUN when no run is bound
    public static QueryPolicy current() {
        RunContext run = RunContextHolder.currentOrNull();
        if (run == null) {
            return WITHOUT_RUN;
        }
        return fromConfig(run.config());
    }

    // Reads framework.database.* (all keys are required; framework.yml supplies them)
    public static QueryPolicy fromConfig(Config config) {
        long timeoutMs = config.requireInt("framework.database.awaitRow.timeoutMs");
        long intervalMs = config.requireInt("framework.database.awaitRow.pollIntervalMs");
        if (intervalMs <= 0) {
            throw new IllegalArgumentException("framework.database.awaitRow.pollIntervalMs must be positive");
        }
        int awaitAttempts = (int) Math.max(1, (timeoutMs + intervalMs - 1) / intervalMs + 1);
        return new QueryPolicy(1, awaitAttempts, intervalMs, config.requireInt("framework.database.queryTimeoutSeconds"),
                new DataSourceRegistry.PoolSettings(config.requireInt("framework.database.pool.maxSize"),
                        config.requireInt("framework.database.pool.connectionTimeoutMs")));
    }
}
