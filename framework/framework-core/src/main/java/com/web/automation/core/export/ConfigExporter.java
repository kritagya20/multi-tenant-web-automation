package com.web.automation.core.export;

import com.web.automation.core.config.Config;
import com.web.automation.core.config.ConfigEnvironment;
import com.web.automation.core.config.ConfigLoader;
import com.web.automation.core.config.ConfigLocation;
import com.web.automation.core.config.ConfigValidator;
import com.web.automation.core.context.AppId;
import com.web.automation.core.context.EnvId;
import com.web.automation.core.context.RunIdentity;
import com.web.automation.core.context.RunMode;
import com.web.automation.core.context.RunRequirements;
import com.web.automation.core.context.TenantId;
import com.web.automation.database.DatabaseConfigCheck;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Writes the resolved configuration of one run (tenant, app, env, mode) to a JSON file for the load-test tools.
 * Loads and validates exactly like a test run (same layers, overrides, secrets and checks), so an export succeeds only
 * for a configuration a test could run with. Prints the file and key counts, never a value.
 *
 * <p>The file holds resolved secrets: the caller deletes it when the run ends. Run through Maven in the tenant module:
 * {@code mvn -pl tenants/<tenant> -am process-test-classes -Pexport-config -Dframework.skipTests -Dexport.app=<app> -Dexport.env=<env> -Dexport.mode=<ui|api>}.</p>
 */
public final class ConfigExporter {

    static final String USAGE = "ConfigExporter --tenant <t> --app <a> --env <e> --mode <ui|api> --out <file.json>";
    private static final List<String> ARGUMENTS = List.of("tenant", "app", "env", "mode", "out");

    private ConfigExporter() {
    }

    public static void main(String[] args) {
        Map<String, String> arguments = ExportFiles.arguments(args, ARGUMENTS, USAGE);
        Path out = Path.of(arguments.get("out"));
        Map<String, Object> document = export(arguments.get("tenant"), arguments.get("app"), arguments.get("env"),
                arguments.get("mode"), ConfigEnvironment.system());
        ExportFiles.write(out, document, true);
        @SuppressWarnings("unchecked")
        Map<String, Object> values = (Map<String, Object>) document.get("values");
        System.out.println("[export] Resolved config of " + ((Map<?, ?>) document.get("run")).get("key") + " written to "
                + out.toAbsolutePath() + " (" + values.size() + " keys, " + ((List<?>) document.get("sensitiveKeys")).size()
                + " sensitive). It contains secrets: delete it when the run ends.");
    }

    // Loads, validates and exports the configuration of one run
    public static Map<String, Object> export(String tenant, String app, String env, String mode, ConfigEnvironment environment) {
        RunIdentity run = new RunIdentity(TenantId.of(tenant), AppId.of(app), EnvId.of(env), RunMode.parse(mode));
        Config config = ConfigLoader.load(new ConfigLocation(run.tenant().value(), run.app().value(), run.env().value(), run.envVarPrefix()),
                environment);
        ConfigValidator.validate(config, RunRequirements.requiredConfigKeys(run.mode()), List.of(DatabaseConfigCheck::problems));
        return ConfigExport.of(config, run, Instant.now());
    }
}
