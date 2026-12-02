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
    void picksTheLastFullYearWhenItHasData() {
        int lastFull = DashboardService.defaultYear();
        assertEquals(lastFull, AssistantService.pickYear(List.of(lastFull - 1, lastFull, lastFull + 1)));
    }

    @Test
    void picksTheLatestYearWithDataWhenTheLastFullYearIsEmpty() {
        int lastFull = DashboardService.defaultYear();
        assertEquals(lastFull + 1, AssistantService.pickYear(List.of(lastFull + 1)));
        assertEquals(lastFull - 2, AssistantService.pickYear(List.of(lastFull - 3, lastFull - 2)));
    }

    @Test
    void picksNothingWhenThereIsNoData() {
        assertEquals(null, AssistantService.pickYear(List.of()));
    }

    @Test
    void asksForTheYearThatHasData() {
        int year = DashboardService.defaultYear() + 1;
        when(dashboard.years(1L)).thenReturn(List.of(year));
        when(dashboard.summary(1L, year)).thenReturn(new DashboardSummary(year, new BigDecimal("1000"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, Category.DIESEL, "HQ"));
        when(targets.list(1L)).thenReturn(List.of());
        when(incentives.status(1L, year)).thenReturn(new IncentiveStatus(year, null, BigDecimal.ONE, BigDecimal.ONE,
                BigDecimal.TEN, Tier.SILVER, 0, "b", null));
        when(anomalies.anomalies(1L, year)).thenReturn(List.of());
        when(llm.isConfigured()).thenReturn(false);

        assertTrue(service.ask(1L, "Status?").answer().contains("HQ"));
    }

    @Test
    void answersFromTheYearNamedInTheQuestion() {
        when(dashboard.years(1L)).thenReturn(List.of(2025, 2026));
        when(targets.list(1L)).thenReturn(List.of());
        for (int y : new int[] {2025, 2026}) {
            when(dashboard.summary(1L, y)).thenReturn(new DashboardSummary(y, new BigDecimal("1000"),
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, Category.DIESEL, "HQ"));
            when(incentives.status(1L, y)).thenReturn(new IncentiveStatus(y, null, BigDecimal.ONE, BigDecimal.ONE,
                    BigDecimal.TEN, Tier.SILVER, 0, "b", null));
            when(anomalies.anomalies(1L, y)).thenReturn(List.of());
        }
        when(llm.isConfigured()).thenReturn(true);
        when(llm.ask(any(), any(), any())).thenReturn("ok");

        service.ask(1L, "Compare 2025 and 2026 please. Also 2030?");

        org.mockito.ArgumentCaptor<String> ctx = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(llm).ask(any(), ctx.capture(), any());
        assertTrue(ctx.getValue().contains("Year 2025") && ctx.getValue().contains("Year 2026"));
        assertTrue(ctx.getValue().contains("No data exists for [2030]"));
    }

    @Test
    void readsYearsFromText() {
        assertEquals(List.of(2026, 2025), AssistantService.yearsIn("In 2026 vs 2025, and 2026 again; ID 120261"));
        assertEquals(List.of(), AssistantService.yearsIn("no year here"));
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
