package com.carbontrack.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.carbontrack.common.Category;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class DemoDataGeneratorTest {

    @Test
    void sameDataEveryRun() {
        assertEquals(DemoDataGenerator.generate(), DemoDataGenerator.generate());
    }

    @Test
    void coversEveryMonthFromJan2023ToOct2026ForEachSensiblePair() {
        List<DemoDataGenerator.Row> rows = DemoDataGenerator.generate();
        assertEquals(46 * 19, rows.size());
        assertTrue(rows.stream().noneMatch(r -> r.facility().equals("Gurugram HQ") && r.category() == Category.DIESEL));
    }

    @Test
    void quantitiesArePositive() {
        assertTrue(DemoDataGenerator.generate().stream().allMatch(r -> r.quantity().signum() > 0));
    }

    @Test
    void electricityPeaksInSummer() {
        double may = avg(2024, 5, Category.ELECTRICITY);
        double december = avg(2024, 12, Category.ELECTRICITY);
        assertTrue(may > december * 1.2);
    }

    @Test
    void exactlyThreeSpikesAllIn2025() {
        List<DemoDataGenerator.Row> rows = DemoDataGenerator.generate();
        List<DemoDataGenerator.Row> spikes = rows.stream().filter(r -> isSpike(r, rows)).toList();
        assertEquals(3, spikes.size());
        assertTrue(spikes.stream().allMatch(r -> r.year() == 2025));
    }

    private static boolean isSpike(DemoDataGenerator.Row r, List<DemoDataGenerator.Row> rows) {
        double mean = rows.stream().filter(o -> o.facility().equals(r.facility()) && o.category() == r.category()
                && o.year() == r.year() && o.month() != r.month())
                .mapToDouble(o -> o.quantity().doubleValue()).average().orElseThrow();
        return r.quantity().doubleValue() > mean * 1.8;
    }

    private static double avg(int year, int month, Category category) {
        return DemoDataGenerator.generate().stream()
                .filter(r -> r.year() == year && r.month() == month && r.category() == category)
                .map(DemoDataGenerator.Row::quantity).mapToDouble(BigDecimal::doubleValue).sum();
    }
}
