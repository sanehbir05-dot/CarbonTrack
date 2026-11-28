package com.carbontrack.activity;

import com.carbontrack.activity.dto.ActivityDto;
import com.carbontrack.activity.dto.ActivityRequest;
import com.carbontrack.activity.dto.ActivitySummary;
import com.carbontrack.activity.dto.BulkDeleteRequest;
import com.carbontrack.activity.dto.UploadResult;
import com.carbontrack.common.BadRequestException;
import com.carbontrack.common.CurrentUser;
import com.carbontrack.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/activities")
public class ActivityController {

    private final ActivityService service;
    private final ActivityReportService reports;
    private final CsvImportService csvImport;
    private final CurrentUser currentUser;

    public ActivityController(ActivityService service, ActivityReportService reports, CsvImportService csvImport,
                              CurrentUser currentUser) {
        this.service = service;
        this.reports = reports;
        this.csvImport = csvImport;
        this.currentUser = currentUser;
    }

    /** Header: facilityName,category,quantity,year,month. Bad rows are reported, good rows are saved. */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResult upload(@RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }
        try (InputStream in = file.getInputStream()) {
            return csvImport.importCsv(currentUser.companyId(), currentUser.userId(), in);
        }
    }

    @GetMapping
    public PageResponse<ActivityDto> list(ActivityFilter filter,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return service.list(currentUser.companyId(), filter, page, size);
    }

    /** Count and total CO2e of everything the filters match, across all pages. */
    @GetMapping("/summary")
    public ActivitySummary summary(ActivityFilter filter) {
        return reports.summary(currentUser.companyId(), filter);
    }

    @GetMapping("/export")
    public void export(ActivityFilter filter, HttpServletResponse response) throws IOException {
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"activities.csv\"");
        reports.exportCsv(currentUser.companyId(), filter, response.getWriter());
    }

    @PostMapping("/bulk-delete")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Long> bulkDelete(@Valid @RequestBody BulkDeleteRequest req) {
        return Map.of("deleted", service.deleteAll(currentUser.companyId(), req.ids()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ActivityDto create(@Valid @RequestBody ActivityRequest req) {
        return service.create(currentUser.companyId(), currentUser.userId(), req);
    }

    @PutMapping("/{id}")
    public ActivityDto update(@PathVariable Long id, @Valid @RequestBody ActivityRequest req) {
        return service.update(currentUser.companyId(), id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(currentUser.companyId(), id);
    }
}
