package com.carbontrack.activity;

import com.carbontrack.activity.dto.ActivityDto;
import com.carbontrack.activity.dto.ActivityRequest;
import com.carbontrack.calculation.CalculationResult;
import com.carbontrack.calculation.EmissionCalculator;
import com.carbontrack.common.BadRequestException;
import com.carbontrack.common.Category;
import com.carbontrack.common.NotFoundException;
import com.carbontrack.common.PageResponse;
import com.carbontrack.common.RecordSource;
import com.carbontrack.company.Company;
import com.carbontrack.company.CompanyRepository;
import com.carbontrack.facility.Facility;
import com.carbontrack.facility.FacilityService;
import com.carbontrack.auth.User;
import com.carbontrack.auth.UserRepository;
import java.time.Year;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Every method takes the caller's companyId. It never comes from the request body. */
@Service
public class ActivityService {

    static final int MIN_YEAR = 2000;
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_BULK_DELETE = 500;

    private final ActivityRecordRepository records;
    private final FacilityService facilities;
    private final EmissionCalculator calculator;
    private final CompanyRepository companies;
    private final UserRepository users;

    public ActivityService(ActivityRecordRepository records, FacilityService facilities,
                           EmissionCalculator calculator, CompanyRepository companies, UserRepository users) {
        this.records = records;
        this.facilities = facilities;
        this.calculator = calculator;
        this.companies = companies;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityDto> list(Long companyId, ActivityFilter filter, int page, int size) {
        if (page < 0) {
            throw new BadRequestException("page must be 0 or more");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (filter.sort() != null && !ActivitySpecs.isSortable(filter.sort())) {
            throw new BadRequestException("sort must be one of period, facility, category, scope, quantity, co2e, "
                    + "source, created");
        }
        Page<ActivityRecord> result = records.findAll(ActivitySpecs.matching(companyId, filter),
                PageRequest.of(page, size, ActivitySpecs.sort(filter)));
        Map<Long, String> names = creatorNames(result.getContent());
        return PageResponse.from(result, r -> ActivityDto.from(r, names.get(r.getCreatedBy())));
    }

    private Map<Long, String> creatorNames(List<ActivityRecord> rows) {
        Set<Long> ids = rows.stream().map(ActivityRecord::getCreatedBy).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, User::getName));
    }

    @Transactional
    public ActivityDto create(Long companyId, Long userId, ActivityRequest req) {
        return create(companyId, userId, req, RecordSource.MANUAL);
    }

    /** Same as a manual create, but records where the row came from (for example CSV). */
    @Transactional
    public ActivityDto create(Long companyId, Long userId, ActivityRequest req, RecordSource source) {
        ActivityRecord r = new ActivityRecord();
        r.setCompanyId(companyId);
        r.setSource(source);
        r.setCreatedBy(userId);
        fill(r, companyId, req);
        records.saveAndFlush(r);
        ensureBaselineYear(companyId);
        return ActivityDto.from(r);
    }

    /**
     * Fast path for CSV import. The caller has already taken {@code facility} from the company's own
     * facility list, so it is not looked up again, and it calls {@link #ensureBaselineYear} once at the end
     * instead of after every row. Validation and calculation are the same as for a manual record.
     */
    @Transactional
    public ActivityDto createForImport(Long companyId, Long userId, Facility facility, ActivityRequest req) {
        ActivityRecord r = new ActivityRecord();
        r.setCompanyId(companyId);
        r.setSource(RecordSource.CSV);
        r.setCreatedBy(userId);
        fillWith(r, facility, req);
        records.saveAndFlush(r);
        return ActivityDto.from(r);
    }

    @Transactional
    public ActivityDto update(Long companyId, Long id, ActivityRequest req) {
        ActivityRecord r = find(companyId, id);
        fill(r, companyId, req);
        records.saveAndFlush(r);
        ensureBaselineYear(companyId);
        return ActivityDto.from(r);
    }

    @Transactional
    public void delete(Long companyId, Long id) {
        records.delete(find(companyId, id));
    }

    /** Deletes the given records that belong to the company and returns how many were removed. */
    @Transactional
    public long deleteAll(Long companyId, List<Long> ids) {
        if (ids.size() > MAX_BULK_DELETE) {
            throw new BadRequestException("Select at most " + MAX_BULK_DELETE + " records at a time");
        }
        return records.deleteByCompanyIdAndIdIn(companyId, ids);
    }

    private ActivityRecord find(Long companyId, Long id) {
        return records.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Activity record not found"));
    }

    /** Validates, derives unit and scope from the category, and (re)calculates the emission. */
    private void fill(ActivityRecord r, Long companyId, ActivityRequest req) {
        validateYear(req.year());   // checked before the facility, so the error order is stable
        fillWith(r, facilities.getOwned(companyId, req.facilityId()), req);
    }

    private static void validateYear(int year) {
        int maxYear = Year.now().getValue();
        if (year < MIN_YEAR || year > maxYear) {
            throw new BadRequestException("year must be between " + MIN_YEAR + " and " + maxYear);
        }
    }

    private void fillWith(ActivityRecord r, Facility facility, ActivityRequest req) {
        validateYear(req.year());
        CalculationResult calc = calculator.calculate(req.category(), req.quantity(), req.year());

        r.setFacility(facility);
        r.setCategory(req.category());
        r.setScope(req.category().getScope());
        r.setUnit(req.category().getUnit());
        r.setQuantity(req.quantity());
        r.setYear(req.year());
        r.setMonth(req.month());
        r.setFactor(calc.factor());
        r.setCo2eKg(calc.co2eKg());
    }

    /** Keys of the company's existing records, for CSV duplicate detection. */
    @Transactional(readOnly = true)
    public Set<RecordKey> existingKeys(Long companyId) {
        return new HashSet<>(records.findAllKeys(companyId));
    }

    /** If the company has no baseline year yet, use the earliest year that has data. */
    @Transactional
    public void ensureBaselineYear(Long companyId) {
        Company company = companies.findById(companyId)
                .orElseThrow(() -> new NotFoundException("Company not found"));
        if (company.getBaselineYear() == null) {
            Integer earliest = records.findMinYear(companyId);
            if (earliest != null) {
                company.setBaselineYear(earliest);
            }
        }
    }
}
