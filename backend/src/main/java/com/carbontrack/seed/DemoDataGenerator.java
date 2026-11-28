package com.carbontrack.seed;

import com.carbontrack.common.Category;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Builds the fictional monthly activity data for the demo company. Quantities are
 * {@code base × seasonality × yearTrend × noise}, with a fixed random seed so every run gives the same data.
 */
final class DemoDataGenerator {

    record Row(String facility, Category category, int year, int month, BigDecimal quantity) {
    }

    static final YearMonth FIRST = YearMonth.of(2023, 1);
    static final YearMonth LAST = YearMonth.of(2026, 10);

    private static final long SEED = 20260101L;
    private static final double NOISE = 0.06;
    private static final Map<Integer, Double> YEAR_TREND = Map.of(2023, 1.00, 2024, 0.94, 2025, 0.875, 2026, 0.85);
    /** Electricity runs higher in the hot months, April to July. */
    private static final double[] ELECTRICITY_BY_MONTH =
            {0.90, 0.92, 0.98, 1.10, 1.18, 1.18, 1.12, 1.02, 1.00, 0.95, 0.90, 0.88};

    /** Monthly base quantity per facility and category. Only pairs that make sense for the facility type. */
    private static final Map<String, Map<Category, Double>> BASE = Map.of(
            "Pune Plant", Map.of(Category.ELECTRICITY, 420_000.0, Category.DIESEL, 9_000.0,
                    Category.NATURAL_GAS, 15_000.0, Category.LPG, 2_500.0, Category.FREIGHT_ROAD, 160_000.0,
                    Category.WASTE_LANDFILL, 18.0),
            "Ludhiana Plant", Map.of(Category.ELECTRICITY, 360_000.0, Category.DIESEL, 7_500.0,
                    Category.NATURAL_GAS, 12_000.0, Category.LPG, 2_000.0, Category.FREIGHT_ROAD, 130_000.0,
                    Category.WASTE_LANDFILL, 15.0),
            "Gurugram HQ", Map.of(Category.ELECTRICITY, 45_000.0, Category.BUSINESS_TRAVEL_AIR, 60_000.0,
                    Category.BUSINESS_TRAVEL_ROAD, 4_000.0, Category.WASTE_LANDFILL, 2.0),
            "Chennai Warehouse", Map.of(Category.ELECTRICITY, 30_000.0, Category.DIESEL, 2_500.0,
                    Category.FREIGHT_ROAD, 90_000.0));

    /** Exactly three one-month spikes in 2025 for anomaly detection. Kept to small sources so totals barely move. */
    private static final Map<String, Double> SPIKES = Map.of(
            "Pune Plant|DIESEL|2025|7", 3.0,
            "Ludhiana Plant|NATURAL_GAS|2025|3", 3.0,
            "Chennai Warehouse|ELECTRICITY|2025|9", 2.5);

    static final List<String> FACILITIES = List.of("Pune Plant", "Ludhiana Plant", "Gurugram HQ", "Chennai Warehouse");

    private DemoDataGenerator() {
    }

    static List<Row> generate() {
        Random random = new Random(SEED);
        List<Row> rows = new ArrayList<>();
        for (YearMonth ym = FIRST; !ym.isAfter(LAST); ym = ym.plusMonths(1)) {
            for (String facility : FACILITIES) {
                for (Map.Entry<Category, Double> e : BASE.get(facility).entrySet()) {
                    rows.add(new Row(facility, e.getKey(), ym.getYear(), ym.getMonthValue(),
                            quantity(random, facility, e.getKey(), e.getValue(), ym)));
                }
            }
        }
        return rows;
    }

    private static BigDecimal quantity(Random random, String facility, Category category, double base, YearMonth ym) {
        double seasonal = category == Category.ELECTRICITY ? ELECTRICITY_BY_MONTH[ym.getMonthValue() - 1] : 1.0;
        double noise = 1 + (random.nextDouble() * 2 - 1) * NOISE;
        double spike = SPIKES.getOrDefault(facility + "|" + category + "|" + ym.getYear() + "|" + ym.getMonthValue(), 1.0);
        return BigDecimal.valueOf(base * seasonal * YEAR_TREND.get(ym.getYear()) * noise * spike)
                .setScale(1, RoundingMode.HALF_UP);
    }
}
