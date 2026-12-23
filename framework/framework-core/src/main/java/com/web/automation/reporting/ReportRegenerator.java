package com.web.automation.reporting;

import com.web.automation.reporting.analytics.InsightsGenerator;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Rebuilds {@code insights.html} from a report folder's surviving {@code runJson/} directory.
 *
 * <p>When a run is killed hard (SIGKILL / "End task" / power loss) the JVM shutdown hook never runs, so the rendered
 * reports are not produced — but the run JSON is written atomically after every test and on a timer, so the data is
 * intact. This entry point re-renders the dashboard from that JSON without re-running any test.</p>
 *
 * <p>Run it with the exec plugin (classpath already set up by Maven):</p>
 * <pre>
 *   mvn -q -pl framework/framework-core exec:java \
 *       "-Dexec.mainClass=com.web.automation.reporting.ReportRegenerator" \
 *       "-Dexec.args=&lt;reportFolder&gt; [&lt;reportFolder&gt; ...]"
 * </pre>
 *
 * <p>{@code <reportFolder>} is a folder that contains a {@code runJson/} directory, e.g.
 * {@code tenants/acme/ExtentReports/acme-shop/2026-12-15__14-32-46}.</p>
 *
 * <p>Only {@code insights.html} is rebuilt (it reads the JSON directly). The Extent HTML and the Excel workbook are
 * built from the live in-memory run and cannot be reconstructed after the process is gone; the run JSON remains the
 * source of truth for everything.</p>
 */
public final class ReportRegenerator {

    private ReportRegenerator() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.err.println("Usage: ReportRegenerator <reportFolder> [<reportFolder> ...]");
            System.err.println("  <reportFolder> is a folder containing a runJson/ directory.");
            System.exit(2);
        }

        int regenerated = 0;
        int failed = 0;
        for (String arg : args) {
            Path base = Paths.get(arg);
            Path runJson = base.resolve("runJson");
            if (!Files.isDirectory(runJson)) {
                System.err.println("[skip] no runJson/ directory under: " + base.toAbsolutePath());
                failed++;
                continue;
            }
            try {
                InsightsGenerator.generateInsights(base);
                Path out = base.resolve("insights.html");
                if (Files.exists(out)) {
                    System.out.println("[ok] insights.html regenerated: " + out.toAbsolutePath());
                    regenerated++;
                } else {
                    System.err.println("[fail] insights.html was not produced for: " + base.toAbsolutePath());
                    failed++;
                }
            } catch (RuntimeException e) {
                System.err.println("[fail] " + base.toAbsolutePath() + " - " + e.getMessage());
                failed++;
            }
        }

        System.out.println("Regenerated " + regenerated + " report(s); " + failed + " failed.");
        System.exit(failed == 0 ? 0 : 1);
    }
}
