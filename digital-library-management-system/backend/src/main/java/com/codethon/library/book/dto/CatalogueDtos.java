package com.codethon.library.book.dto;

import com.codethon.library.domain.CopyCondition;
import com.codethon.library.domain.CopyStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

public final class CatalogueDtos {

    private CatalogueDtos() {}

    public record AuthorDto(Long id, String name, String biography, long bookCount) {}

    public record AuthorRequest(
            @NotBlank(message = "Author name is required") @Size(max = 160) String name,
            @Size(max = 1000) String biography
    ) {}

    public record CategoryDto(Long id, String name, String description, long bookCount) {}

    public record CategoryRequest(
            @NotBlank(message = "Category name is required") @Size(max = 120) String name,
            @Size(max = 500) String description
    ) {}

    public record BookSummaryDto(
            Long id,
            String isbn13,
            String title,
            String edition,
            String publisher,
            Integer publicationYear,
            String language,
            String shelfLocation,
            String description,
            String coverImageUrl,
            List<AuthorDto> authors,
            List<CategoryDto> categories,
            long totalCopies,
            long availableCopies,
            long onLoanCopies,
            long reservedCopies,
            long lostCopies,
            long damagedCopies,
            long retiredCopies,
            LocalDateTime createdAt
    ) {}

    public record BookDetailDto(
            BookSummaryDto book,
            List<CopyDto> copies
    ) {}

    public record BookRequest(
            @Pattern(regexp = "^$|^[0-9]{13}$", message = "ISBN-13 must be exactly 13 digits")
            String isbn13,
            @NotBlank(message = "Title is required") @Size(max = 255) String title,
            @Size(max = 60) String edition,
            @Size(max = 160) String publisher,
            @Min(1400) @Max(2100) Integer publicationYear,
            @Size(max = 60) String language,
            @Size(max = 80) String shelfLocation,
            @Size(max = 4000) String description,
            @Size(max = 500) String coverImageUrl,
            Set<Long> authorIds,
            Set<Long> categoryIds,
            @Min(value = 0, message = "Initial copies cannot be negative")
            @Max(value = 100, message = "At most 100 physical copies can be created at once")
            Integer initialCopies,
            @Size(max = 30) String accessionPrefix
    ) {}

    public record CopyDto(
            Long id,
            Long bookId,
            String bookTitle,
            String isbn13,
            String accessionNumber,
            LocalDate acquisitionDate,
            CopyCondition conditionStatus,
            CopyStatus circulationStatus,
            String shelfLocation,
            String notes,
            LocalDateTime updatedAt
    ) {}

    public record CreateCopyRequest(
            @NotNull(message = "Book ID is required") Long bookId,
            @NotBlank(message = "Accession number is required") @Size(max = 60) String accessionNumber,
            LocalDate acquisitionDate,
            CopyCondition conditionStatus,
            CopyStatus circulationStatus,
            @Size(max = 80) String shelfLocation,
            @Size(max = 500) String notes
    ) {}

    public record BulkCreateCopiesRequest(
            @NotNull(message = "Book ID is required") Long bookId,
            @Min(value = 1, message = "Add at least 1 physical copy")
            @Max(value = 100, message = "At most 100 copies can be added in one batch")
            int count,
            @Size(max = 30) String accessionPrefix,
            LocalDate acquisitionDate,
            @Size(max = 80) String shelfLocation,
            @Size(max = 500) String notes
    ) {}

    public record UpdateCopyRequest(
            @Size(max = 60) String accessionNumber,
            CopyCondition conditionStatus,
            CopyStatus circulationStatus,
            @Size(max = 80) String shelfLocation,
            @Size(max = 500) String notes
    ) {}

    public record AdjustInventoryRequest(
            @NotNull(message = "Target quantity is required")
            @Min(value = 0, message = "Target quantity cannot be negative")
            @Max(value = 500, message = "Target quantity cannot exceed 500 active copies")
            Integer targetQuantity,
            @Size(max = 30) String accessionPrefix,
            @Size(max = 80) String shelfLocation,
            @Size(max = 500) String notes,
            List<Long> copyIdsToRetire
    ) {}

    public record InventoryAdjustmentResultDto(
            BookSummaryDto book,
            int previousActiveQuantity,
            int newActiveQuantity,
            int addedCount,
            int retiredCount,
            List<String> addedAccessionNumbers,
            List<String> retiredAccessionNumbers
    ) {}
}
