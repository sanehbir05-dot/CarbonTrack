package com.carbontrack.ai;

import com.carbontrack.activity.ActivityRecord;
import com.carbontrack.activity.ActivityRecordRepository;
import com.carbontrack.common.Category;
import com.carbontrack.dashboard.DashboardService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.math3.stat.descriptive.moment.StandardDeviation;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Flags records far from the usual quantity for the same facility and category (z-score). */
@Service
public class AnomalyService {

    static final int MIN_POINTS = 6;
    static final double MEDIUM_Z = 2.5;
    static final double HIGH_Z = 3.5;

    private record Group(Long facilityId, Category category) {
    }

    private final ActivityRecordRepository records;

    public AnomalyService(ActivityRecordRepository records) {
        this.records = records;
    }

    @Transactional(readOnly = true)
    public List<Anomaly> anomalies(Long companyId, Integer yearParam) {
        int year = yearParam != null ? yearParam : DashboardService.defaultYear();
        List<ActivityRecord> all = records.findAll(
                (root, q, cb) -> cb.equal(root.get("companyId"), companyId), Pageable.unpaged()).getContent();
        Map<Group, List<ActivityRecord>> groups = all.stream()
                .collect(Collectors.groupingBy(r -> new Group(r.getFacility().getId(), r.getCategory())));

        return groups.values().stream()
                .filter(g -> g.size() >= MIN_POINTS)
                .flatMap(g -> flag(g, year).stream())
                .sorted(Comparator.comparing((Anomaly a) -> a.zScore().abs()).reversed())
                .toList();
    }

    static List<Anomaly> flag(List<ActivityRecord> group, int year) {
        double[] values = group.stream().mapToDouble(r -> r.getQuantity().doubleValue()).toArray();
        double mean = java.util.Arrays.stream(values).average().orElse(0);
        double sd = new StandardDeviation(false).evaluate(values);
        if (sd == 0) {
            return List.of();
        }
        return group.stream().filter(r -> r.getYear() == year).map(r -> {
            double z = (r.getQuantity().doubleValue() - mean) / sd;
            return Math.abs(z) < MEDIUM_Z ? null : new Anomaly(r.getId(), r.getFacility().getId(),
                    r.getFacility().getName(), r.getCategory(), r.getYear(), r.getMonth(), r.getQuantity(),
                    r.getUnit(), scaled(mean, 3), scaled(z, 2), Math.abs(z) >= HIGH_Z ? "HIGH" : "MEDIUM");
        }).filter(java.util.Objects::nonNull).toList();
    }

    private static BigDecimal scaled(double v, int scale) {
        return BigDecimal.valueOf(v).setScale(scale, RoundingMode.HALF_UP);
    }
}
