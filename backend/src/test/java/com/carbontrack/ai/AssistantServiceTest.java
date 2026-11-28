package com.carbontrack.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.carbontrack.common.Category;
import com.carbontrack.common.Tier;
import com.carbontrack.dashboard.DashboardService;
import com.carbontrack.dashboard.dto.DashboardSummary;
import com.carbontrack.incentive.IncentiveService;
import com.carbontrack.incentive.dto.IncentiveStatus;
import com.carbontrack.target.TargetService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class AssistantServiceTest {

    private final DashboardService dashboard = mock(DashboardService.class);
    private final TargetService targets = mock(TargetService.class);
    private final IncentiveService incentives = mock(IncentiveService.class);
    private final AnomalyService anomalies = mock(AnomalyService.class);
    private final LlmClient llm = mock(LlmClient.class);
    private final AssistantService service = new AssistantService(dashboard, targets, incentives, anomalies, llm);

    private void givenData() {
        when(dashboard.summary(1L, null)).thenReturn(new DashboardSummary(2025, new BigDecimal("8640000"),
                new BigDecimal("1000000"), new BigDecimal("6000000"), new BigDecimal("1640000"), null,
                Category.ELECTRICITY, "Pune Plant"));
        when(targets.list(1L)).thenReturn(List.of());
        when(incentives.status(1L, null)).thenReturn(new IncentiveStatus(2025, 2023, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.TEN, Tier.SILVER, 250, "b", new IncentiveStatus.NextTier(Tier.GOLD, BigDecimal.TEN,
                        new BigDecimal("9.0"))));
        when(anomalies.anomalies(1L, 2025)).thenReturn(List.of());
    }

    @Test
    void withoutAnApiKeyAnswersFromRules() {
        givenData();
        when(llm.isConfigured()).thenReturn(false);

        AssistantAnswer a = service.ask(1L, "How do we cut emissions?");

        assertEquals("RULES", a.source());
        assertTrue(a.answer().contains("ELECTRICITY") && a.answer().contains("Pune Plant"));
    }

    @Test
    void usesTheModelWhenConfigured() {
        givenData();
        when(llm.isConfigured()).thenReturn(true);
        when(llm.ask(any(), any(), any())).thenReturn("Switch to solar.");

        assertEquals(new AssistantAnswer("Switch to solar.", "LLM"), service.ask(1L, "Ideas?"));
    }

    @Test
    void fallsBackToRulesWhenTheModelFails() {
        givenData();
        when(llm.isConfigured()).thenReturn(true);
        when(llm.ask(any(), any(), any())).thenThrow(new IllegalStateException("down"));

        assertEquals("RULES", service.ask(1L, "Ideas?").source());
    }
}
