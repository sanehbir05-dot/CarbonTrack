package com.carbontrack.ai;

import com.carbontrack.dashboard.DashboardService;
import com.carbontrack.dashboard.dto.DashboardSummary;
import com.carbontrack.incentive.IncentiveService;
import com.carbontrack.incentive.dto.IncentiveStatus;
import com.carbontrack.target.TargetService;
import com.carbontrack.target.dto.TargetDto;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Answers questions from the company's own numbers. Uses an LLM when configured, otherwise a rule-based answer. */
@Service
public class AssistantService {

    static final String SYSTEM_PROMPT = "You are a carbon-accounting assistant. Answer only from the company data "
            + "provided. Give practical reduction steps. Say so when the data is not enough. Keep it under 150 words.";
    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private final DashboardService dashboard;
    private final TargetService targets;
    private final IncentiveService incentives;
    private final AnomalyService anomalies;
    private final LlmClient llm;

    public AssistantService(DashboardService dashboard, TargetService targets, IncentiveService incentives,
                            AnomalyService anomalies, LlmClient llm) {
        this.dashboard = dashboard;
        this.targets = targets;
        this.incentives = incentives;
        this.anomalies = anomalies;
        this.llm = llm;
    }

    public AssistantAnswer ask(Long companyId, String question) {
        DashboardSummary summary = dashboard.summary(companyId, null);
        List<TargetDto> targetList = targets.list(companyId);
        IncentiveStatus incentive = incentives.status(companyId, null);
        List<Anomaly> flagged = anomalies.anomalies(companyId, summary.year());

        String context = context(summary, targetList, incentive, flagged);
        if (llm.isConfigured()) {
            try {
                return new AssistantAnswer(llm.ask(SYSTEM_PROMPT, context, question), "LLM");
            } catch (RuntimeException e) {
                log.warn("LLM call failed, using the rule-based answer: {}", e.getMessage());
            }
        }
        return new AssistantAnswer(rules(summary, targetList, incentive, flagged), "RULES");
    }

    static String context(DashboardSummary s, List<TargetDto> targets, IncentiveStatus i, List<Anomaly> flagged) {
        return "Year " + s.year() + ": total " + tonnes(s) + " tCO2e (Scope 1 " + t(s.scope1Kg()) + ", Scope 2 "
                + t(s.scope2Kg()) + ", Scope 3 " + t(s.scope3Kg()) + "). Change vs previous year: "
                + (s.changeVsPrevYearPct() == null ? "n/a" : s.changeVsPrevYearPct() + "%") + ". Top category: "
                + s.topCategory() + ". Top facility: " + s.topFacility() + ". Targets: "
                + (targets.isEmpty() ? "none" : targets.stream()
                        .map(x -> x.name() + " is " + x.status()).collect(Collectors.joining("; ")))
                + ". Incentive tier: " + i.tier() + ". Anomalies flagged: " + flagged.size() + ".";
    }

    static String rules(DashboardSummary s, List<TargetDto> targets, IncentiveStatus i, List<Anomaly> flagged) {
        if (s.topCategory() == null) {
            return "There is no activity data for " + s.year() + " yet. Add monthly records and ask again.";
        }
        StringBuilder a = new StringBuilder("In " + s.year() + " your emissions were " + tonnes(s) + " tCO2e. ")
                .append("The biggest source is ").append(s.topCategory()).append(", and the highest-emitting ")
                .append("facility is ").append(s.topFacility()).append(". Start reduction work there. ");
        if (i.nextTier() != null) {
            a.append("You are at the ").append(i.tier()).append(" tier. A further ").append(i.nextTier().gapPct())
                    .append("% reduction against the baseline reaches ").append(i.nextTier().tier()).append(". ");
        }
        targets.forEach(x -> a.append("Target \"").append(x.name()).append("\" is ").append(x.status()).append(". "));
        if (!flagged.isEmpty()) {
            Anomaly top = flagged.get(0);
            a.append(flagged.size()).append(" unusual readings were flagged. The largest is ")
                    .append(top.category()).append(" at ").append(top.facilityName()).append(" in ")
                    .append(top.month()).append("/").append(top.year()).append(". Check it for a data entry error.");
        }
        return a.toString().trim();
    }

    private static String t(java.math.BigDecimal kg) {
        return kg.divide(java.math.BigDecimal.valueOf(1000), 1, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private static String tonnes(DashboardSummary s) {
        return t(s.totalCo2eKg());
    }
}
