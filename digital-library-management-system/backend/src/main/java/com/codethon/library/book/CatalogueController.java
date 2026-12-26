package com.codethon.library.book;

import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.CopyStatus;
import com.codethon.library.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Catalogue — Books, Authors, Categories & Copies")
public class CatalogueController {

    private final BookService bookService;
    private final AuthorService authorService;
    private final CategoryService categoryService;

    public CatalogueController(BookService bookService, AuthorService authorService, CategoryService categoryService) {
        this.bookService = bookService;
        this.authorService = authorService;
        this.categoryService = categoryService;
    }

    // --- Public/Member OPAC read endpoints (authenticated) ---
    @GetMapping("/api/v1/books")
    @Operation(summary = "Search and browse OPAC catalogue (default 10 items/page)")
    public PageResponse<BookSummaryDto> searchBooks(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long authorId,
            @RequestParam(defaultValue = "false") boolean newArrivals,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "title") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        String field = "publicationYear".equalsIgnoreCase(sortBy) ? "publicationYear"
                : "createdAt".equalsIgnoreCase(sortBy) ? "createdAt" : "title";
        Sort.Direction dir = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        int cappedSize = Math.min(Math.max(size, 1), 100);
        return bookService.search(q, categoryId, authorId, newArrivals, availableOnly,
                PageRequest.of(Math.max(page, 0), cappedSize, Sort.by(dir, field)));
    }

    @GetMapping("/api/v1/books/new-arrivals")
    @Operation(summary = "List books added within the last 30 days")
    public List<BookSummaryDto> newArrivals() {
        return bookService.getNewArrivals();
    }

    @GetMapping("/api/v1/books/{id}")
    @Operation(summary = "Get full book details and physical copies")
    public BookDetailDto getBook(@PathVariable Long id) {
        return bookService.getBookDetail(id);
    }

    @GetMapping("/api/v1/authors")
    public PageResponse<AuthorDto> listAuthors(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return authorService.search(q, PageRequest.of(page, Math.min(size, 200), Sort.by("name")));
    }

    @GetMapping("/api/v1/categories")
    public PageResponse<CategoryDto> listCategories(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return categoryService.search(q, PageRequest.of(page, Math.min(size, 200), Sort.by("name")));
    }

    // --- Librarian / Admin catalogue management ---
    @PostMapping("/api/v1/librarian/books")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<BookSummaryDto> createBook(
            @Valid @RequestBody BookRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createBook(request, principal.getId()));
    }

    @PutMapping("/api/v1/librarian/books/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public BookSummaryDto updateBook(
            @PathVariable Long id,
            @Valid @RequestBody BookRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return bookService.updateBook(id, request, principal.getId());
    }

    @DeleteMapping("/api/v1/librarian/books/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<Void> deleteBook(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal principal) {
        bookService.deleteBook(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/librarian/copies")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<CopyDto> listCopies(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) CopyStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return bookService.searchCopies(bookId, status, q, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("accessionNumber")));
    }

    @GetMapping("/api/v1/librarian/copies/by-accession/{accessionNumber}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public CopyDto copyByAccession(@PathVariable String accessionNumber) {
        return bookService.getCopyByAccession(accessionNumber);
    }

    @PostMapping("/api/v1/librarian/copies")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<CopyDto> createCopy(
            @Valid @RequestBody CreateCopyRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createCopy(request, principal.getId()));
    }

    @PostMapping("/api/v1/librarian/copies/bulk")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Add multiple AVAILABLE physical copies with unique auto-generated accession numbers")
    public ResponseEntity<List<CopyDto>> createCopiesBulk(
            @Valid @RequestBody BulkCreateCopiesRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookService.createCopiesBulk(request, principal.getId()));
    }

    @PutMapping("/api/v1/librarian/copies/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public CopyDto updateCopy(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCopyRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return bookService.updateCopy(id, request, principal.getId());
    }

    @PostMapping("/api/v1/librarian/copies/{id}/retire")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Safely retire an eligible physical copy (preserves accession history)")
    public CopyDto retireCopy(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return bookService.retireCopy(id, principal.getId());
    }

    @PutMapping("/api/v1/librarian/books/{id}/inventory")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    @Operation(summary = "Adjust active physical copy quantity (adds new AVAILABLE copies or safely retires eligible AVAILABLE copies)")
    public InventoryAdjustmentResultDto adjustInventory(
            @PathVariable Long id,
            @Valid @RequestBody AdjustInventoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return bookService.adjustInventory(id, request, principal.getId());
    }

    @PostMapping("/api/v1/librarian/authors")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<AuthorDto> createAuthor(@Valid @RequestBody AuthorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authorService.create(request));
    }

    @PutMapping("/api/v1/librarian/authors/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public AuthorDto updateAuthor(@PathVariable Long id, @Valid @RequestBody AuthorRequest request) {
        return authorService.update(id, request);
    }

    @DeleteMapping("/api/v1/librarian/authors/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<Void> deleteAuthor(@PathVariable Long id) {
        authorService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/librarian/categories")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<CategoryDto> createCategory(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(request));
    }

    @PutMapping("/api/v1/librarian/categories/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public CategoryDto updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return categoryService.update(id, request);
    }

    @DeleteMapping("/api/v1/librarian/categories/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
