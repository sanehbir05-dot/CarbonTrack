package com.carbontrack.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.carbontrack.activity.ActivityRecord;
import com.carbontrack.common.Category;
import com.carbontrack.facility.Facility;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AnomalyServiceTest {

    private static List<ActivityRecord> group(double... quantities) {
        Facility f = new Facility();
        ReflectionTestUtils.setField(f, "id", 1L);
        f.setName("Pune Plant");
        List<ActivityRecord> list = new ArrayList<>();
        for (int i = 0; i < quantities.length; i++) {
            ActivityRecord r = new ActivityRecord();
            ReflectionTestUtils.setField(r, "id", (long) i + 1);
            r.setFacility(f);
            r.setCategory(Category.DIESEL);
            r.setUnit("litre");
            r.setQuantity(BigDecimal.valueOf(quantities[i]));
            r.setYear(2025);
            r.setMonth(i % 12 + 1);
            r.setYear(i < 12 ? 2025 : 2024);
            list.add(r);
        }
        return list;
    }

    @Test
    void flagsASpikeAsHigh() {
        double[] q = new double[30];
        java.util.Arrays.fill(q, 100);
        q[11] = 900;
        List<Anomaly> found = AnomalyService.flag(group(q), 2025);

        assertEquals(1, found.size());
        assertEquals(12, found.get(0).month());
        assertEquals("HIGH", found.get(0).severity());
    }

    @Test
    void steadyDataHasNoAnomalies() {
        assertTrue(AnomalyService.flag(group(100, 101, 99, 100, 102, 98, 100, 101), 2025).isEmpty());
        assertTrue(AnomalyService.flag(group(100, 100, 100, 100, 100, 100), 2025).isEmpty());
    }
}
