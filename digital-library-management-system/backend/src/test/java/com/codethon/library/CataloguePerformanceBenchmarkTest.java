package com.codethon.library;

import com.codethon.library.book.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Benchmarks server-side OPAC search/pagination against 50,000+ physical copies.
 * Note: Executed on H2 MODE=MySQL; re-run against live MySQL 8 for production numbers.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CataloguePerformanceBenchmarkTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired BookService bookService;

    @Test
    void opacSearchUnder500msWith50000PhysicalCopies() {
        Long bookId = jdbc.queryForObject("SELECT MIN(id) FROM books", Long.class);
        long existing = jdbc.queryForObject("SELECT COUNT(*) FROM book_copies", Long.class);
        int toInsert = (int) Math.max(0, 50_000 - existing);

        List<Object[]> batch = new ArrayList<>(5000);
        for (int i = 1; i <= toInsert; i++) {
            batch.add(new Object[]{bookId, String.format("PERF-%06d", i), "GOOD", "AVAILABLE", "PERF-R1"});
            if (batch.size() == 5000) {
                jdbc.batchUpdate(
                        "INSERT INTO book_copies (book_id, accession_number, condition_status, circulation_status, shelf_location) VALUES (?, ?, ?, ?, ?)",
                        batch
                );
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            jdbc.batchUpdate(
                    "INSERT INTO book_copies (book_id, accession_number, condition_status, circulation_status, shelf_location) VALUES (?, ?, ?, ?, ?)",
                    batch
            );
        }

        long totalCopies = jdbc.queryForObject("SELECT COUNT(*) FROM book_copies", Long.class);
        assertThat(totalCopies).isGreaterThanOrEqualTo(50_000L);

        // Warm-up query
        bookService.search("Algorithms", null, null, false, true, PageRequest.of(0, 10));

        long t0 = System.nanoTime();
        var titleRes = bookService.search("Algorithms", null, null, false, true, PageRequest.of(0, 10));
        long titleMs = (System.nanoTime() - t0) / 1_000_000;

        long t1 = System.nanoTime();
        var isbnRes = bookService.search("9780262046305", null, null, false, false, PageRequest.of(0, 10));
        long isbnMs = (System.nanoTime() - t1) / 1_000_000;

        long t2 = System.nanoTime();
        var pageRes = bookService.search(null, null, null, false, false, PageRequest.of(4, 10));
        long pageMs = (System.nanoTime() - t2) / 1_000_000;

        System.out.printf("PERF_50K: totalCopies=%d | titleSearch=%dms (hits=%d) | isbnSearch=%dms (hits=%d) | page5=%dms (size=%d)%n",
                totalCopies, titleMs, titleRes.totalElements(), isbnMs, isbnRes.totalElements(), pageMs, pageRes.size());

        assertThat(titleRes.totalElements()).isGreaterThan(0);
        assertThat(isbnRes.totalElements()).isEqualTo(1);
        assertThat(titleMs).isLessThan(500L);
        assertThat(isbnMs).isLessThan(500L);
        assertThat(pageMs).isLessThan(500L);
    }
}
