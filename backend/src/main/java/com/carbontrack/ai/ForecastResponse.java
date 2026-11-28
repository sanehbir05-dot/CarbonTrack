package com.carbontrack.ai;

import java.math.BigDecimal;
import java.util.List;

public record ForecastResponse(String method, List<Point> history, List<Band> forecast) {

    public record Point(int year, int month, BigDecimal totalKg) {
    }

    public record Band(int year, int month, BigDecimal totalKg, BigDecimal lowerKg, BigDecimal upperKg) {
    }
}
