package com.carbontrack.activity.dto;

import java.math.BigDecimal;

/** Totals for every record matching a filter, not just the current page. */
public record ActivitySummary(long count, BigDecimal totalCo2eKg) {
}
