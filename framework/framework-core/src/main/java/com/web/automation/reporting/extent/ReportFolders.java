package com.web.automation.reporting.extent;

import com.web.automation.core.context.RunIdentity;
import com.web.automation.core.context.RunParameters;
import org.testng.ISuite;
import org.testng.xml.XmlTest;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Names the report folder of a suite after what it tests: {@code ExtentReports/<tenant>-<app>/<timestamp>/}. A suite whose
 * blocks cover several apps of one tenant goes to {@code <tenant>-mixed}, several tenants to {@code mixed}; when no block
 * has valid run parameters (its setup will report why) the folder is {@code unknown}.
 */
public final class ReportFolders {

    private ReportFolders() {
    }

    public static String forSuite(ISuite suite) {
        Set<String> tenants = new TreeSet<>();
        Set<String> tenantApps = new TreeSet<>();
        for (XmlTest block : suite.getXmlSuite().getTests()) {
            identity(block.getAllParameters(), System::getProperty).ifPresent(identity -> {
                tenants.add(identity.tenant().value());
                tenantApps.add(identity.tenant().value() + "-" + identity.app().value());
            });
        }
        return name(tenants, tenantApps);
    }

    static String name(Set<String> tenants, Set<String> tenantApps) {
        if (tenantApps.size() == 1) {
            return tenantApps.iterator().next();
        }
        if (tenants.size() == 1) {
            return tenants.iterator().next() + "-mixed";
        }
        return tenants.isEmpty() ? "unknown" : "mixed";
    }

    private static Optional<RunIdentity> identity(Map<String, String> parameters, Function<String, String> systemProperty) {
        try {
            return Optional.of(RunParameters.resolve(systemProperty, parameters).identity());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}