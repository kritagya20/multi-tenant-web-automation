package com.web.automation.reporting.analytics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.web.automation.utils.logger.HtmlEscaper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.DecimalFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

// Generates the insights.html dashboard: light/dark theme, Inter + JetBrains Mono typography, Chart.js analytics, a
// single-pane scenario drilldown (log-line steps with level tags + stack traces), and a filterable API Health view.
public class InsightsGenerator {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
    private static final String UNCATEGORIZED = "Uncategorized";
    private static final DecimalFormat DUR_FMT = new DecimalFormat("#0.00");
    // Log-line timestamp for steps, rendered in the machine's local zone so it lines up with the log4j console output.
    private static final DateTimeFormatter STEP_TS_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    public static void generateInsights(Path reportBaseDir) {
        try {
            Path runJsonDir = reportBaseDir.resolve("runJson");
            if (!Files.exists(runJsonDir) || !Files.isDirectory(runJsonDir)) return;

            List<Path> jsonFiles;
            try (Stream<Path> s = Files.list(runJsonDir)) {
                jsonFiles = s.filter(p -> p.toString().endsWith(".json")).sorted().collect(Collectors.toList());
            }
            if (jsonFiles.isEmpty()) return;

            int totalPassed = 0, totalFailed = 0, totalSkipped = 0, totalFlaky = 0;
            long totalDurationMs = 0;
            boolean isHalted = false;

            Map<String, int[]> moduleMap = new HashMap<>();
            Map<String, int[]> typeMap = new HashMap<>();
            Map<String, int[]> severityMap = new HashMap<>();
            Map<String, int[]> categoryMap = new HashMap<>();
            Map<String, Long> testDurationsMs = new LinkedHashMap<>();
            Map<String, String> testStatusByName = new LinkedHashMap<>();
            Map<String, Integer> failureTypeCount = new LinkedHashMap<>();

            Map<String, List<String[]>> failureRootCauseMap = new LinkedHashMap<>();
            // Tests that never started because their setup failed (SKIPPED_SETUP_FAILURE), grouped by cause
            Map<String, SetupProblem> setupProblems = new LinkedHashMap<>();
            List<String[]> capturedApiRows = new ArrayList<>();
            // Full per-test nodes (executed only) for the single-pane "Scenarios" drilldown
            List<JsonNode> scenarioNodes = new ArrayList<>();

            String activeEnv = "NA";
            String activePlatform = "NA";
            String activeBrowser = "NA";
            String activeNetwork = "NA";
            String activeSuite = "REGRESSION";
            String activeMode = "NA";

            RunCoverage coverage = new RunCoverage();

            for (Path jf : jsonFiles) {
                try (InputStream in = Files.newInputStream(jf)) {
                    JsonNode root = MAPPER.readTree(in);

                    String runStatus = root.path("status").asText("");
                    if ("HALTED".equalsIgnoreCase(runStatus) || "ABORTED".equalsIgnoreCase(runStatus)) {
                        isHalted = true;
                    }

                    JsonNode envNode = root.path("environment");
                    if (envNode.has("env") && !envNode.path("env").asText("").isBlank()) activeEnv = envNode.path("env").asText().toUpperCase();
                    if (envNode.has("browser") && !envNode.path("browser").asText("").isBlank()) activeBrowser = envNode.path("browser").asText().toUpperCase();
                    if (envNode.has("platform") && !envNode.path("platform").asText("").isBlank()) activePlatform = envNode.path("platform").asText().toUpperCase();
                    if (envNode.has("network") && !envNode.path("network").asText("").isBlank()) activeNetwork = envNode.path("network").asText().toUpperCase();
                    if (envNode.has("suite") && !envNode.path("suite").asText("").isBlank()) activeSuite = envNode.path("suite").asText().toUpperCase();
                    if (envNode.has("mode") && !envNode.path("mode").asText("").isBlank()) activeMode = envNode.path("mode").asText().toUpperCase();

                    JsonNode summary = root.path("summary");
                    totalPassed += summary.path("passed").asInt(0);
                    totalFailed += summary.path("failed").asInt(0);
                    totalSkipped += summary.path("skipped").asInt(0);
                    totalFlaky += summary.path("flaky").asInt(0);
                    totalDurationMs += summary.path("durationMs").asLong(0);

                    for (JsonNode test : root.path("tests")) {
                        String status = Optional.ofNullable(test.path("status").asText(null))
                                .orElse("UNKNOWN").toUpperCase();

                        List<String> exclusionReasons = new ArrayList<>();
                        test.path("exclusionReasons").forEach(r -> exclusionReasons.add(r.asText("")));
                        coverage.add(test.path("name").asText("unknown"), status, exclusionReasons);

                        if ("EXCLUDED".equals(status)) continue;

                        scenarioNodes.add(test);

                        if ("FAILED".equals(status)) {
                            String failureType = normalize(test.path("failureType").asText(null));
                            failureTypeCount.merge(failureType, 1, Integer::sum);

                            String testName = test.path("name").asText("unknown");
                            String failureMsg = formatLogOrErrorMessage(test.path("failureMessage").asText(""));
                            failureRootCauseMap
                                    .computeIfAbsent(failureType, k -> new ArrayList<>())
                                    .add(new String[]{testName, failureMsg});
                        } else if ("SKIPPED".equals(status) && "SKIPPED_SETUP_FAILURE".equals(test.path("failureType").asText(""))) {
                            String cause = formatLogOrErrorMessage(test.path("failureMessage").asText(""));
                            if (!cause.isBlank()) {
                                setupProblems.computeIfAbsent(setupCauseKey(cause), k -> new SetupProblem(cause, new ArrayList<>()))
                                        .tests().add(test.path("name").asText("unknown"));
                            }
                        }

                        for (JsonNode api : test.path("apiCalls")) {
                            String browser = api.path("browser").asText("Browser");
                            String url = api.path("url").asText("");
                            String statusCode = String.valueOf(api.path("statusCode").asInt(200));
                            String responseTime = String.format("%.2f", api.path("durationMs").asDouble(0.0));
                            // Store the RAW response body in row[4] — formatting is done at display time
                            String rawResponseBody = api.path("responseMessage").asText("");
                            String type = api.path("type").asText("XHR");
                            String correlationId = api.path("correlationId").asText("-");
                            // Fallback: the backend returns correlation_id in the response BODY, so recover it
                            // from the raw body if the captured field is empty (keeps older snapshots working too).
                            if (correlationId == null || correlationId.isBlank() || "-".equals(correlationId)) {
                                correlationId = extractCorrelationId(rawResponseBody);
                            }

                            if (!url.isBlank()) {
                                // row: [0]=browser, [1]=url, [2]=statusCode, [3]=responseTime, [4]=rawBody, [5]=type,
                                // [6]=correlationId, [7]=method, [8]=testName, [9]=testStatus
                                capturedApiRows.add(new String[]{browser, url, statusCode, responseTime, rawResponseBody, type, correlationId,
                                        api.path("method").asText(""), test.path("name").asText("unknown"), status});
                            }
                        }

                        String module = normalize(test.path("module").asText(null));
                        String type = normalize(test.path("type").asText(null));
                        String severity = normalize(test.path("severity").asText(null));
                        String category = normalize(test.path("category").asText(null));
                        String name = Optional.ofNullable(test.path("name").asText(null))
                                .orElse(test.path("testId").asText("unknown"));

                        long dur = test.path("durationMs").asLong(0);
                        testDurationsMs.put(name, dur);
                        testStatusByName.put(name, status);

                        updateCountMap(moduleMap, module, status);
                        updateCountMap(typeMap, type, status);
                        updateCountMap(severityMap, severity, status);
                        updateCountMap(categoryMap, category, status);
                    }
                } catch (Exception ex) {
                    System.err.println("Failed reading: " + jf.getFileName());
                }
            }

            int totalTests = totalPassed + totalFailed + totalSkipped;
            double passRate = totalTests > 0 ? (totalPassed * 100.0 / totalTests) : 0;
            String durationStr = humanDuration(totalDurationMs);

            String verdictClass;
            if (isHalted) verdictClass = "warn";
            else if (totalFailed > 0) verdictClass = "err";
            else if (!setupProblems.isEmpty()) verdictClass = "warn";
            else verdictClass = "ok";
            String headline = buildHeadline(totalTests, totalPassed, totalFailed, totalSkipped, totalFlaky);

            String pieLabelsJson = scriptJson(Arrays.asList("Passed", "Failed", "Skipped"));
            String pieDataJson = scriptJson(Arrays.asList(totalPassed, totalFailed, totalSkipped));

            CategoryData moduleData = buildCategoryData(moduleMap);
            CategoryData typeData = buildCategoryData(typeMap);
            CategoryData severityData = buildCategoryData(severityMap);
            CategoryData categoryData = buildCategoryData(categoryMap);

            List<String> durationNames = new ArrayList<>(testDurationsMs.keySet());
            List<Double> durationSeconds = durationNames.stream()
                    .map(n -> testDurationsMs.getOrDefault(n, 0L) / 1000.0)
                    .map(d -> Double.valueOf(DUR_FMT.format(d)))
                    .collect(Collectors.toList());
            List<String> durationStatuses = durationNames.stream()
                    .map(n -> testStatusByName.getOrDefault(n, "UNKNOWN"))
                    .collect(Collectors.toList());

            List<String> failureLabels = new ArrayList<>(failureTypeCount.keySet());
            List<Integer> failureValues = failureLabels.stream().map(failureTypeCount::get).collect(Collectors.toList());

            String apiTableHtml = buildApiHealthHtml(capturedApiRows);
            String failureRootCauseHtml = buildFailureRootCauseHtml(failureRootCauseMap);
            String setupProblemsHtml = buildSetupProblemsHtml(setupProblems);
            String scenariosHtml = buildScenariosHtml(scenarioNodes);

            String envVal = activeEnv;
            String platformVal = activePlatform;
            String browserVal = activeBrowser;
            String networkVal = activeNetwork;
            String suiteVal = activeSuite;

            StringBuilder tagsHtml = new StringBuilder();
            tagsHtml.append("<span class=\"badge badge-live\">ENV: ").append(HtmlEscaper.escape(envVal)).append("</span>");
            tagsHtml.append("<span class=\"badge\">TENANT-APP: ").append(HtmlEscaper.escape(platformVal)).append("</span>");
            tagsHtml.append("<span class=\"badge\">MODE: ").append(HtmlEscaper.escape(activeMode)).append("</span>");
            tagsHtml.append("<span class=\"badge\">BROWSER: ").append(HtmlEscaper.escape(browserVal)).append("</span>");
            tagsHtml.append("<span class=\"badge\">NETWORK: ").append(HtmlEscaper.escape(networkVal)).append("</span>");
            tagsHtml.append("<span class=\"badge\">SUITE: ").append(HtmlEscaper.escape(suiteVal)).append("</span>");

            String haltedBannerHtml = isHalted ? """
                <div style='background:var(--err-bg);border:1px solid var(--accent-ruby);border-radius:12px;padding:16px 20px;margin-bottom:24px;display:flex;align-items:center;gap:14px;box-shadow:var(--shadow);'>
                  <div>
                    <div style='font-size:14px;font-weight:800;color:var(--accent-ruby);text-transform:uppercase;letter-spacing:0.5px;'>Suite Execution Halted Prematurely</div>
                    <div style='font-size:12px;color:var(--text-secondary);margin-top:2px;'>The test suite execution was interrupted or stopped before completion. Partial execution metrics and logs captured up to the halt point are displayed below.</div>
                  </div>
                </div>
                """ : "";

            String html = HTML_TEMPLATE
                    .replace("__HALTED_BANNER_HTML__", haltedBannerHtml + setupProblemsHtml + coverage.bannerHtml())
                    .replace("__TAGS_HTML__", tagsHtml.toString())
                    .replace("__TOTAL_TESTS__", String.valueOf(totalTests))
                    .replace("__TOTAL_PASSED__", String.valueOf(totalPassed))
                    .replace("__TOTAL_FAILED__", String.valueOf(totalFailed))
                    .replace("__TOTAL_SKIPPED__", String.valueOf(totalSkipped))
                    .replace("__TOTAL_FLAKY__", String.valueOf(totalFlaky))
                    .replace("__PASS_RATE__", DUR_FMT.format(passRate))
                    .replace("__DURATION__", durationStr)
                    .replace("__API_HEALTH_HTML__", apiTableHtml)
                    .replace("__FAILURE_ROOT_CAUSE_HTML__", failureRootCauseHtml)
                    .replace("__PIE_LABELS__", pieLabelsJson)
                    .replace("__PIE_DATA__", pieDataJson)
                    .replace("__TOTAL_TESTS__", String.valueOf(totalTests))
                    .replace("__TOTAL_PASSED__", String.valueOf(totalPassed))
                    .replace("__TOTAL_FAILED__", String.valueOf(totalFailed))
                    .replace("__TOTAL_SKIPPED__", String.valueOf(totalSkipped))
                    .replace("__TOTAL_FLAKY__", String.valueOf(totalFlaky))
                    .replace("__PASS_RATE__", DUR_FMT.format(passRate))
                    .replace("__DURATION__", durationStr)
                    .replace("__API_HEALTH_HTML__", apiTableHtml)
                    .replace("__FAILURE_ROOT_CAUSE_HTML__", failureRootCauseHtml)
                    .replace("__PIE_LABELS__", pieLabelsJson)
                    .replace("__PIE_DATA__", pieDataJson)
                    .replace("__MODULE_LABELS__", scriptJson(moduleData.labels))
                    .replace("__MODULE_PASSED__", scriptJson(moduleData.passed))
                    .replace("__MODULE_FAILED__", scriptJson(moduleData.failed))
                    .replace("__MODULE_SKIPPED__", scriptJson(moduleData.skipped))
                    .replace("__TYPE_LABELS__", scriptJson(typeData.labels))
                    .replace("__TYPE_PASSED__", scriptJson(typeData.passed))
                    .replace("__TYPE_FAILED__", scriptJson(typeData.failed))
                    .replace("__TYPE_SKIPPED__", scriptJson(typeData.skipped))
                    .replace("__SEVERITY_LABELS__", scriptJson(severityData.labels))
                    .replace("__SEVERITY_PASSED__", scriptJson(severityData.passed))
                    .replace("__SEVERITY_FAILED__", scriptJson(severityData.failed))
                    .replace("__SEVERITY_SKIPPED__", scriptJson(severityData.skipped))
                    .replace("__CATEGORY_LABELS__", scriptJson(categoryData.labels))
                    .replace("__CATEGORY_PASSED__", scriptJson(categoryData.passed))
                    .replace("__CATEGORY_FAILED__", scriptJson(categoryData.failed))
                    .replace("__CATEGORY_SKIPPED__", scriptJson(categoryData.skipped))
                    .replace("__DURATION_NAMES__", scriptJson(durationNames))
                    .replace("__DURATION_VALUES__", scriptJson(durationSeconds))
                    .replace("__DURATION_STATUS__", scriptJson(durationStatuses))
                    .replace("__FAILURE_LABELS__", scriptJson(failureLabels))
                    .replace("__FAILURE_VALUES__", scriptJson(failureValues))
                    .replace("__VERDICT_CLASS__", verdictClass)
                    .replace("__HEADLINE__", HtmlEscaper.escape(headline))
                    .replace("__SCENARIOS_HTML__", scenariosHtml);

            Files.write(reportBaseDir.resolve("insights.html"),
                    html.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String buildApiHealthHtml(List<String[]> apiRows) {
        if (apiRows.isEmpty()) {
            return "<div style='color:var(--text-secondary);font-size:13px;padding:16px;text-align:center;'>No API calls captured during execution.</div>";
        }

        int totalCalls = apiRows.size();
        int errorCalls = 0;
        for (String[] row : apiRows) {
            if (isApiErrorRow(row)) errorCalls++;
        }

        int slowThresholdMs = SlowApiThreshold.ms();

        double apiHealthScore = totalCalls > 0 ? ((totalCalls - errorCalls) * 100.0 / totalCalls) : 100;
        double[] times = apiRows.stream().mapToDouble(r -> Double.parseDouble(r[3])).sorted().toArray();
        double avgMs = Arrays.stream(times).average().orElse(0);
        double p95Ms = times.length == 0 ? 0 : times[Math.max(0, (int) Math.ceil(0.95 * times.length) - 1)];
        long restCalls = apiRows.stream().filter(r -> "REST".equalsIgnoreCase(r[5])).count();
        long slowCount = apiRows.stream().filter(r -> Double.parseDouble(r[3]) >= slowThresholdMs).count();

        StringBuilder sb = new StringBuilder();
        String healthChip = apiHealthScore >= 95 ? "ok" : apiHealthScore >= 80 ? "warn" : "err";
        DecimalFormat ms1 = new DecimalFormat("#0.0");

        // Health banner: prominent score + aligned stat items
        sb.append("<div class='api-health'>");
        sb.append("<div class='api-score ").append(healthChip).append("'><div class='api-score-val'>").append(ms1.format(apiHealthScore)).append("%</div><div class='api-score-lbl'>API Health</div></div>");
        sb.append("<div class='api-stats'>");
        sb.append(apiStat("Total calls", String.valueOf(totalCalls)));
        sb.append(apiStat("Browser", String.valueOf(totalCalls - restCalls)));
        sb.append(apiStat("REST", String.valueOf(restCalls)));
        sb.append(apiStat("Errors", String.valueOf(errorCalls)));
        sb.append(apiStat("Avg", ms1.format(avgMs) + " ms"));
        sb.append(apiStat("P95", ms1.format(p95Ms) + " ms"));
        sb.append("</div></div>");

        // Toolbar: search + status filters over the full call list
        sb.append("<div class='api-toolbar'>");
        sb.append("<input id='apiSearch' type='text' placeholder='Search all API calls by URL, method, status or scenario...' oninput='filterApiRows()' aria-label='Search API calls'>");
        sb.append("<div id='apiFilters' role='group' aria-label='Filter API calls'>");
        sb.append("<button type='button' class='sc-filter active' data-f='ALL' onclick='setApiFilter(this)'>All <span class='sc-count'>").append(totalCalls).append("</span></button>");
        sb.append("<button type='button' class='sc-filter' data-f='ERR' onclick='setApiFilter(this)'>Errors <span class='sc-count'>").append(errorCalls).append("</span></button>");
        sb.append("<button type='button' class='sc-filter' data-f='SLOW' onclick='setApiFilter(this)'>Slow <span class='sc-count'>").append(slowCount).append("</span></button>");
        sb.append("</div></div>");
        sb.append("<div style='font-size:11px;color:var(--text-secondary);margin:2px 0 8px;'>Slow = response time &ge; ").append(slowThresholdMs).append(" ms threshold.</div>");

        // Every captured API call (not just the slow ones), filterable
        sb.append("<div style='overflow-x:auto;' class='rpt-panel'><table class='rpt-table'>");
        sb.append("<thead><tr><th>Endpoint</th><th style='text-align:center;'>Method</th><th style='text-align:center;'>Status</th><th style='text-align:right;'>Time</th><th>Scenario</th><th>Correlation ID</th><th>Details</th></tr></thead><tbody>");
        for (String[] row : apiRows) {
            boolean isErr = isApiErrorRow(row);
            double respTime = Double.parseDouble(row[3]);
            boolean isSlow = respTime >= slowThresholdMs;
            int httpStatus = parseIntSafe(row[2]);
            int displayCode = httpStatus;
            String rawBody = row.length > 4 ? row[4] : "";
            if (isErr && displayCode < 400 && !rawBody.isBlank()) {
                try { JsonNode p = MAPPER.readTree(rawBody.trim()); if (p.has("code") && p.get("code").isInt() && p.get("code").asInt() >= 400) displayCode = p.get("code").asInt(); } catch (Exception ignored) {}
            }
            String testName = row.length > 8 ? row[8] : "";
            String testStatus = row.length > 9 ? row[9] : "";
            String details = "";
            if (isErr) {
                String fallback = (httpStatus == 0) ? "Network failure / CORS blocked" : "HTTP error " + displayCode;
                String msg = !rawBody.isBlank() ? formatLogOrErrorMessage(rawBody) : fallback;
                if (msg.isBlank()) msg = fallback;
                boolean expected = "PASSED".equalsIgnoreCase(testStatus) && displayCode >= 400 && displayCode < 500;
                details = (expected ? "<span class='chip ok' title='A negative test asserted this error on purpose'>expected</span> "
                        : "<span class='chip err' title='An error the test did not expect'>unexpected</span> ")
                        + "<span style='color:var(--accent-ruby);'>" + HtmlEscaper.escape(msg) + "</span>";
            }
            sb.append("<tr class='api-row' data-err='").append(isErr ? "1" : "0").append("' data-slow='").append(isSlow ? "1" : "0")
              .append("' data-search='").append(escapeHtmlAttr(apiRowSearch(row))).append("'>");
            sb.append(urlCell(row));
            sb.append(methodCell(row));
            sb.append("<td style='text-align:center;'>").append(statusChip(displayCode)).append("</td>");
            sb.append("<td class='mono' style='text-align:right;").append(isSlow ? "color:var(--accent-amber);font-weight:600;" : "").append("'>").append(ms1.format(respTime)).append(" ms</td>");
            sb.append("<td class='mono' style='font-size:11px;'>").append(testName.isBlank()
                    ? "<span style='color:var(--text-faint);'>-</span>"
                    : "<a href='#scenarios' onclick='gotoScenario(\"" + escapeHtmlAttr(testName) + "\")' style='color:var(--accent-indigo);text-decoration:none;'>" + HtmlEscaper.escape(testName) + "</a>").append("</td>");
            sb.append(corrCell(row.length > 6 ? row[6] : "-"));
            sb.append("<td style='font-size:11px;'>").append(details.isBlank() ? "<span style='color:var(--text-faint);'>-</span>" : details).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</tbody></table></div>");
        sb.append("<div id='apiEmpty' style='display:none;text-align:center;padding:16px;color:var(--text-secondary);'>No API calls match the current filter.</div>");

        // Themed copy button + race-safe copy JS + API table search/status filter.
        sb.append("<style>.corr-copy-btn{cursor:pointer;background:var(--surface-sunken);border:1px solid var(--border-color);color:var(--text-secondary);border-radius:5px;padding:3px 7px;font-size:10px;font-weight:600;}")
          .append(".corr-copy-btn:hover{color:var(--text-primary);}")
          .append(".corr-copy-btn.copied{background:var(--ok-bg);color:var(--accent-emerald);border-color:var(--accent-emerald);}</style>");
        sb.append("<script>")
          .append("function copyCorrelationId(btn){if(btn.dataset.copying==='1')return;btn.dataset.copying='1';if(btn.dataset.orig==null)btn.dataset.orig=btn.innerHTML;var id=btn.getAttribute('data-corr')||'';")
          .append("var done=function(){btn.classList.add('copied');btn.innerHTML='Copied';setTimeout(function(){btn.classList.remove('copied');btn.innerHTML=btn.dataset.orig;btn.dataset.copying='';},1200);};")
          .append("if(navigator.clipboard&&navigator.clipboard.writeText){navigator.clipboard.writeText(id).then(done).catch(function(){fallbackCopyCorr(id,done);});}else{fallbackCopyCorr(id,done);}}")
          .append("function fallbackCopyCorr(text,cb){try{var ta=document.createElement('textarea');ta.value=text;ta.style.position='fixed';ta.style.opacity='0';document.body.appendChild(ta);ta.focus();ta.select();document.execCommand('copy');document.body.removeChild(ta);cb();}catch(e){}}")
          .append("function setApiFilter(b){document.querySelectorAll('#apiFilters .sc-filter').forEach(function(x){x.classList.remove('active');});b.classList.add('active');window.__apiF=b.getAttribute('data-f');filterApiRows();}")
          .append("function filterApiRows(){var q=(document.getElementById('apiSearch').value||'').toLowerCase();var f=window.__apiF||'ALL';var shown=0;document.querySelectorAll('.api-row').forEach(function(r){var h=r.getAttribute('data-search')||'';var er=r.getAttribute('data-err')==='1';var sl=r.getAttribute('data-slow')==='1';var okT=h.indexOf(q)>=0;var okF=f==='ALL'||(f==='ERR'?er:sl);var vis=okT&&okF;r.style.display=vis?'':'none';if(vis)shown++;});var e=document.getElementById('apiEmpty');if(e)e.style.display=shown?'none':'';}")
          .append("</script>");

        return sb.toString();
    }

    private static String apiStat(String label, String value) {
        return "<div class='api-stat'><span class='api-stat-lbl'>" + HtmlEscaper.escape(label)
                + "</span><span class='api-stat-val'>" + HtmlEscaper.escape(value) + "</span></div>";
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    private static String apiRowSearch(String[] row) {
        String method = row.length > 7 ? row[7] : "";
        String name = row.length > 8 ? row[8] : "";
        return (method + " " + row[1] + " " + row[2] + " " + name).toLowerCase(Locale.ROOT);
    }

    private static String urlCell(String[] row) {
        String full = row[1] == null ? "" : row[1];
        return "<td class='mono' style='font-size:11px;max-width:420px;'><div style='overflow-x:auto;white-space:nowrap;' title='"
                + escapeHtmlAttr(full) + "'>" + HtmlEscaper.escape(full) + "</div></td>";
    }

    private static String methodCell(String[] row) {
        String method = row.length > 7 ? row[7] : "";
        if (method == null || method.isBlank()) {
            method = row.length > 5 && row[5] != null ? row[5] : "";  // fall back to the call type when method is unknown
        }
        if (method == null || method.isBlank()) return "<td style='text-align:center;color:var(--text-faint);'>-</td>";
        return "<td style='text-align:center;'><span class='chip neutral'>" + HtmlEscaper.escape(method.toUpperCase(Locale.ROOT)) + "</span></td>";
    }

    private static String statusChip(int code) {
        String cls = (code == 0 || code >= 500) ? "err" : code >= 400 ? "warn" : code >= 300 ? "accent" : "ok";
        return "<span class='chip " + cls + "'>" + HtmlEscaper.escape(statusLabel(code)) + "</span>";
    }

    private static String statusLabel(int code) {
        return switch (code) {
            case 0 -> "NET_ERR";
            case 200 -> "200 OK";
            case 201 -> "201 Created";
            case 202 -> "202 Accepted";
            case 204 -> "204 No Content";
            case 301 -> "301 Moved";
            case 302 -> "302 Found";
            case 304 -> "304 Not Modified";
            case 400 -> "400 Bad Request";
            case 401 -> "401 Unauthorized";
            case 403 -> "403 Forbidden";
            case 404 -> "404 Not Found";
            case 409 -> "409 Conflict";
            case 422 -> "422 Unprocessable";
            case 429 -> "429 Too Many";
            case 500 -> "500 Server Error";
            case 502 -> "502 Bad Gateway";
            case 503 -> "503 Unavailable";
            case 504 -> "504 Timeout";
            default -> "HTTP " + code;
        };
    }

    private static String corrCell(String corrId) {
        String id = corrId == null ? "" : corrId.trim();
        if (id.isEmpty() || "-".equals(id) || "N/A".equalsIgnoreCase(id)) {
            return "<td style='color:var(--text-faint);font-style:italic;font-size:11px;'>not provided</td>";
        }
        String safe = escapeHtmlAttr(id);
        return "<td><div style='display:flex;align-items:center;gap:6px;'>"
                + "<span class='mono' style='color:var(--text-secondary);font-size:11px;max-width:200px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;' title='" + safe + "'>" + safe + "</span>"
                + "<button type='button' class='corr-copy-btn' data-corr='" + safe + "' onclick='copyCorrelationId(this)' title='Copy correlation id' aria-label='Copy correlation id'>Copy</button>"
                + "</div></td>";
    }

    // JSON for a <script> block: <, > and & as unicode escapes, so a value such as "</script>" cannot end the script
    private static String scriptJson(Object value) throws JsonProcessingException {
        return MAPPER.writeValueAsString(value).replace("<", "\\u003c").replace(">", "\\u003e").replace("&", "\\u0026");
    }

    private static String buildFailureRootCauseHtml(Map<String, List<String[]>> rootCauseMap) {
        if (rootCauseMap.isEmpty()) {
            return "<div style='color:var(--accent-emerald);font-weight:600;font-size:13px;padding:8px 0;'>Clean execution - zero failures detected.</div>";
        }

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<String[]>> entry : rootCauseMap.entrySet()) {
            String type = entry.getKey();
            List<String[]> tests = entry.getValue();

            String chip = switch (type) {
                case "ELEMENT_NOT_FOUND", "STALE_ELEMENT_REFERENCE" -> "err";
                case "WAIT_TIMEOUT" -> "warn";
                case "ASSERTION_FAILURE" -> "violet";
                case "NETWORK_ISSUE" -> "accent";
                default -> "neutral";
            };

            sb.append("<div style='margin-bottom:14px;background:var(--surface-sunken);border-radius:8px;padding:12px 14px;border:1px solid var(--border-color);'>");
            sb.append("<div style='display:flex;align-items:center;gap:8px;margin-bottom:8px;'>");
            sb.append("<span class='chip ").append(chip).append("'>").append(HtmlEscaper.escape(type)).append("</span>");
            sb.append("<span style='font-size:11px;color:var(--text-secondary);'>(").append(tests.size()).append(" affected test").append(tests.size() > 1 ? "s" : "").append(")</span>");
            sb.append("</div>");

            sb.append("<ul style='margin:0;padding-left:18px;color:var(--text-primary);font-size:12px;'>");
            for (String[] t : tests) {
                sb.append("<li style='margin-bottom:4px;'><a href='#scenarios' onclick='gotoScenario(\"").append(escapeHtmlAttr(t[0])).append("\")' style='color:var(--accent-indigo);text-decoration:none;font-weight:600;'>").append(HtmlEscaper.escape(t[0])).append("</a>");
                if (t[1] != null && !t[1].isEmpty()) {
                    sb.append(" <span style='color:var(--text-secondary);overflow-wrap:anywhere;'>- ").append(HtmlEscaper.escape(t[1])).append("</span>");
                }
                sb.append("</li>");
            }
            sb.append("</ul></div>");
        }
        return sb.toString();
    }

    // Tests that never started because their setup failed (a missing secret, a refused device registration, ...). The cause
    // is listed once with the tests it stopped; the same text is on each test's card. Empty string when there are none, so a
    // normal report is unchanged.
    private static String buildSetupProblemsHtml(Map<String, SetupProblem> problems) {
        if (problems.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:var(--warn-bg);border:1px solid var(--accent-amber);border-radius:12px;padding:14px 20px;margin-bottom:24px;'>");
        sb.append("<div style='font-size:12px;font-weight:800;color:var(--accent-amber);text-transform:uppercase;letter-spacing:0.5px;'>Setup problems: these tests did not run</div>");
        sb.append("<div style='font-size:12px;color:var(--text-secondary);margin-top:4px;'>Fix the cause, then run again. Each cause is listed once with the tests it stopped.</div>");
        for (SetupProblem problem : problems.values()) {
            List<String> tests = problem.tests();
            sb.append("<div style='margin-top:12px;background:var(--surface-sunken);border:1px solid var(--border-color);border-radius:8px;padding:10px 12px;'>");
            sb.append("<div style='font-size:12px;color:var(--text-primary);overflow-wrap:anywhere;'>").append(HtmlEscaper.escape(problem.message())).append("</div>");
            sb.append("<div style='font-size:11px;color:var(--text-secondary);margin-top:6px;'>Stopped ").append(tests.size()).append(tests.size() == 1 ? " test: " : " tests: ");
            int shown = Math.min(tests.size(), SETUP_PROBLEM_TESTS_SHOWN);
            for (int i = 0; i < shown; i++) {
                if (i > 0) sb.append(", ");
                sb.append("<a href='#scenarios' onclick='gotoScenario(\"").append(escapeHtmlAttr(tests.get(i))).append("\")' style='color:var(--accent-indigo);text-decoration:none;'>")
                  .append(HtmlEscaper.escape(tests.get(i))).append("</a>");
            }
            if (tests.size() > shown) sb.append(" and ").append(tests.size() - shown).append(" more");
            sb.append("</div></div>");
        }
        sb.append("</div>");
        return sb.toString();
    }

    // Many tests fail with the same cause apart from an id the backend adds to each answer (a correlation id): ids are
    // blanked in the grouping key, so one cause is one entry; the first full text is what is shown.
    private static String setupCauseKey(String cause) {
        return VOLATILE_ID.matcher(cause).replaceAll("<id>");
    }
    // ===================== SINGLE-PANE SCENARIO DRILLDOWN =====================
    // One collapsible panel per executed test: metadata, data set, failure block, screenshot, and the step timeline
    // with each API call nested under the step it fired in (ApiModel.stepIndex). This is the "no file hopping" view.
    private static String buildScenariosHtml(List<JsonNode> tests) {
        if (tests == null || tests.isEmpty()) {
            return "<div style='color:var(--text-secondary);font-size:13px;padding:16px;text-align:center;'>No executed scenarios to show.</div>";
        }
        StringBuilder sb = new StringBuilder();

        // Toolbar: search + status filter pills (with counts) + expand/collapse all
        sb.append("<div style='display:flex;flex-wrap:wrap;gap:10px;align-items:center;margin-bottom:14px;'>");
        sb.append("<input id='scenarioSearch' type='text' placeholder='Search by name, id, module, source, failure…' oninput='filterScenarios()' aria-label='Search scenarios' ")
          .append("style='flex:1;min-width:220px;background:var(--card-bg);border:1px solid var(--border-color);color:var(--text-primary);border-radius:8px;padding:9px 12px;font-size:13px;font-family:inherit;'>");
        sb.append("<div id='scenarioFilters' role='group' aria-label='Filter by status' style='display:flex;gap:6px;flex-wrap:wrap;'>");
        for (String f : new String[]{"ALL", "FAILED", "PASSED", "SKIPPED", "FLAKY"}) {
            sb.append("<button type='button' class='sc-filter").append("ALL".equals(f) ? " active" : "").append("' data-filter='").append(f)
              .append("' aria-pressed='").append("ALL".equals(f) ? "true" : "false").append("' onclick='setScenarioFilter(this)'>")
              .append(f).append(" <span class='sc-count' data-count='").append(f).append("'>0</span></button>");
        }
        sb.append("</div>");
        sb.append("<div class='sc-actions'>");
        sb.append("<button type='button' class='sc-action' onclick='expandAllScenarios(true)'><span class='ic'>&#9660;</span> Expand all</button>");
        sb.append("<button type='button' class='sc-action' onclick='expandAllScenarios(false)'><span class='ic'>&#9650;</span> Collapse all</button>");
        sb.append("</div></div>");

        // Empty state (shown by JS when nothing matches)
        sb.append("<div id='scenarioEmpty' style='display:none;text-align:center;padding:24px;color:var(--text-secondary);'>")
          .append("No scenarios match the current search/filter. ")
          .append("<button type='button' class='sc-action' onclick='resetScenarioFilters()'>Reset</button></div>");

        for (JsonNode test : tests) {
            sb.append(renderScenario(test));
        }

        // Self-contained behaviour: filter + counts + expand/collapse + reset
        sb.append("<script>")
          .append("function setScenarioFilter(b){document.querySelectorAll('#scenarioFilters .sc-filter').forEach(function(x){x.classList.remove('active');x.setAttribute('aria-pressed','false');});b.classList.add('active');b.setAttribute('aria-pressed','true');window.__scFilter=b.getAttribute('data-filter');filterScenarios();}")
          .append("function filterScenarios(){var q=(document.getElementById('scenarioSearch').value||'').toLowerCase();var f=window.__scFilter||'ALL';var shown=0;document.querySelectorAll('.scenario').forEach(function(c){var hay=c.getAttribute('data-search')||'';var st=c.getAttribute('data-status')||'';var fl=c.getAttribute('data-flaky')==='1';var okT=hay.indexOf(q)>=0;var okF=(f==='ALL')||(f==='FLAKY'?fl:st===f);var vis=okT&&okF;c.style.display=vis?'':'none';if(vis)shown++;});var e=document.getElementById('scenarioEmpty');if(e)e.style.display=shown===0?'':'none';}")
          .append("function updateScenarioCounts(){var all=document.querySelectorAll('.scenario');var c={ALL:all.length,FAILED:0,PASSED:0,SKIPPED:0,FLAKY:0};all.forEach(function(s){var st=s.getAttribute('data-status');if(c[st]!=null)c[st]++;if(s.getAttribute('data-flaky')==='1')c.FLAKY++;});document.querySelectorAll('.sc-count').forEach(function(x){var k=x.getAttribute('data-count');if(c[k]!=null)x.textContent=c[k];});}")
          .append("function expandAllScenarios(open){document.querySelectorAll('.scenario').forEach(function(d){if(d.style.display!=='none')d.open=open;});}")
          .append("function resetScenarioFilters(){var s=document.getElementById('scenarioSearch');if(s)s.value='';var all=document.querySelector('#scenarioFilters .sc-filter[data-filter=\"ALL\"]');if(all)setScenarioFilter(all);}")
          .append("updateScenarioCounts();")
          .append("</script>");

        return sb.toString();
    }

    private static String renderScenario(JsonNode t) {
        String status = t.path("status").asText("UNKNOWN").toUpperCase();
        String name = t.path("name").asText("unknown");
        String testId = t.path("testId").asText("");
        String description = t.path("description").asText("");
        String module = normalize(t.path("module").asText(null));
        String severity = normalize(t.path("severity").asText(null));
        String category = normalize(t.path("category").asText(null));
        String className = t.path("className").asText("");
        String methodName = t.path("methodName").asText("");
        boolean flaky = t.path("isFlakyCandidate").asBoolean(false);
        boolean setupSkip = "SKIPPED".equals(status) && "SKIPPED_SETUP_FAILURE".equals(t.path("failureType").asText(""));
        int retryCount = t.path("retryCount").asInt(0);
        double durationSec = t.path("durationMs").asLong(0) / 1000.0;

        String chipClass = switch (status) {
            case "PASSED" -> "ok";
            case "FAILED" -> "err";
            case "SKIPPED" -> "warn";
            default -> "neutral";
        };

        Map<Integer, List<JsonNode>> callsByStep = new LinkedHashMap<>();
        int apiErr = 0, apiSlow = 0, apiTotal = 0;
        for (JsonNode api : t.path("apiCalls")) {
            apiTotal++;
            if (api.path("isError").asBoolean(false)) apiErr++;
            if (api.path("isSlow").asBoolean(false)) apiSlow++;
            callsByStep.computeIfAbsent(api.path("stepIndex").asInt(-1), k -> new ArrayList<>()).add(api);
        }

        String searchHay = (name + " " + testId + " " + module + " " + className + " " + methodName + " "
                + severity + " " + category + " " + t.path("failureType").asText("") + " " + t.path("failureMessage").asText("")).toLowerCase(Locale.ROOT);

        // "Actionable" tests get the full timeline (steps + nested API calls) and open by default; clean passed/skipped
        // tests render steps only (no per-call lines) to keep the single file small — their calls are all within threshold.
        boolean actionable = "FAILED".equals(status) || flaky || apiErr > 0 || apiSlow > 0;

        StringBuilder sb = new StringBuilder();
        sb.append("<details").append("FAILED".equals(status) || setupSkip ? " open" : "").append(" class='scenario' data-status='").append(status).append("' data-flaky='").append(flaky ? "1" : "0")
          .append("' data-search='").append(escapeHtmlAttr(searchHay))
          .append("' style='margin-bottom:10px;background:var(--surface-sunken);border:1px solid var(--border-color);border-radius:10px;overflow:hidden;'>");

        sb.append("<summary style='cursor:pointer;padding:12px 14px;display:flex;align-items:center;gap:10px;flex-wrap:wrap;list-style:none;'>");
        sb.append("<span class='sc-chevron' aria-hidden='true'>&#9656;</span>");
        sb.append("<span class='chip ").append(chipClass).append("'>").append(status).append("</span>");
        if (!testId.isBlank()) sb.append("<span class='mono' style='color:var(--text-faint);font-size:12px;'>").append(HtmlEscaper.escape(testId)).append("</span>");
        sb.append("<span style='color:var(--text-primary);font-size:14px;font-weight:600;'>").append(HtmlEscaper.escape(name)).append("</span>");
        if (flaky) sb.append("<span class='chip violet'>FLAKY x").append(retryCount).append("</span>");
        sb.append("<span class='sc-meta'>");
        sb.append("<span class='sc-meta-item mono'>").append(DUR_FMT.format(durationSec)).append("s</span>");
        if (apiTotal > 0) {
            sb.append("<span class='sc-meta-sep'></span>");
            sb.append("<span class='sc-meta-item'>").append(apiTotal).append(" API</span>");
            if (apiErr > 0) sb.append("<span class='sc-meta-item err'>").append(apiErr).append(" err</span>");
            if (apiSlow > 0) sb.append("<span class='sc-meta-item warn'>").append(apiSlow).append(" slow</span>");
        }
        sb.append("</span>");
        sb.append("</summary>");

        sb.append("<div style='padding:4px 14px 14px;border-top:1px solid var(--border-color);'>");

        sb.append("<div style='font-size:12px;color:var(--text-secondary);margin:8px 0;display:flex;gap:14px;flex-wrap:wrap;'>");
        sb.append("<span>Module: <b style='color:var(--text-primary);'>").append(HtmlEscaper.escape(module)).append("</b></span>");
        sb.append("<span>Severity: <b style='color:var(--text-primary);'>").append(HtmlEscaper.escape(severity)).append("</b></span>");
        sb.append("<span>Category: <b style='color:var(--text-primary);'>").append(HtmlEscaper.escape(category)).append("</b></span>");
        if (!className.isBlank()) {
            sb.append("<span>Source: <b class='mono' style='color:var(--text-primary);'>").append(HtmlEscaper.escape(shortClass(className)))
              .append(methodName.isBlank() ? "" : "#" + HtmlEscaper.escape(methodName)).append("</b></span>");
        }
        sb.append("</div>");

        if (!description.isBlank()) {
            sb.append("<div style='font-size:12px;color:var(--text-primary);margin:6px 0 10px;'>").append(HtmlEscaper.escape(description)).append("</div>");
        }

        JsonNode dataSet = t.path("dataSet");
        if (dataSet.isObject() && dataSet.size() > 0) {
            sb.append("<div style='font-size:12px;color:var(--text-secondary);margin:6px 0;'>Data set: ");
            Iterator<Map.Entry<String, JsonNode>> it = dataSet.fields();
            boolean first = true;
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                sb.append(first ? "" : ", ").append("<span class='mono' style='color:var(--text-primary);'>")
                  .append(HtmlEscaper.escape(e.getKey())).append("=").append(HtmlEscaper.escape(e.getValue().asText(""))).append("</span>");
                first = false;
            }
            sb.append("</div>");
        }

        if ("FAILED".equals(status)) {
            String fType = t.path("failureType").asText("");
            String fMsg = formatLogOrErrorMessage(t.path("failureMessage").asText(""));
            sb.append("<div style='background:var(--err-bg);border:1px solid var(--border-color);border-radius:8px;padding:10px 12px;margin:8px 0;'>");
            sb.append("<div class='mono' style='font-size:11px;font-weight:700;color:var(--accent-ruby);'>").append(HtmlEscaper.escape(fType)).append("</div>");
            if (!fMsg.isBlank()) sb.append("<div style='font-size:12px;color:var(--accent-ruby);margin-top:4px;overflow-wrap:anywhere;'>").append(HtmlEscaper.escape(fMsg)).append("</div>");
            String stack = t.path("stackTrace").asText("");
            if (!stack.isBlank()) {
                sb.append("<details class='stacktrace'><summary>Stack trace (line-wise)</summary><pre>")
                  .append(HtmlEscaper.escape(stack)).append("</pre></details>");
            }
            sb.append("</div>");
        } else if ("SKIPPED".equals(status)) {
            // Why the test did not run (a failed setup, a failed dependency, a skip reason); nothing is shown when none is recorded
            String reasonType = t.path("failureType").asText("");
            String reason = formatLogOrErrorMessage(t.path("failureMessage").asText(""));
            if (!reasonType.isBlank() || !reason.isBlank()) {
                sb.append("<div style='background:var(--warn-bg);border:1px solid var(--accent-amber);border-radius:8px;padding:10px 12px;margin:8px 0;'>");
                if (!reasonType.isBlank()) sb.append("<div class='mono' style='font-size:11px;font-weight:700;color:var(--accent-amber);'>").append(HtmlEscaper.escape(reasonType)).append("</div>");
                if (!reason.isBlank()) sb.append("<div style='font-size:12px;color:var(--text-primary);margin-top:4px;overflow-wrap:anywhere;'>").append(HtmlEscaper.escape(reason)).append("</div>");
                String skipStack = t.path("stackTrace").asText("");
                if (!skipStack.isBlank()) {
                    sb.append("<details class='stacktrace'><summary>Stack trace (line-wise)</summary><pre>")
                      .append(HtmlEscaper.escape(skipStack)).append("</pre></details>");
                }
                sb.append("</div>");
            }
        }

        JsonNode consoleErrors = t.path("consoleErrors");
        if (consoleErrors.isArray() && !consoleErrors.isEmpty()) {
            StringBuilder lines = new StringBuilder();
            for (JsonNode line : consoleErrors) lines.append(line.asText("")).append('\n');
            sb.append("<details class='stacktrace' open><summary>Browser console errors (").append(consoleErrors.size())
              .append(")</summary><pre>").append(HtmlEscaper.escape(lines.toString().stripTrailing())).append("</pre></details>");
        }

        for (JsonNode att : t.path("attachments")) {
            if ("screenshot".equalsIgnoreCase(att.path("type").asText(""))) {
                String p = att.path("path").asText("");
                if (!p.isBlank()) {
                    String safe = escapeHtmlAttr(p);
                    sb.append("<div style='margin:8px 0;'><img src='").append(safe).append("' alt='failure screenshot' onclick='openLightbox(\"").append(safe).append("\")' style='max-width:320px;max-height:200px;border:1px solid var(--border-color);border-radius:8px;cursor:zoom-in;'></div>");
                }
            }
        }

        JsonNode steps = t.path("steps");
        sb.append("<div class='steps'>");
        if (callsByStep.containsKey(-1)) {
            sb.append(renderStepRow(0, "Calls before the first logged step", "INFO", null, null, null, callsByStep.get(-1), actionable));
        }
        int idx = 0;
        for (JsonNode step : steps) {
            sb.append(renderStepRow(idx + 1, step.path("name").asText(""), step.path("status").asText("INFO"),
                    step.path("timestamp").asText(null), step.path("thread").asText(null),
                    step.path("details").asText(null), callsByStep.get(idx), actionable));
            idx++;
        }
        // Defensive: any calls whose stepIndex is beyond the serialized step list.
        List<JsonNode> orphan = new ArrayList<>();
        for (Map.Entry<Integer, List<JsonNode>> e : callsByStep.entrySet()) {
            if (e.getKey() >= idx) orphan.addAll(e.getValue());
        }
        if (!orphan.isEmpty()) sb.append(renderStepRow(0, "Other API calls (after the last logged step)", "INFO", null, null, null, orphan, actionable));
        sb.append("</div>");

        // For clean tests the per-call lines are omitted above; show a one-line summary instead.
        if (!actionable && apiTotal > 0) {
            sb.append("<div class='rpt-note'>").append(apiTotal)
              .append(" API call").append(apiTotal == 1 ? "" : "s").append(", all within threshold.</div>");
        }

        if (t.path("apiCallsTruncated").asBoolean(false)) {
            int obs = t.path("apiCallsObserved").asInt(apiTotal);
            sb.append("<div class='rpt-note' style='color:var(--accent-amber);border-left-color:var(--accent-amber);'>Showing ").append(apiTotal).append(" of ").append(obs)
              .append(" API calls (capped; errors and slow calls kept first).</div>");
        }

        sb.append("</div></details>");
        return sb.toString();
    }

    private static String renderStepRow(int stepNo, String name, String status, String timestamp, String thread,
                                        String details, List<JsonNode> calls, boolean includeApi) {
        boolean injected = stepNo <= 0;  // framework-inserted grouping row, not an actual logged step
        StringBuilder sb = new StringBuilder();
        sb.append("<div class='step").append(injected ? " step-note" : "").append("'>");
        sb.append("<div class='step-head'>");
        if (injected) {
            sb.append("<span class='step-note-tag'>framework</span>");
            sb.append("<span class='step-text'>").append(HtmlEscaper.escape(name)).append("</span>");
        } else {
            String[] lvl = levelOf(status);
            boolean milestone = status != null && status.toUpperCase(Locale.ROOT).startsWith("FLOW");
            sb.append("<span class='step-no'>").append(stepNo).append("</span>");
            String ts = formatStepTime(timestamp);
            if (!ts.isBlank()) {
                sb.append("<span class='log-meta'>").append(ts);
                if (thread != null && !thread.isBlank() && !"null".equals(thread)) {
                    sb.append(" [").append(HtmlEscaper.escape(thread)).append("]");
                }
                sb.append("</span>");
            }
            sb.append("<span class='lvl ").append(lvl[1]).append("'>").append(lvl[0]).append("</span>");
            sb.append("<span class='step-text").append(milestone ? " step-milestone" : "").append("'>").append(HtmlEscaper.escape(name)).append("</span>");
        }
        sb.append("</div>");
        if (details != null && !details.isBlank() && !"null".equals(details)) {
            sb.append("<div class='step-detail'>").append(HtmlEscaper.escape(details)).append("</div>");
        }
        if (calls != null && !calls.isEmpty() && includeApi) {
            sb.append("<div class='step-api'>");
            for (JsonNode api : calls) {
                sb.append(renderApiLine(api));
            }
            sb.append("</div>");
        }
        sb.append("</div>");
        return sb.toString();
    }

    // Formats a step's ISO timestamp to "yyyy-MM-dd HH:mm:ss" (local zone); blank when absent/unparseable.
    private static String formatStepTime(String iso) {
        if (iso == null || iso.isBlank() || "null".equals(iso)) return "";
        try {
            return STEP_TS_FMT.format(Instant.parse(iso));
        } catch (Exception e) {
            return "";
        }
    }

    // Maps a step status to a log level label + CSS class (Extent-style INFO/PASS/FAIL/WARN/SKIP/ERROR/DEBUG/FLOW tags).
    private static String[] levelOf(String status) {
        String s = status == null ? "INFO" : status.toUpperCase(Locale.ROOT);
        return switch (s) {
            case "PASSED", "PASS" -> new String[]{"PASS", "lvl-pass"};
            case "FAILED", "FAIL" -> new String[]{"FAIL", "lvl-fail"};
            case "ERROR" -> new String[]{"ERROR", "lvl-fail"};
            case "WARNING", "WARN" -> new String[]{"WARN", "lvl-warn"};
            case "SKIPPED", "SKIP" -> new String[]{"SKIP", "lvl-skip"};
            case "DEBUG" -> new String[]{"DEBUG", "lvl-debug"};
            case "FLOW_POS" -> new String[]{"FLOW", "lvl-pass"};
            case "FLOW_NEG" -> new String[]{"FLOW", "lvl-fail"};
            case "FLOW" -> new String[]{"FLOW", "lvl-info"};
            default -> new String[]{"INFO", "lvl-info"};
        };
    }

    private static String renderApiLine(JsonNode api) {
        int statusCode = api.path("statusCode").asInt(0);
        boolean isErr = api.path("isError").asBoolean(false) || statusCode >= 400 || statusCode == 0;
        boolean isSlow = api.path("isSlow").asBoolean(false);
        String method = api.path("method").asText("");
        String url = api.path("url").asText("");
        double ms = api.path("durationMs").asDouble(0);
        String type = api.path("type").asText("XHR");
        String corr = api.path("correlationId").asText("-");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='font-size:12px;margin:3px 0;display:flex;gap:8px;align-items:baseline;flex-wrap:wrap;'>");
        sb.append("<span class='chip ").append(isErr ? "err" : "ok").append("'>").append(statusCode == 0 ? "NET" : statusCode).append("</span>");
        if (!method.isBlank()) sb.append("<span class='mono' style='color:var(--accent-indigo);'>").append(HtmlEscaper.escape(method)).append("</span>");
        sb.append("<span class='mono' style='color:var(--text-primary);overflow-wrap:anywhere;flex:1;min-width:120px;'>").append(HtmlEscaper.escape(url)).append("</span>");
        sb.append("<span class='mono' style='color:").append(isSlow ? "var(--accent-amber)" : "var(--text-secondary)").append(";'>").append(new DecimalFormat("#0").format(ms)).append("ms</span>");
        sb.append("<span style='color:var(--text-faint);'>").append(HtmlEscaper.escape(type)).append("</span>");
        sb.append("</div>");
        if (isErr) {
            String body = formatLogOrErrorMessage(api.path("responseMessage").asText(""));
            if (!body.isBlank()) {
                sb.append("<div style='font-size:12px;color:var(--accent-ruby);margin:0 0 4px 0;overflow-wrap:anywhere;'>").append(HtmlEscaper.escape(body)).append("</div>");
            }
            if (corr != null && !corr.isBlank() && !"-".equals(corr)) {
                sb.append("<div class='mono' style='font-size:11px;color:var(--text-faint);'>corr: ").append(HtmlEscaper.escape(corr)).append("</div>");
            }
        }
        return sb.toString();
    }

    private static String shortClass(String fqn) {
        if (fqn == null) return "";
        int i = fqn.lastIndexOf('.');
        return i >= 0 ? fqn.substring(i + 1) : fqn;
    }

    // One plain-language sentence for the top of the report.
    private static String buildHeadline(int total, int passed, int failed, int skipped, int flaky) {
        if (total == 0) return "No tests were executed in this run.";
        StringBuilder sb = new StringBuilder();
        sb.append(passed).append(" of ").append(total).append(" passed");
        if (failed > 0) sb.append(", ").append(failed).append(" failed");
        if (skipped > 0) sb.append(", ").append(skipped).append(" skipped");
        if (flaky > 0) sb.append("; ").append(flaky).append(" flaky");
        sb.append('.');
        return sb.toString();
    }

    // Human-readable run duration, e.g. "15m 09s" or "1h 02m 30s".
    private static String humanDuration(long ms) {
        long totalSec = Math.round(ms / 1000.0);
        long h = totalSec / 3600;
        long m = (totalSec % 3600) / 60;
        long s = totalSec % 60;
        if (h > 0) return String.format("%dh %02dm %02ds", h, m, s);
        if (m > 0) return String.format("%dm %02ds", m, s);
        return s + "s";
    }

    private static void updateCountMap(Map<String, int[]> m, String key, String status) {
        int[] arr = m.computeIfAbsent(key, k -> new int[3]);
        switch (status) {
            case "PASSED" -> arr[0]++;
            case "FAILED" -> arr[1]++;
            case "SKIPPED" -> arr[2]++;
            default -> {}
        }
    }

    private static String normalize(String value) {
        if (value == null) return UNCATEGORIZED;
        String v = value.trim();
        return v.isEmpty() ? UNCATEGORIZED : v;
    }

    private static CategoryData buildCategoryData(Map<String, int[]> source) {
        List<String> keys = new ArrayList<>(source.keySet());
        keys.sort(String::compareToIgnoreCase);

        List<String> labels = new ArrayList<>();
        List<Integer> passed = new ArrayList<>();
        List<Integer> failed = new ArrayList<>();
        List<Integer> skipped = new ArrayList<>();

        for (String k : keys) {
            int[] arr = source.get(k);
            labels.add(k);
            passed.add(arr[0]);
            failed.add(arr[1]);
            skipped.add(arr[2]);
        }

        return new CategoryData(labels, passed, failed, skipped);
    }

    private record CategoryData(List<String> labels, List<Integer> passed, List<Integer> failed, List<Integer> skipped) {}

    // One cause of skipped tests (its first full message) and the names of the tests it stopped
    private record SetupProblem(String message, List<String> tests) {}

    // How many test names the setup-problems banner lists before saying "and N more" (every test has its own card below)
    private static final int SETUP_PROBLEM_TESTS_SHOWN = 8;

    private static final Pattern VOLATILE_ID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    // Correlation id lives in the JSON response BODY (e.g. {"correlation_id":"..."}); regex handles common keys.
    private static final Pattern CORR_ID_PATTERN = Pattern.compile(
            "\"(?:correlation_id|correlationId|correlationID|trace_id|traceId|request_id|requestId)\"\\s*:\\s*\"([^\"]+)\"");

    // Extracts the correlation id embedded in a JSON response body; returns "-" when absent.
    private static String extractCorrelationId(String body) {
        if (body == null || body.isBlank()) return "-";
        Matcher m = CORR_ID_PATTERN.matcher(body);
        return m.find() ? m.group(1) : "-";
    }

    // Escapes a value for safe embedding inside an HTML attribute and text node.
    private static String escapeHtmlAttr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static boolean isApiErrorRow(String[] row) {
        if (row == null || row.length < 3) return false;

        // Primary check: HTTP transport status code
        int httpStatus = 200;
        try { httpStatus = Integer.parseInt(row[2]); } catch (Exception ignored) {}
        if (httpStatus >= 400 || httpStatus == 0) return true;

        // Secondary check: inspect raw JSON response body for embedded error code (e.g. HTTP 200 + {"code":400})
        // row[4] holds the RAW response body (not yet formatted)
        String rawBody = (row.length > 4) ? row[4] : "";
        if (rawBody != null && !rawBody.isBlank()) {
            String trimmed = rawBody.trim();
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                try {
                    JsonNode node = MAPPER.readTree(trimmed);
                    // Check for a numeric "code" field indicating an HTTP error
                    if (node.has("code") && node.get("code").isInt()) {
                        int payloadCode = node.get("code").asInt();
                        if (payloadCode >= 400) return true;
                    }
                    // Check for presence of "errors" map (validation failure)
                    if (node.has("errors") && !node.get("errors").isNull() && !node.get("errors").isEmpty()) {
                        return true;
                    }
                    // Check for a "type" field explicitly indicating an error type (e.g. "Bad Request", "Unauthorized")
                    if (node.has("type") && node.get("type").isTextual()) {
                        String typeVal = node.get("type").asText("").trim();
                        if (!typeVal.isBlank() && !typeVal.equalsIgnoreCase("success")
                                && !typeVal.equalsIgnoreCase("ok") && !typeVal.equalsIgnoreCase("OK")) {
                            // Only treat as error if "code" is also present and indicates error,
                            // or if message is present alongside a non-success type
                            if (node.has("message") && node.has("code")) return true;
                        }
                    }
                } catch (Exception ignored) {
                    // If JSON parsing fails, do a cheap string scan as last resort
                    if (trimmed.contains("\"errors\":") && trimmed.contains("\"code\":")) return true;
                }
            }
        }
        return false;
    }

    /**
     * Generically parses and extracts clean, human-readable error/log messages
     * from any input format (JSON response payload, nested error objects, or raw strings).
     */
    public static String formatLogOrErrorMessage(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return "";
        }
        String trimmed = rawMessage.trim();

        if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
            try {
                JsonNode root = MAPPER.readTree(trimmed);
                String parsed = extractGenericMessage(root);
                if (!parsed.isBlank()) {
                    return parsed;
                }
            } catch (Exception ignored) {
                // Fallback to raw string if JSON parsing fails
            }
        }

        return trimmed;
    }

    private static String extractGenericMessage(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }

        if (node.isValueNode()) {
            return node.asText().trim();
        }

        if (node.isArray()) {
            List<String> list = new ArrayList<>();
            for (JsonNode item : node) {
                String msg = extractGenericMessage(item);
                if (!msg.isBlank()) {
                    list.add(msg);
                }
            }
            return String.join("; ", list);
        }

        if (node.isObject()) {
            String mainMsg = "";
            for (String key : Arrays.asList("message", "msg", "error", "error_description", "detail", "details", "description")) {
                if (node.has(key) && !node.get(key).isNull()) {
                    JsonNode val = node.get(key);
                    if (val.isValueNode()) {
                        String txt = val.asText().trim();
                        if (!txt.isBlank() && !"No message available".equalsIgnoreCase(txt)) {
                            mainMsg = txt;
                            break;
                        }
                    } else if (val.isObject() || val.isArray()) {
                        String txt = extractGenericMessage(val);
                        if (!txt.isBlank()) {
                            mainMsg = txt;
                            break;
                        }
                    }
                }
            }

            String detailedErrors = "";
            if (node.has("errors") && !node.get("errors").isNull()) {
                JsonNode errorsNode = node.get("errors");
                if (errorsNode.isObject()) {
                    List<String> parts = new ArrayList<>();
                    Iterator<Map.Entry<String, JsonNode>> fields = errorsNode.fields();
                    while (fields.hasNext()) {
                        Map.Entry<String, JsonNode> entry = fields.next();
                        String fieldName = entry.getKey();
                        String fieldErr = extractGenericMessage(entry.getValue());
                        if (!fieldErr.isBlank()) {
                            parts.add(fieldName + ": " + fieldErr);
                        }
                    }
                    if (!parts.isEmpty()) {
                        detailedErrors = String.join(", ", parts);
                    }
                } else if (errorsNode.isArray() || errorsNode.isValueNode()) {
                    detailedErrors = extractGenericMessage(errorsNode);
                }
            }

            if (!mainMsg.isBlank() && !detailedErrors.isBlank()) {
                if (detailedErrors.contains(mainMsg)) {
                    return detailedErrors;
                } else {
                    return mainMsg + " (" + detailedErrors + ")";
                }
            } else if (!detailedErrors.isBlank()) {
                return detailedErrors;
            } else if (!mainMsg.isBlank()) {
                return mainMsg;
            }

            if (node.has("type") && !node.get("type").isNull() && node.get("type").isValueNode()) {
                String type = node.get("type").asText().trim();
                if (!type.isBlank()) return type;
            }
        }

        return node.toString();
    }

