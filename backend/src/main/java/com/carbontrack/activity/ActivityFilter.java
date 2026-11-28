package com.carbontrack.activity;

import com.carbontrack.common.Category;
import com.carbontrack.common.RecordSource;
import com.carbontrack.common.Scope;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;

/** Optional list filters and sort. Every field may be null, which means "no restriction". */
public record ActivityFilter(Long facilityId, Category category, Integer year, Scope scope, RecordSource source,
                             @DateTimeFormat(pattern = "yyyy-MM") YearMonth from,
                             @DateTimeFormat(pattern = "yyyy-MM") YearMonth to, Long createdBy, String q, String sort, String dir) {

    /** The three filters the page has always had. */
    public static ActivityFilter of(Long facilityId, Category category, Integer year) {
        return new ActivityFilter(facilityId, category, year, null, null, null, null, null, null, null, null);
    }
}
