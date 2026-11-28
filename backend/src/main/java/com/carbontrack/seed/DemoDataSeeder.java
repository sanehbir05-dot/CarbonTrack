package com.carbontrack.seed;

import com.carbontrack.activity.ActivityRecord;
import com.carbontrack.activity.ActivityRecordRepository;
import com.carbontrack.auth.User;
import com.carbontrack.auth.UserRepository;
import com.carbontrack.calculation.CalculationResult;
import com.carbontrack.calculation.EmissionCalculator;
import com.carbontrack.common.FacilityType;
import com.carbontrack.common.RecordSource;
import com.carbontrack.common.Role;
import com.carbontrack.company.Company;
import com.carbontrack.company.CompanyRepository;
import com.carbontrack.facility.Facility;
import com.carbontrack.facility.FacilityRepository;
import com.carbontrack.target.Target;
import com.carbontrack.target.TargetRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the fictional GreenSteel demo company once. Runs only when {@code app.seed.enabled=true}. */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    static final String ADMIN_EMAIL = "demo@carbontrack.in";
    static final String ANALYST_EMAIL = "analyst@carbontrack.in";
    private static final String PASSWORD = "Demo@1234";
    private static final int BATCH = 200;
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final CompanyRepository companies;
    private final UserRepository users;
    private final FacilityRepository facilities;
    private final TargetRepository targets;
    private final ActivityRecordRepository records;
    private final EmissionCalculator calculator;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(CompanyRepository companies, UserRepository users, FacilityRepository facilities,
                          TargetRepository targets, ActivityRecordRepository records,
                          EmissionCalculator calculator, PasswordEncoder encoder) {
        this.companies = companies;
        this.users = users;
        this.facilities = facilities;
        this.targets = targets;
        this.records = records;
        this.calculator = calculator;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.existsByEmail(ADMIN_EMAIL)) {
            log.info("Demo company already exists, skipping seed");
            return;
        }
        Company company = new Company();
        company.setName("GreenSteel Industries Ltd");
        company.setIndustry("Manufacturing");
        company.setBaselineYear(2023);
        companies.save(company);

        User admin = user(company, "Demo Admin", ADMIN_EMAIL, Role.ADMIN);
        user(company, "Demo Analyst", ANALYST_EMAIL, Role.ANALYST);

        Map<String, Facility> byName = createFacilities(company.getId());

        Target target = new Target();
        target.setCompanyId(company.getId());
        target.setName("20% by 2027");
        target.setBaselineYear(2023);
        target.setTargetYear(2027);
        target.setReductionPct(new BigDecimal("20.00"));
        targets.save(target);

        List<ActivityRecord> batch = new ArrayList<>();
        int total = 0;
        for (DemoDataGenerator.Row row : DemoDataGenerator.generate()) {
            batch.add(record(company.getId(), admin.getId(), byName.get(row.facility()), row));
            if (batch.size() == BATCH) {
                records.saveAll(batch);
                total += batch.size();
                batch.clear();
            }
        }
        records.saveAll(batch);
        log.info("Seeded demo company with {} activity records", total + batch.size());
    }

    private User user(Company company, String name, String email, Role role) {
        User u = new User();
        u.setCompany(company);
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setRole(role);
        return users.save(u);
    }

    private Map<String, Facility> createFacilities(Long companyId) {
        List<Facility> list = List.of(
                facility(companyId, "Pune Plant", "Pune", "Maharashtra", FacilityType.PLANT),
                facility(companyId, "Ludhiana Plant", "Ludhiana", "Punjab", FacilityType.PLANT),
                facility(companyId, "Gurugram HQ", "Gurugram", "Haryana", FacilityType.OFFICE),
                facility(companyId, "Chennai Warehouse", "Chennai", "Tamil Nadu", FacilityType.WAREHOUSE));
        return facilities.saveAll(list).stream().collect(Collectors.toMap(Facility::getName, Function.identity()));
    }

    private static Facility facility(Long companyId, String name, String city, String state, FacilityType type) {
        Facility f = new Facility();
        f.setCompanyId(companyId);
        f.setName(name);
        f.setCity(city);
        f.setState(state);
        f.setType(type);
        return f;
    }

    private ActivityRecord record(Long companyId, Long userId, Facility facility, DemoDataGenerator.Row row) {
        CalculationResult result = calculator.calculate(row.category(), row.quantity(), row.year());
        ActivityRecord r = new ActivityRecord();
        r.setCompanyId(companyId);
        r.setFacility(facility);
        r.setCategory(row.category());
        r.setScope(row.category().getScope());
        r.setQuantity(row.quantity());
        r.setUnit(row.category().getUnit());
        r.setYear(row.year());
        r.setMonth(row.month());
        r.setFactor(result.factor());
        r.setCo2eKg(result.co2eKg());
        r.setSource(RecordSource.SEED);
        r.setCreatedBy(userId);
        return r;
    }
}
