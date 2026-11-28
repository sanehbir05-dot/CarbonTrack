package com.carbontrack.ai;

import com.carbontrack.common.Category;
import java.math.BigDecimal;

public record Anomaly(Long activityId, Long facilityId, String facilityName, Category category, int year, int month,
                      BigDecimal quantity, String unit, BigDecimal expectedQuantity, BigDecimal zScore,
                      String severity) {
}
