package com.codethon.library.report;

import com.codethon.library.report.ReportService.*;
import com.codethon.library.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@Tag(name = "Dashboards & Reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/api/v1/members/dashboard")
    @PreAuthorize("hasRole('MEMBER')")
    public MemberDashboardDto memberDashboard(@AuthenticationPrincipal UserPrincipal principal) {
        return reportService.memberDashboard(principal.getId());
    }

    @GetMapping("/api/v1/librarian/dashboard")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public LibrarianDashboardDto librarianDashboard() {
        return reportService.librarianDashboard();
    }

    @GetMapping("/api/v1/admin/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminDashboardDto adminDashboard() {
        return reportService.adminDashboard();
    }

    @GetMapping("/api/v1/librarian/reports/most-borrowed")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Most-borrowed book titles within a date range")
    public List<MostBorrowedDto> mostBorrowed(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return reportService.mostBorrowed(fromDate, toDate, limit);
    }

    @GetMapping("/api/v1/librarian/reports/no-dues/{collegeId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Check member no-dues clearance status")
    public NoDuesDto noDues(@PathVariable String collegeId) {
        return reportService.noDuesCheck(collegeId);
    }

    @GetMapping("/api/v1/admin/reports/most-borrowed")
    @PreAuthorize("hasRole('ADMIN')")
    public List<MostBorrowedDto> adminMostBorrowed(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "10") int limit
    ) {
        return reportService.mostBorrowed(fromDate, toDate, limit);
    }
}
