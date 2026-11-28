package com.carbontrack.activity;

import com.carbontrack.activity.dto.ActivitySummary;
import com.carbontrack.auth.User;
import com.carbontrack.auth.UserRepository;
import com.carbontrack.common.BadRequestException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only reports over the same filters as the activity list: totals and CSV export. */
@Service
public class ActivityReportService {

    static final int MAX_EXPORT_ROWS = 50_000;
    static final List<String> EXPORT_HEADER = List.of("id", "facilityName", "category", "scope", "quantity",
            "unit", "year", "month", "co2eKg", "factorValue", "factorSource", "source", "createdBy", "createdAt");

    private final EntityManager em;
    private final ActivityRecordRepository records;
    private final UserRepository users;

    public ActivityReportService(EntityManager em, ActivityRecordRepository records, UserRepository users) {
        this.em = em;
        this.records = records;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public ActivitySummary summary(Long companyId, ActivityFilter filter) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Object[]> q = cb.createQuery(Object[].class);
        Root<ActivityRecord> root = q.from(ActivityRecord.class);
        q.multiselect(cb.count(root), cb.sum(root.<BigDecimal>get("co2eKg")))
                .where(ActivitySpecs.matching(companyId, filter).toPredicate(root, q, cb));
        Object[] row = em.createQuery(q).getSingleResult();
        return new ActivitySummary((Long) row[0], row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1]);
    }

    /** Writes every matching record as CSV. The header is a superset of the upload header. */
    @Transactional(readOnly = true)
    public void exportCsv(Long companyId, ActivityFilter filter, Writer out) throws IOException {
        var spec = ActivitySpecs.matching(companyId, filter);
        if (records.count(spec) > MAX_EXPORT_ROWS) {
            throw new BadRequestException("Too many records to export. Narrow the filters to " + MAX_EXPORT_ROWS
                    + " rows or fewer");
        }
        List<ActivityRecord> rows = records.findAll(spec, PageRequest.of(0, MAX_EXPORT_ROWS,
                ActivitySpecs.sort(filter))).getContent();
        Map<Long, String> names = users.findAllById(rows.stream().map(ActivityRecord::getCreatedBy)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        try (CSVPrinter csv = new CSVPrinter(out, CSVFormat.DEFAULT)) {
            csv.printRecord(EXPORT_HEADER);
            for (ActivityRecord r : rows) {
                csv.printRecord(r.getId(), safe(r.getFacility().getName()), r.getCategory(), r.getScope(),
                        r.getQuantity().toPlainString(), r.getUnit(), r.getYear(), r.getMonth(),
                        r.getCo2eKg().toPlainString(), r.getFactor().getValueKgCo2ePerUnit().toPlainString(),
                        safe(r.getFactor().getSource()), r.getSource(), safe(names.getOrDefault(r.getCreatedBy(), "")),
                        r.getCreatedAt());
            }
        }
    }

    /** Stops spreadsheet apps from running a text cell that starts with a formula character. */
    private static String safe(String value) {
        return !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
    }
}
