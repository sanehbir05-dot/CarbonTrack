package com.carbontrack.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.carbontrack.common.BadRequestException;
import com.carbontrack.dashboard.DashboardRepository.MonthTotal;
import com.carbontrack.dashboard.DashboardService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ForecastServiceTest {

    private static List<MonthTotal> months(int count) {
        List<MonthTotal> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int year = 2023 + i / 12;
            list.add(new MonthTotal(year, i % 12 + 1, BigDecimal.valueOf(1000 - i * 10)));
        }
        return list;
    }

    @Test
    void followsADownwardTrendAndKeepsTheBandAroundTheForecast() {
        ForecastResponse r = ForecastService.compute(months(24), 6);

        assertEquals("LINEAR_TREND_SEASONAL", r.method());
        assertEquals(24, r.history().size());
        assertEquals(6, r.forecast().size());
        assertEquals(2025, r.forecast().get(0).year());
        assertEquals(1, r.forecast().get(0).month());
        assertTrue(r.forecast().get(0).totalKg().compareTo(new BigDecimal("770")) < 0);
        r.forecast().forEach(b -> {
            assertTrue(b.lowerKg().compareTo(b.totalKg()) <= 0);
            assertTrue(b.upperKg().compareTo(b.totalKg()) >= 0);
            assertTrue(b.lowerKg().signum() >= 0);
        });
    }

    @Test
    void needsTwelveMonthsOfHistory() {
        DashboardService dashboard = mock(DashboardService.class);
        when(dashboard.monthlyTotals(1L)).thenReturn(months(11));

        assertThrows(BadRequestException.class, () -> new ForecastService(dashboard).forecast(1L, 6));
    }
}