    private static final String HTML_TEMPLATE = """
    <!doctype html>
    <html lang="en">
    <head>
      <meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <title>Platform Health & Automation Insights</title>
      <link rel="preconnect" href="https://fonts.googleapis.com">
      <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
      <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=JetBrains+Mono:wght@500;600&display=swap" rel="stylesheet">
      <script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
      <style>
        :root {
          /* Light theme (default) — the standard-project look */
          --bg-main: #f6f7f9;
          --card-bg: #ffffff;
          --surface-sunken: #f1f3f5;
          --border-color: #e4e7eb;
          --text-primary: #111827;
          --text-secondary: #475467;
          --text-faint: #667085;
          --accent-emerald: #17803d; --ok-bg: #e8f5ec;
          --accent-ruby: #c42b2b;    --err-bg: #fdecec;
          --accent-amber: #9a6700;   --warn-bg: #fbf0da;
          --accent-indigo: #2f6feb;  --accent-bg: #eaf1fe;
          --accent-cyan: #0e7490;
          --accent-violet: #7c3aed;
          --violet-bg: #f1e8fe;
          --shadow: 0 1px 2px rgba(16,24,40,0.06), 0 1px 3px rgba(16,24,40,0.10);
        }
        html.dark {
          --bg-main: #0f172a;
          --card-bg: #1e293b;
          --surface-sunken: #0f172a;
          --border-color: #334155;
          --text-primary: #f1f5f9;
          --text-secondary: #94a3b8;
          --text-faint: #64748b;
          --accent-emerald: #34d399; --ok-bg: rgba(16,185,129,0.14);
          --accent-ruby: #f87171;    --err-bg: rgba(239,68,68,0.14);
          --accent-amber: #fbbf24;   --warn-bg: rgba(245,158,11,0.14);
          --accent-indigo: #60a5fa;  --accent-bg: rgba(96,165,250,0.16);
          --accent-cyan: #22d3ee;
          --accent-violet: #c084fc;
          --violet-bg: rgba(192,132,252,0.16);
          --shadow: 0 4px 16px rgba(0,0,0,0.25);
        }

        * { box-sizing: border-box; }
        body {
          font-family: 'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
          margin: 0;
          padding: 24px;
          background: var(--bg-main);
          color: var(--text-primary);
          font-size: 14px;
          line-height: 1.55;
          -webkit-font-smoothing: antialiased;
          text-rendering: optimizeLegibility;
          max-width: 1600px;
          margin-left: auto;
          margin-right: auto;
        }

        /* Hide scrollbars across browsers while keeping horizontal scroll active */
        .no-scrollbar::-webkit-scrollbar {
          display: none;
        }
        .no-scrollbar {
          -ms-overflow-style: none;
          scrollbar-width: none;
        }

        /* Header Navbar */
        .navbar {
          display: flex;
          align-items: center;
          justify-content: space-between;
          flex-wrap: wrap;
          gap: 12px;
          background: var(--card-bg);
          border: 1px solid var(--border-color);
          padding: 18px 24px;
          border-radius: 12px;
          margin-bottom: 24px;
          box-shadow: var(--shadow);
        }
        .nav-title {
          font-size: 20px;
          font-weight: 800;
          color: var(--text-primary);
          display: flex;
          align-items: center;
          gap: 10px;
          letter-spacing: -0.3px;
        }
        .nav-badges {
          display: flex;
          align-items: center;
          flex-wrap: wrap;
          gap: 6px;
        }
        .badge {
          background: var(--surface-sunken);
          color: var(--text-secondary);
          border: 1px solid var(--border-color);
          padding: 4px 10px;
          border-radius: 20px;
          font-size: 11px;
          font-weight: 600;
          letter-spacing: 0.3px;
          font-family: 'JetBrains Mono', monospace;
          white-space: nowrap;
        }
        .badge-live {
          background: rgba(16, 185, 129, 0.15);
          color: var(--accent-emerald);
          border: 1px solid rgba(16, 185, 129, 0.3);
        }
        .badge-custom {
          background: var(--surface-sunken);
          border: 1px solid var(--border-color);
          color: var(--text-secondary);
        }

        /* Glassmorphic KPI Cards */
        .kpi-grid {
          display: grid;
          grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
          gap: 14px;
          margin-bottom: 24px;
        }
        .kpi-card {
          background: var(--card-bg);
          border: 1px solid var(--border-color);
          border-radius: 12px;
          padding: 16px;
          text-align: center;
          box-shadow: var(--shadow);
          transition: transform 0.2s ease, box-shadow 0.2s ease;
        }
        .kpi-card:hover {
          transform: translateY(-2px);
          box-shadow: var(--shadow);
        }
        .kpi-val {
          font-size: 26px;
          font-weight: 800;
          font-family: 'JetBrains Mono', monospace;
          line-height: 1.1;
        }
        .kpi-lbl {
          font-size: 11px;
          color: var(--text-secondary);
          text-transform: uppercase;
          letter-spacing: 0.5px;
          font-weight: 600;
          margin-top: 6px;
        }

        /* Dashboard Responsive Grid */
        .grid {
          display: grid;
          grid-template-columns: repeat(auto-fit, minmax(min(360px, 100%), 1fr));
          gap: 18px;
          margin-bottom: 24px;
        }
        .card {
          background: var(--card-bg);
          border: 1px solid var(--border-color);
          padding: 20px;
          border-radius: 12px;
          box-shadow: var(--shadow);
        }
        .card-full { grid-column: 1 / -1; }
        .card-header {
          font-size: 13px;
          font-weight: 700;
          color: var(--text-secondary);
          text-transform: uppercase;
          letter-spacing: 0.5px;
          margin-bottom: 16px;
          display: flex;
          align-items: center;
          justify-content: space-between;
        }

        /* Chart Canvas Wrappers for Perfect Responsiveness */
        .chart-wrapper {
          position: relative;
          width: 100%;
          height: 260px;
          max-height: 280px;
        }

        .section-title {
          font-size: 16px;
          font-weight: 800;
          color: var(--text-primary);
          margin: 28px 0 14px;
          padding-bottom: 8px;
          border-bottom: 1px solid var(--border-color);
          display: flex;
          align-items: center;
          gap: 8px;
        }

        /* Tabs */
        .tabbar { display: flex; gap: 4px; border-bottom: 1px solid var(--border-color); margin-bottom: 20px; flex-wrap: wrap; }
        .tab { cursor: pointer; background: none; border: none; color: var(--text-secondary); font: inherit; font-weight: 600; font-size: 13px; padding: 10px 14px; border-bottom: 2px solid transparent; }
        .tab:hover { color: var(--text-primary); }
        .tab.active { color: var(--accent-indigo); border-bottom-color: var(--accent-indigo); }
        .tab-badge { display: inline-block; min-width: 18px; padding: 0 6px; margin-left: 4px; border-radius: 10px; background: var(--surface-sunken); color: var(--text-secondary); font-size: 11px; font-weight: 700; font-family: 'JetBrains Mono', monospace; }
        .tabpanel { display: none; }
        .tabpanel.active { display: block; }

        /* Plain-language headline band */
        .headline { background: var(--card-bg); border: 1px solid var(--border-color); border-radius: 12px; padding: 16px 20px; margin-bottom: 20px; box-shadow: var(--shadow); display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
        .headline-dot { width: 11px; height: 11px; border-radius: 50%; flex-shrink: 0; }
        .dot-ok { background: var(--accent-emerald); }
        .dot-err { background: var(--accent-ruby); }
        .dot-warn { background: var(--accent-amber); }
        .headline-text { font-size: 15px; font-weight: 600; color: var(--text-primary); }
        .verdict { font-size: 12px; font-weight: 800; letter-spacing: 0.5px; padding: 5px 12px; border-radius: 20px; text-transform: uppercase; }
        .verdict.ok { background: var(--ok-bg); color: var(--accent-emerald); }
        .verdict.err { background: var(--err-bg); color: var(--accent-ruby); }
        .verdict.warn { background: var(--warn-bg); color: var(--accent-amber); }

        /* Reusable primitives emitted by the Java fragment builders (theme-aware) */
        .chip { display: inline-block; padding: 2px 9px; border-radius: 12px; font-size: 12px; font-weight: 700; font-family: 'JetBrains Mono', monospace; white-space: nowrap; }
        .chip.ok { background: var(--ok-bg); color: var(--accent-emerald); }
        .chip.err { background: var(--err-bg); color: var(--accent-ruby); }
        .chip.warn { background: var(--warn-bg); color: var(--accent-amber); }
        .chip.accent { background: var(--accent-bg); color: var(--accent-indigo); }
        .chip.violet { background: var(--violet-bg); color: var(--accent-violet); }
        .chip.neutral { background: var(--surface-sunken); color: var(--text-secondary); }
        .mono { font-family: 'JetBrains Mono', monospace; }
        .rpt-panel { background: var(--surface-sunken); border: 1px solid var(--border-color); border-radius: 10px; }
        .rpt-table { width: 100%; border-collapse: collapse; font-size: 13px; text-align: left; }
        .rpt-table thead { background: var(--surface-sunken); color: var(--text-secondary); font-size: 12px; text-transform: uppercase; letter-spacing: 0.5px; }
        .rpt-table th, .rpt-table td { padding: 10px 12px; }
        .rpt-table tbody tr { border-bottom: 1px solid var(--border-color); }

        /* API Health banner + all-calls toolbar */
        .api-health { display: flex; align-items: stretch; gap: 16px; flex-wrap: wrap; background: var(--surface-sunken); padding: 16px 18px; border-radius: 12px; border: 1px solid var(--border-color); margin-bottom: 14px; }
        .api-score { display: flex; flex-direction: column; align-items: center; justify-content: center; min-width: 118px; padding: 12px 18px; border-radius: 10px; }
        .api-score.ok { background: var(--ok-bg); color: var(--accent-emerald); }
        .api-score.warn { background: var(--warn-bg); color: var(--accent-amber); }
        .api-score.err { background: var(--err-bg); color: var(--accent-ruby); }
        .api-score-val { font-size: 30px; font-weight: 800; line-height: 1; }
        .api-score-lbl { font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; margin-top: 5px; opacity: 0.9; }
        .api-stats { display: flex; flex-wrap: wrap; gap: 14px 28px; align-items: center; flex: 1; }
        .api-stat { display: flex; flex-direction: column; gap: 3px; }
        .api-stat-lbl { font-size: 11px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.4px; color: var(--text-faint); }
        .api-stat-val { font-size: 16px; font-weight: 700; color: var(--text-primary); font-family: 'JetBrains Mono', monospace; }
        .api-toolbar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 6px; }
        #apiSearch { flex: 1; min-width: 220px; box-sizing: border-box; background: var(--card-bg); border: 1px solid var(--border-color); color: var(--text-primary); border-radius: 8px; padding: 9px 12px; font-size: 13px; font-family: inherit; }
        #apiFilters { display: flex; gap: 6px; flex-wrap: wrap; }

        /* Scenario controls */
        .sc-filter { cursor: pointer; background: var(--surface-sunken); border: 1px solid var(--border-color); color: var(--text-secondary); border-radius: 14px; padding: 6px 13px; font-size: 12px; font-weight: 600; font-family: 'JetBrains Mono', monospace; }
        .sc-filter:hover { color: var(--text-primary); }
        .sc-filter.active { background: var(--accent-indigo); color: var(--card-bg); border-color: var(--accent-indigo); }
        .sc-count { opacity: 0.85; margin-left: 2px; }
        /* Action buttons look deliberately different from the round filter pills: square, ghost, icon-led */
        .sc-actions { display: inline-flex; gap: 6px; padding-left: 10px; border-left: 1px solid var(--border-color); }
        .sc-action { cursor: pointer; background: transparent; border: 1px solid var(--border-color); color: var(--text-secondary); border-radius: 6px; padding: 6px 11px; font-size: 12px; font-weight: 600; font-family: inherit; display: inline-flex; align-items: center; gap: 6px; }
        .sc-action:hover { background: var(--surface-sunken); color: var(--text-primary); border-color: var(--accent-indigo); }
        .sc-action .ic { font-size: 10px; color: var(--accent-indigo); }
        .sc-chevron { color: var(--text-secondary); font-size: 15px; line-height: 1; transition: transform .15s; display: inline-block; width: 14px; text-align: center; }
        details[open] > summary .sc-chevron { transform: rotate(90deg); }
        summary::-webkit-details-marker { display: none; }

        /* Right-aligned summary meta (duration / API counts) with clear separation */
        .sc-meta { margin-left: auto; display: inline-flex; align-items: center; gap: 10px; font-size: 12px; }
        .sc-meta-item { color: var(--text-secondary); white-space: nowrap; }
        .sc-meta-item.err { color: var(--accent-ruby); font-weight: 600; }
        .sc-meta-item.warn { color: var(--accent-amber); font-weight: 600; }
        .sc-meta-sep { width: 1px; height: 13px; background: var(--border-color); }

        /* Numbered step timeline - each step clearly separated */
        .steps { margin-top: 10px; }
        .step { padding: 8px 0; border-bottom: 1px dashed var(--border-color); }
        .step:last-child { border-bottom: none; }
        .step-head { display: flex; gap: 10px; align-items: flex-start; font-size: 13px; }
        .step-no { flex-shrink: 0; min-width: 24px; height: 21px; display: inline-flex; align-items: center; justify-content: center; background: var(--surface-sunken); border: 1px solid var(--border-color); border-radius: 6px; font-family: 'JetBrains Mono', monospace; font-size: 11px; font-weight: 700; color: var(--text-secondary); }
        .step-ic { flex-shrink: 0; font-weight: 700; margin-top: 1px; }
        .step-text { color: var(--text-primary); }
        /* Log-line view: timestamp + thread + level tag, like the Extent / log4j console line */
        .log-meta { flex-shrink: 0; font-family: 'JetBrains Mono', monospace; font-size: 11.5px; color: var(--text-faint); white-space: nowrap; margin-top: 1px; }
        .lvl { flex-shrink: 0; font-family: 'JetBrains Mono', monospace; font-size: 10px; font-weight: 800; letter-spacing: 0.5px; padding: 2px 6px; border-radius: 4px; min-width: 44px; text-align: center; margin-top: 1px; }
        .lvl-info { background: var(--accent-bg); color: var(--accent-indigo); }
        .lvl-pass { background: var(--ok-bg); color: var(--accent-emerald); }
        .lvl-fail { background: var(--err-bg); color: var(--accent-ruby); }
        .lvl-warn { background: var(--warn-bg); color: var(--accent-amber); }
        .lvl-skip { background: var(--surface-sunken); color: var(--text-secondary); }
        .lvl-debug { background: var(--surface-sunken); color: var(--accent-cyan); }
        .step-milestone { font-weight: 700; }
        /* Full stack trace (line-wise), collapsible, like the Extent fail view */
        .stacktrace { margin-top: 8px; }
        .stacktrace > summary { cursor: pointer; font-size: 12px; font-weight: 600; color: var(--accent-ruby); }
        .stacktrace pre { margin: 6px 0 0; background: var(--surface-sunken); border: 1px solid var(--border-color); border-radius: 6px; padding: 10px 12px; font-family: 'JetBrains Mono', monospace; font-size: 12px; line-height: 1.5; color: var(--text-secondary); white-space: pre-wrap; overflow-wrap: anywhere; max-height: 360px; overflow: auto; }
        .step-detail { font-size: 12px; color: var(--text-secondary); margin: 2px 0 0 34px; }
        .step-api { margin: 6px 0 2px 34px; border-left: 2px solid var(--border-color); padding-left: 12px; }
        /* A row the framework inserted (not a logged step) looks distinct from real log steps */
        .step-note { padding: 8px 0 8px 10px; border-left: 3px dashed var(--accent-indigo); border-bottom: none; background: var(--accent-bg); border-radius: 0 6px 6px 0; margin: 6px 0; }
        .step-note .step-text { font-style: italic; color: var(--text-secondary); }
        .step-note-tag { flex-shrink: 0; font-size: 9px; font-weight: 800; letter-spacing: 0.5px; text-transform: uppercase; color: var(--accent-indigo); background: var(--card-bg); border: 1px solid var(--accent-indigo); border-radius: 4px; padding: 1px 6px; }
        .rpt-note { font-size: 12px; font-style: italic; color: var(--text-faint); border-left: 3px dashed var(--border-color); padding-left: 10px; margin-top: 8px; }

        /* Segmented sun/moon theme toggle that shows the current state */
        .theme-toggle { display: inline-flex; background: var(--surface-sunken); border: 1px solid var(--border-color); border-radius: 9px; padding: 2px; gap: 2px; }
        .tt-opt { cursor: pointer; background: none; border: none; color: var(--text-faint); border-radius: 7px; padding: 5px 10px; font-size: 14px; line-height: 1; }
        .tt-opt:hover { color: var(--text-secondary); }
        .tt-opt.active { background: var(--card-bg); color: var(--accent-amber); box-shadow: var(--shadow); }
        .tt-opt.active[data-mode='dark'] { color: var(--accent-indigo); }

        /* Mobile: prevent horizontal overflow at small widths */
        @media (max-width: 640px) {
          body { padding: 12px; }
          .kpi-grid { grid-template-columns: repeat(auto-fit, minmax(120px, 1fr)); }
          .nav-badges { max-width: 100%; justify-content: flex-start; }
          .navbar { padding: 14px 16px; }
          .card { padding: 14px; }
          .tab { padding: 8px 10px; font-size: 12px; }
          .chart-wrapper { height: 220px; }
        }
      </style>
      <script>
        // Theme: default light; persisted. Applied before paint to avoid a flash.
        (function(){ try { if (localStorage.getItem('mkReportTheme') === 'dark') document.documentElement.classList.add('dark'); } catch(e){} })();
      </script>
    </head>
    <body>

      <!-- Header Navbar -->
      <div class="navbar">
        <div class="nav-title">
          <span>Platform Health & Automation Insights</span>
        </div>
        <div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap;">
          <div class="nav-badges">
            __TAGS_HTML__
          </div>
          <div class="theme-toggle" role="group" aria-label="Theme">
            <button class="tt-opt" data-mode="light" onclick="setTheme('light')" type="button" aria-label="Light theme" title="Light">&#9728;</button>
            <button class="tt-opt" data-mode="dark" onclick="setTheme('dark')" type="button" aria-label="Dark theme" title="Dark">&#9790;</button>
          </div>
        </div>
      </div>

      <!-- Plain-language verdict + headline -->
      <div class="headline">
        <span class="headline-dot dot-__VERDICT_CLASS__"></span>
        <span class="headline-text">__HEADLINE__</span>
      </div>

      <!-- Tab navigation (progressive disclosure: Overview first, detail on demand) -->
      <div class="tabbar" role="tablist" aria-label="Report sections">
        <button class="tab active" role="tab" aria-selected="true" data-tab="overview" onclick="showTab(this)" type="button">Overview</button>
        <button class="tab" role="tab" aria-selected="false" data-tab="scenarios" onclick="showTab(this)" type="button">Scenarios <span class="tab-badge" id="tabCountScenarios"></span></button>
        <button class="tab" role="tab" aria-selected="false" data-tab="analytics" onclick="showTab(this)" type="button">Analytics</button>
        <button class="tab" role="tab" aria-selected="false" data-tab="api" onclick="showTab(this)" type="button">API Health <span class="tab-badge" id="tabCountApi"></span></button>
      </div>

      <!-- OVERVIEW -->
      <section class="tabpanel active" data-panel="overview">
        __HALTED_BANNER_HTML__
        <div class="kpi-grid">
          <div class="kpi-card kpi-total">
            <div class="kpi-val" style="color:var(--text-primary);">__TOTAL_TESTS__</div>
            <div class="kpi-lbl">Total Tests</div>
          </div>
          <div class="kpi-card kpi-passed" onclick="gotoScenarioStatus('PASSED')" style="cursor:pointer;" role="button" tabindex="0" title="View passed scenarios">
            <div class="kpi-val" style="color:var(--accent-emerald);">__TOTAL_PASSED__</div>
            <div class="kpi-lbl">Passed</div>
          </div>
          <div class="kpi-card kpi-failed" onclick="gotoScenarioStatus('FAILED')" style="cursor:pointer;" role="button" tabindex="0" title="View failed scenarios">
            <div class="kpi-val" style="color:var(--accent-ruby);">__TOTAL_FAILED__</div>
            <div class="kpi-lbl">Failed</div>
          </div>
          <div class="kpi-card kpi-skipped" onclick="gotoScenarioStatus('SKIPPED')" style="cursor:pointer;" role="button" tabindex="0" title="View skipped scenarios">
            <div class="kpi-val" style="color:var(--accent-amber);">__TOTAL_SKIPPED__</div>
            <div class="kpi-lbl">Skipped</div>
          </div>
          <div class="kpi-card kpi-flaky" onclick="gotoScenarioStatus('FLAKY')" style="cursor:pointer;" role="button" tabindex="0" title="View flaky scenarios">
            <div class="kpi-val" style="color:var(--accent-violet);">__TOTAL_FLAKY__</div>
            <div class="kpi-lbl">Flaky</div>
          </div>
          <div class="kpi-card kpi-rate">
            <div class="kpi-val" style="color:var(--accent-indigo);">__PASS_RATE__%</div>
            <div class="kpi-lbl">Pass Rate</div>
          </div>
          <div class="kpi-card kpi-total">
            <div class="kpi-val" style="color:var(--accent-violet);">__DURATION__</div>
            <div class="kpi-lbl">Run Duration</div>
          </div>
        </div>

        <div class="section-title">Needs attention &mdash; Failure Root Cause</div>
        <div class="card" style="margin-bottom:20px;">
          __FAILURE_ROOT_CAUSE_HTML__
        </div>
      </section>

      <!-- SCENARIOS -->
      <section class="tabpanel" data-panel="scenarios">
        <div class="card" style="margin-bottom:20px;">
          __SCENARIOS_HTML__
        </div>
      </section>

      <!-- ANALYTICS -->
      <section class="tabpanel" data-panel="analytics">
        <div class="grid">
          <div class="card">
            <div class="card-header">Overall Execution Distribution</div>
            <div class="chart-wrapper"><canvas id="pieTotal"></canvas></div>
          </div>
          <div class="card">
            <div class="card-header">Failure Category Breakdown</div>
            <div class="chart-wrapper"><canvas id="failurePie"></canvas></div>
          </div>
          <div class="card">
            <div class="card-header">Module-wise Health (Horizontal Stack)</div>
            <div class="chart-wrapper"><canvas id="chartModule"></canvas></div>
          </div>
          <div class="card">
            <div class="card-header">Test Type Breakdown</div>
            <div class="chart-wrapper"><canvas id="chartType"></canvas></div>
          </div>
          <div class="card">
            <div class="card-header">Severity Breakdown</div>
            <div class="chart-wrapper"><canvas id="chartSeverity"></canvas></div>
          </div>
          <div class="card">
            <div class="card-header">Category Breakdown</div>
            <div class="chart-wrapper"><canvas id="chartCategory"></canvas></div>
          </div>
          <div class="card card-full">
            <div class="card-header">Test Execution Telemetry & Latency Curve (Seconds)</div>
            <div class="chart-wrapper" style="height:220px;"><canvas id="chartDuration"></canvas></div>
          </div>
        </div>
      </section>

      <!-- API HEALTH -->
      <section class="tabpanel" data-panel="api">
        <div class="card" style="margin-bottom:20px;">
          __API_HEALTH_HTML__
        </div>
      </section>

      <!-- Screenshot lightbox -->
      <div id="lightbox" onclick="closeLightbox()" style="display:none;position:fixed;inset:0;background:rgba(0,0,0,0.8);z-index:1000;align-items:center;justify-content:center;padding:24px;">
        <img id="lightboxImg" alt="screenshot preview" style="max-width:95%;max-height:95%;border-radius:8px;box-shadow:0 10px 40px rgba(0,0,0,0.5);">
      </div>

      <script>
        // Theme toggle (default light; persisted in localStorage)
        function markThemeActive() {
          var mode = document.documentElement.classList.contains('dark') ? 'dark' : 'light';
          document.querySelectorAll('.tt-opt').forEach(function(b){ b.classList.toggle('active', b.getAttribute('data-mode') === mode); });
        }
        function setTheme(mode) {
          document.documentElement.classList.toggle('dark', mode === 'dark');
          try { localStorage.setItem('mkReportTheme', mode); } catch(e){}
          markThemeActive();
          if (window.applyChartTheme) window.applyChartTheme();
        }
        // Tabs: show one panel, remember in the URL hash, nudge charts to resize when revealed
        function showTab(btn) {
          var name = btn.getAttribute('data-tab');
          document.querySelectorAll('.tab').forEach(function(t){ var on = t === btn; t.classList.toggle('active', on); t.setAttribute('aria-selected', on ? 'true' : 'false'); });
          document.querySelectorAll('.tabpanel').forEach(function(p){ p.classList.toggle('active', p.getAttribute('data-panel') === name); });
          try { history.replaceState(null, '', '#' + name); } catch(e){}
          window.dispatchEvent(new Event('resize'));
        }
        (function(){
          markThemeActive();
          var h = (location.hash || '').replace('#','');
          if (h) { var b = document.querySelector('.tab[data-tab="' + h + '"]'); if (b) showTab(b); }
          var sc = document.querySelectorAll('.scenario').length;
          var api = document.querySelectorAll('.api-row').length;
          var sb = document.getElementById('tabCountScenarios'); if (sb) sb.textContent = sc;
          var ab = document.getElementById('tabCountApi'); if (ab) ab.textContent = api;
        })();

        // Jump from Overview / API Health to a specific scenario (or a status filter) in the Scenarios tab
        function gotoScenario(n){ var b=document.querySelector('.tab[data-tab="scenarios"]'); if(b)showTab(b); var all=document.querySelector('#scenarioFilters .sc-filter[data-filter="ALL"]'); if(all&&window.setScenarioFilter)setScenarioFilter(all); var s=document.getElementById('scenarioSearch'); if(s){ s.value=n; if(window.filterScenarios)filterScenarios(); s.scrollIntoView({behavior:'smooth',block:'center'}); } }
        function gotoScenarioStatus(st){ var b=document.querySelector('.tab[data-tab="scenarios"]'); if(b)showTab(b); var s=document.getElementById('scenarioSearch'); if(s)s.value=''; var f=document.querySelector('#scenarioFilters .sc-filter[data-filter="'+st+'"]'); if(f&&window.setScenarioFilter)setScenarioFilter(f); }
        // Screenshot lightbox
        function openLightbox(src){ var m=document.getElementById('lightbox'); if(!m)return; document.getElementById('lightboxImg').src=src; m.style.display='flex'; }
        function closeLightbox(){ var m=document.getElementById('lightbox'); if(m)m.style.display='none'; }

        if (typeof Chart === 'undefined') {
          document.querySelectorAll('.chart-wrapper').forEach(function(w){ w.innerHTML = "<div style='display:flex;align-items:center;justify-content:center;height:100%;color:var(--text-secondary);font-size:12px;text-align:center;padding:12px;'>Charts unavailable offline (Chart.js CDN not reachable). The same data is in the Overview and Scenarios tabs.</div>"; });
        } else {
          Chart.defaults.font.family = "'Inter', system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif";
          var CHARTS = [];
          function cssVar(n){ return getComputedStyle(document.documentElement).getPropertyValue(n).trim(); }
          function themeColors(){ return { text: cssVar('--text-secondary') || '#6b7280', grid: 'rgba(128,128,128,0.18)' }; }
          window.applyChartTheme = function(){
            var tc = themeColors(); Chart.defaults.color = tc.text;
            CHARTS.forEach(function(ch){ try { if (ch.options.scales) { ['x','y'].forEach(function(ax){ if (ch.options.scales[ax]) { if (ch.options.scales[ax].grid) ch.options.scales[ax].grid.color = tc.grid; if (ch.options.scales[ax].ticks) ch.options.scales[ax].ticks.color = tc.text; } }); } ch.update('none'); } catch(e){} });
          };
          var tc = themeColors(); Chart.defaults.color = tc.text;
          var PASS='#10b981', FAIL='#ef4444', SKIP='#f59e0b', V='#8b5cf6', C='#06b6d4', I='#6366f1', PK='#ec4899';

          CHARTS.push(new Chart(document.getElementById('pieTotal'), {
            type: 'doughnut',
            data: { labels: __PIE_LABELS__, datasets: [{ data: __PIE_DATA__, backgroundColor: [PASS, FAIL, SKIP], borderWidth: 0 }] },
            options: { maintainAspectRatio: false, plugins: { legend: { position: 'bottom', labels: { boxWidth: 12, font: { size: 11 } } } }, cutout: '70%' }
          }));

          var fLabels = __FAILURE_LABELS__, fValues = __FAILURE_VALUES__;
          if (!fLabels.length) {
            document.getElementById('failurePie').parentNode.innerHTML = "<div style='display:flex;align-items:center;justify-content:center;height:100%;color:var(--accent-emerald);font-size:13px;font-weight:600;'>No failures in this run.</div>";
          } else {
            CHARTS.push(new Chart(document.getElementById('failurePie'), {
              type: 'doughnut',
              data: { labels: fLabels, datasets: [{ data: fValues, backgroundColor: [FAIL, SKIP, V, C, PK, PASS, I], borderWidth: 0 }] },
              options: { maintainAspectRatio: false, plugins: { legend: { position: 'bottom', labels: { boxWidth: 12, font: { size: 11 } } } }, cutout: '70%' }
            }));
          }

          var modLabels = __MODULE_LABELS__;
          document.getElementById('chartModule').parentNode.style.height = Math.max(260, modLabels.length * 34 + 60) + 'px';
          CHARTS.push(new Chart(document.getElementById('chartModule'), {
            type: 'bar',
            data: { labels: modLabels, datasets: [
              { label: 'Passed', backgroundColor: PASS, data: __MODULE_PASSED__, borderRadius: 4, maxBarThickness: 24 },
              { label: 'Failed', backgroundColor: FAIL, data: __MODULE_FAILED__, borderRadius: 4, maxBarThickness: 24 },
              { label: 'Skipped', backgroundColor: SKIP, data: __MODULE_SKIPPED__, borderRadius: 4, maxBarThickness: 24 }
            ] },
            options: { indexAxis: 'y', maintainAspectRatio: false, responsive: true,
              scales: { x: { stacked: true, grid: { color: tc.grid }, ticks: { color: tc.text, precision: 0, stepSize: 1 }, beginAtZero: true }, y: { stacked: true, grid: { display: false }, ticks: { color: tc.text } } },
              plugins: { legend: { position: 'bottom', labels: { boxWidth: 10 } } } }
          }));

          function buildStackedBar(canvas, labels, pass, fail, skip) {
            CHARTS.push(new Chart(document.getElementById(canvas), {
              type: 'bar',
              data: { labels: labels, datasets: [
                { label: 'Passed', backgroundColor: PASS, data: pass, borderRadius: 4, maxBarThickness: 32 },
                { label: 'Failed', backgroundColor: FAIL, data: fail, borderRadius: 4, maxBarThickness: 32 },
                { label: 'Skipped', backgroundColor: SKIP, data: skip, borderRadius: 4, maxBarThickness: 32 }
              ] },
              options: { maintainAspectRatio: false, responsive: true,
                scales: { x: { stacked: true, grid: { display: false }, ticks: { color: tc.text } }, y: { stacked: true, grid: { color: tc.grid }, ticks: { color: tc.text, precision: 0, stepSize: 1 }, beginAtZero: true } },
                plugins: { legend: { position: 'bottom', labels: { boxWidth: 10 } } } }
            }));
          }
          buildStackedBar('chartType', __TYPE_LABELS__, __TYPE_PASSED__, __TYPE_FAILED__, __TYPE_SKIPPED__);
          buildStackedBar('chartSeverity', __SEVERITY_LABELS__, __SEVERITY_PASSED__, __SEVERITY_FAILED__, __SEVERITY_SKIPPED__);
          buildStackedBar('chartCategory', __CATEGORY_LABELS__, __CATEGORY_PASSED__, __CATEGORY_FAILED__, __CATEGORY_SKIPPED__);

          // Duration line: point colour by outcome, sampled x labels, full test name in tooltip
          var durNames = __DURATION_NAMES__, durVals = __DURATION_VALUES__, durStatus = __DURATION_STATUS__;
          document.getElementById('chartDuration').parentNode.style.height = '300px';
          var ptColors = durStatus.map(function(s){ return s === 'FAILED' ? FAIL : (s === 'SKIPPED' ? SKIP : PASS); });
          var every = Math.max(1, Math.ceil(durNames.length / 20));
          CHARTS.push(new Chart(document.getElementById('chartDuration'), {
            type: 'line',
            data: { labels: durNames, datasets: [{ label: 'Execution time (s)', data: durVals, fill: true, backgroundColor: 'rgba(99,102,241,0.12)', borderColor: I, borderWidth: 2, pointBackgroundColor: ptColors, pointBorderColor: ptColors, pointRadius: 3, pointHoverRadius: 6, tension: 0.35 }] },
            options: { maintainAspectRatio: false, responsive: true,
              scales: {
                x: { grid: { color: tc.grid }, ticks: { color: tc.text, autoSkip: false, maxRotation: 0, callback: function(v, i){ return i % every === 0 ? (durNames[i] || '').substring(0, 10) : ''; } } },
                y: { grid: { color: tc.grid }, ticks: { color: tc.text }, beginAtZero: true, title: { display: true, text: 'Seconds' } }
              },
              plugins: { legend: { display: false }, tooltip: { callbacks: { title: function(items){ return durNames[items[0].dataIndex]; }, label: function(it){ return it.parsed.y + ' s (' + (durStatus[it.dataIndex] || '') + ')'; } } } } }
          }));

          window.applyChartTheme();
        }
      </script>
    </body>
    </html>
    """;
}
