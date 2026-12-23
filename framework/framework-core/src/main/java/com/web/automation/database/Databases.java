package com.web.automation.database;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.config.ConfigLoader;
import com.web.automation.core.config.ConfigLocation;
import com.web.automation.core.context.AppId;
import com.web.automation.core.context.EnvId;
import com.web.automation.core.context.RunContext;
import com.web.automation.core.context.RunContextHolder;
import com.web.automation.core.context.RunIdentity;
import com.web.automation.core.context.RunMode;
import com.web.automation.core.context.TenantId;
import com.web.automation.database.connection.DbTarget;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entry point to the databases a run is configured with ({@code databases.<name>.*}).
 *
 * <pre>
 * Databases.defaultTarget()                      // databases.default of the current run
 * Databases.get("reporting")                     // another database of the current run
 * Databases.get("acme", "admin", "uat", "main") // a database of another tenant/app/env (its config must be on the classpath)
 * </pre>
 */
public final class Databases {

    private static final Map<String, Config> OTHER_CONFIGS = new ConcurrentHashMap<>();

    private Databases() {
    }

    // The default database of the run bound to the calling thread
    public static DbTarget defaultTarget() {
        RunContext run = RunContextHolder.current();
        return DbTarget.fromSpec(run.config().database(run.config().defaultDatabaseName()));
    }

    // A named database of the run bound to the calling thread
    public static DbTarget get(String name) {
        return DbTarget.fromSpec(RunContextHolder.current().config().database(name));
    }

    // A named database of any tenant, app and environment whose configuration is on the classpath
    public static DbTarget get(String tenant, String app, String env, String name) {
        RunIdentity identity = new RunIdentity(TenantId.of(tenant), AppId.of(app), EnvId.of(env), RunMode.API);
        RunContext run = RunContextHolder.currentOrNull();
        if (run != null && sameTarget(run.identity(), identity)) {
            return DbTarget.fromSpec(run.config().database(name));
        }
        Config config = OTHER_CONFIGS.computeIfAbsent(identity.key(), key -> ConfigLoader.load(
                new ConfigLocation(identity.tenant().value(), identity.app().value(), identity.env().value(), identity.envVarPrefix()),
                ConfigEnvironment.system()));
        return DbTarget.fromSpec(config.database(name));
    }

    private static boolean sameTarget(RunIdentity a, RunIdentity b) {
        return a.tenant().equals(b.tenant()) && a.app().equals(b.app()) && a.env().equals(b.env());
    }
}
