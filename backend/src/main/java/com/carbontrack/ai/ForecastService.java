package com.carbontrack.ai;

import com.carbontrack.common.BadRequestException;
import com.carbontrack.dashboard.DashboardRepository.MonthTotal;
import com.carbontrack.dashboard.DashboardService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.math3.stat.descriptive.moment.StandardDeviation;
import org.apache.commons.math3.stat.regression.SimpleRegression;
import org.springframework.stereotype.Service;

/** Linear trend on the monthly totals, multiplied by a seasonal index for each calendar month. */
@Service
public class ForecastService {

    static final String METHOD = "LINEAR_TREND_SEASONAL";
    static final int MIN_MONTHS = 12;
    static final int MAX_FORECAST_MONTHS = 12;
    private static final double Z_95 = 1.96;

    private final DashboardService dashboard;

    public ForecastService(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    public ForecastResponse forecast(Long companyId, int months) {
        int horizon = Math.max(1, Math.min(MAX_FORECAST_MONTHS, months));
        YearMonth thisMonth = YearMonth.now();
        List<MonthTotal> history = dashboard.monthlyTotals(companyId).stream()
                .filter(m -> YearMonth.of(m.year(), m.month()).isBefore(thisMonth)) // complete months only
                .toList();
        if (history.size() < MIN_MONTHS) {
            throw new BadRequestException("At least " + MIN_MONTHS + " months of data are needed to forecast");
        }
        return compute(history, horizon);
    }

    static ForecastResponse compute(List<MonthTotal> history, int horizon) {
        SimpleRegression trend = new SimpleRegression();
        history.forEach(m -> trend.addData(index(m.year(), m.month()), m.kg().doubleValue()));

        double[] ratioSum = new double[13];
        int[] ratioCount = new int[13];
        for (MonthTotal m : history) {
            double fitted = trend.predict(index(m.year(), m.month()));
            if (fitted > 0) {
                ratioSum[m.month()] += m.kg().doubleValue() / fitted;
                ratioCount[m.month()]++;
            }
        }
        double[] seasonal = new double[13];
        for (int month = 1; month <= 12; month++) {
            seasonal[month] = ratioCount[month] == 0 ? 1.0 : ratioSum[month] / ratioCount[month];
        }

        double[] residuals = history.stream()
                .mapToDouble(m -> m.kg().doubleValue() - trend.predict(index(m.year(), m.month())) * seasonal[m.month()])
                .toArray();
        double margin = Z_95 * new StandardDeviation().evaluate(residuals);

        MonthTotal last = history.get(history.size() - 1);
        YearMonth ym = YearMonth.of(last.year(), last.month());
        List<ForecastResponse.Band> bands = new ArrayList<>();
        for (int i = 0; i < horizon; i++) {
            ym = ym.plusMonths(1);
            double value = Math.max(0, trend.predict(index(ym.getYear(), ym.getMonthValue())) * seasonal[ym.getMonthValue()]);
            bands.add(new ForecastResponse.Band(ym.getYear(), ym.getMonthValue(), kg(value),
                    kg(Math.max(0, value - margin)), kg(value + margin)));
        }
        return new ForecastResponse(METHOD,
                history.stream().map(m -> new ForecastResponse.Point(m.year(), m.month(), m.kg())).toList(), bands);
    }

    private static double index(int year, int month) {
        return year * 12.0 + month;
    }

    private static BigDecimal kg(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP);
    }
}
