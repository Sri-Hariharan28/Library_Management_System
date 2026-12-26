package com.codethon.library.book;

import com.codethon.library.book.dto.CatalogueDtos.*;
import com.codethon.library.common.AuditService;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.CopyCondition;
import com.codethon.library.domain.CopyStatus;
import com.codethon.library.domain.LoanStatus;
import com.codethon.library.entity.Author;
import com.codethon.library.entity.Book;
import com.codethon.library.entity.BookCopy;
import com.codethon.library.entity.Category;
import com.codethon.library.entity.User;
import com.codethon.library.exception.BusinessRuleException;
import com.codethon.library.exception.ConflictException;
import com.codethon.library.exception.ResourceNotFoundException;
import com.codethon.library.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BookService {

    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final LoanRepository loanRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public BookService(
            BookRepository bookRepository,
            BookCopyRepository copyRepository,
            AuthorRepository authorRepository,
            CategoryRepository categoryRepository,
            LoanRepository loanRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.bookRepository = bookRepository;
        this.copyRepository = copyRepository;
        this.authorRepository = authorRepository;
        this.categoryRepository = categoryRepository;
        this.loanRepository = loanRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BookSummaryDto> search(
            String q,
            Long categoryId,
            Long authorId,
            boolean newArrivalsOnly,
            boolean availableOnly,
            Pageable pageable
    ) {
        LocalDateTime since = newArrivalsOnly ? LocalDateTime.now().minusDays(30) : null;
        Page<Book> page = bookRepository.searchCatalogue(
                q == null ? null : q.trim(),
                categoryId,
                authorId,
                since,
                availableOnly,
                pageable
        );
        List<Long> bookIds = page.getContent().stream().map(Book::getId).toList();
        Map<Long, long[]> counts = loadCopyCounts(bookIds);
        return PageResponse.from(page, b -> toSummary(b, counts.getOrDefault(b.getId(), emptyCounts())));
    }

    @Transactional(readOnly = true)
    public List<BookSummaryDto> getNewArrivals() {
        List<Book> books = bookRepository.findTop8ByCreatedAtGreaterThanEqualOrderByCreatedAtDesc(
                LocalDateTime.now().minusDays(30));
        Map<Long, long[]> counts = loadCopyCounts(books.stream().map(Book::getId).toList());
        return books.stream().map(b -> toSummary(b, counts.getOrDefault(b.getId(), emptyCounts()))).toList();
    }

    @Transactional(readOnly = true)
    public BookDetailDto getBookDetail(Long id) {
        Book b = bookRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + id));
        List<BookCopy> copies = copyRepository.findByBookIdOrderByAccessionNumberAsc(id);
        long[] counts = computeCounts(copies);
        return new BookDetailDto(
                toSummary(b, counts),
                copies.stream().map(this::toCopyDto).toList()
        );
    }

    @Transactional
    public BookSummaryDto createBook(BookRequest req, Long actorId) {
        String isbn = normalizeIsbn(req.isbn13());
        if (isbn != null && bookRepository.existsByIsbn13(isbn)) {
            throw new ConflictException("A book with ISBN-13 " + isbn + " already exists.");
        }
        Book b = new Book();
        applyBookFields(b, req, isbn);
        Book saved = bookRepository.save(b);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "BOOK_CREATED", "BOOK", String.valueOf(saved.getId()), "Created title: " + saved.getTitle());

        int initialCopies = req.initialCopies() != null ? req.initialCopies() : 0;
        if (initialCopies > 0) {
            createCopiesInternal(saved, initialCopies, req.accessionPrefix(), LocalDate.now(), saved.getShelfLocation(), "Initial stock on book creation", actor);
        }
        List<BookCopy> copies = copyRepository.findByBookIdOrderByAccessionNumberAsc(saved.getId());
        return toSummary(saved, computeCounts(copies));
    }

    @Transactional
    public BookSummaryDto updateBook(Long id, BookRequest req, Long actorId) {
        Book b = bookRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + id));
        String isbn = normalizeIsbn(req.isbn13());
        if (isbn != null && !isbn.equals(b.getIsbn13()) && bookRepository.existsByIsbn13(isbn)) {
            throw new ConflictException("A book with ISBN-13 " + isbn + " already exists.");
        }
        applyBookFields(b, req, isbn);
        Book saved = bookRepository.save(b);
        List<BookCopy> copies = copyRepository.findByBookIdOrderByAccessionNumberAsc(id);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "BOOK_UPDATED", "BOOK", String.valueOf(saved.getId()), "Updated title: " + saved.getTitle());
        return toSummary(saved, computeCounts(copies));
    }

    @Transactional
    public void deleteBook(Long id, Long actorId) {
        Book b = bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + id));
        if (loanRepository.existsByCopyBookIdAndStatus(id, LoanStatus.ACTIVE)
                || copyRepository.existsByBookIdAndCirculationStatus(id, CopyStatus.ON_LOAN)) {
            throw new BusinessRuleException("Cannot delete a book title while any physical copy is currently on loan.");
        }
        if (copyRepository.countByBookId(id) > 0) {
            throw new BusinessRuleException("Remove or archive physical copies before deleting this book title.");
        }
        bookRepository.delete(b);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "BOOK_DELETED", "BOOK", String.valueOf(id), "Deleted title: " + b.getTitle());
    }

    @Transactional(readOnly = true)
    public PageResponse<CopyDto> searchCopies(Long bookId, CopyStatus status, String q, Pageable pageable) {
        return PageResponse.from(copyRepository.searchCopies(bookId, status, q == null ? null : q.trim(), pageable), this::toCopyDto);
    }

    @Transactional(readOnly = true)
    public CopyDto getCopyByAccession(String accessionNumber) {
        BookCopy c = copyRepository.findByAccessionNumberIgnoreCase(accessionNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Copy not found for accession number: " + accessionNumber));
        return toCopyDto(c);
    }

    @Transactional
    public CopyDto createCopy(CreateCopyRequest req, Long actorId) {
        String acc = req.accessionNumber().trim().toUpperCase();
        if (copyRepository.existsByAccessionNumberIgnoreCase(acc)) {
            throw new ConflictException("Accession number already exists: " + acc);
        }
        Book book = bookRepository.findById(req.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + req.bookId()));
        BookCopy c = new BookCopy();
        c.setBook(book);
        c.setAccessionNumber(acc);
        c.setAcquisitionDate(req.acquisitionDate() != null ? req.acquisitionDate() : LocalDate.now());
        c.setConditionStatus(req.conditionStatus() != null ? req.conditionStatus() : CopyCondition.GOOD);
        CopyStatus initialStatus = req.circulationStatus() != null ? req.circulationStatus() : CopyStatus.AVAILABLE;
        if (initialStatus == CopyStatus.ON_LOAN || initialStatus == CopyStatus.RESERVED || initialStatus == CopyStatus.RETIRED) {
            throw new BusinessRuleException("New copies cannot start as ON_LOAN, RESERVED, or RETIRED. Use AVAILABLE, DAMAGED, or LOST.");
        }
        c.setCirculationStatus(initialStatus);
        c.setShelfLocation(req.shelfLocation() != null && !req.shelfLocation().isBlank()
                ? req.shelfLocation().trim() : book.getShelfLocation());
        c.setNotes(req.notes());
        BookCopy saved = copyRepository.save(c);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "COPY_CREATED", "BOOK_COPY", String.valueOf(saved.getId()),
                "Added copy " + saved.getAccessionNumber() + " to book " + book.getTitle());
        return toCopyDto(saved);
    }

    @Transactional
    public List<CopyDto> createCopiesBulk(BulkCreateCopiesRequest req, Long actorId) {
        Book book = bookRepository.findById(req.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + req.bookId()));
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        List<BookCopy> created = createCopiesInternal(
                book,
                req.count(),
                req.accessionPrefix(),
                req.acquisitionDate() != null ? req.acquisitionDate() : LocalDate.now(),
                req.shelfLocation() != null && !req.shelfLocation().isBlank() ? req.shelfLocation().trim() : book.getShelfLocation(),
                req.notes(),
                actor
        );
        return created.stream().map(this::toCopyDto).toList();
    }

    private List<BookCopy> createCopiesInternal(
            Book book, int count, String rawPrefix, LocalDate acquisitionDate, String shelfLocation, String notes, User actor
    ) {
        if (count < 1 || count > 100) {
            throw new BusinessRuleException("Copy count must be between 1 and 100.");
        }
        String prefix = normalizeAccessionPrefix(rawPrefix);
        long nextSeq = computeNextSequence(prefix);
        List<BookCopy> batch = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String acc;
            do {
                acc = String.format("%s%05d", prefix, nextSeq++);
            } while (copyRepository.existsByAccessionNumberIgnoreCase(acc));
            BookCopy c = new BookCopy();
            c.setBook(book);
            c.setAccessionNumber(acc);
            c.setAcquisitionDate(acquisitionDate);
            c.setConditionStatus(CopyCondition.GOOD);
            c.setCirculationStatus(CopyStatus.AVAILABLE);
            c.setShelfLocation(shelfLocation);
            c.setNotes(notes);
            batch.add(copyRepository.save(c));
        }
        auditService.record(actor, "COPIES_BULK_CREATED", "BOOK", String.valueOf(book.getId()),
                "Added " + count + " AVAILABLE copies (" + batch.get(0).getAccessionNumber()
                        + " .. " + batch.get(batch.size() - 1).getAccessionNumber() + ") to " + book.getTitle());
        return batch;
    }

    private String normalizeAccessionPrefix(String rawPrefix) {
        if (rawPrefix == null || rawPrefix.isBlank()) return "LIB-";
        String cleaned = rawPrefix.trim().toUpperCase().replaceAll("[^A-Z0-9-]", "");
        if (cleaned.isEmpty()) return "LIB-";
        return cleaned.endsWith("-") ? cleaned : cleaned + "-";
    }

    private long computeNextSequence(String prefix) {
        long max = prefix.equals("LIB-") ? 1000L : 0L;
        for (String existing : copyRepository.findAccessionNumbersByPrefix(prefix)) {
            if (existing != null && existing.length() > prefix.length()) {
                String tail = existing.substring(prefix.length());
                if (tail.matches("\\d+")) {
                    try {
                        long val = Long.parseLong(tail);
                        if (val > max) max = val;
                    } catch (NumberFormatException ignored) { /* skip non-numeric suffix */ }
                }
            }
        }
        return max + 1L;
    }

    @Transactional
    public CopyDto updateCopy(Long id, UpdateCopyRequest req, Long actorId) {
        BookCopy c = copyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + id));
        boolean hasActiveLoan = loanRepository.existsByCopyIdAndStatus(id, LoanStatus.ACTIVE);

        if (req.accessionNumber() != null && !req.accessionNumber().isBlank()) {
            String newAcc = req.accessionNumber().trim().toUpperCase();
            if (!newAcc.equalsIgnoreCase(c.getAccessionNumber())) {
                if (hasActiveLoan) {
                    throw new BusinessRuleException("Cannot change accession number while an active loan exists.");
                }
                if (copyRepository.existsByAccessionNumberIgnoreCase(newAcc)) {
                    throw new ConflictException("Accession number already exists: " + newAcc);
                }
                c.setAccessionNumber(newAcc);
            }
        }
        if (req.circulationStatus() != null && req.circulationStatus() != c.getCirculationStatus()) {
            if (hasActiveLoan || c.getCirculationStatus() == CopyStatus.ON_LOAN) {
                throw new BusinessRuleException("Cannot change circulation status while a copy is ON_LOAN. Process return or lost/damaged workflow first.");
            }
            if (c.getCirculationStatus() == CopyStatus.RESERVED
                    && req.circulationStatus() != CopyStatus.LOST
                    && req.circulationStatus() != CopyStatus.DAMAGED) {
                throw new BusinessRuleException("Cannot manually release a RESERVED copy while a member holds it in the reservation queue.");
            }
            if (req.circulationStatus() == CopyStatus.ON_LOAN || req.circulationStatus() == CopyStatus.RESERVED) {
                throw new BusinessRuleException("Use the circulation or reservation workflow to set ON_LOAN or RESERVED status.");
            }
        }
        if (req.conditionStatus() != null) c.setConditionStatus(req.conditionStatus());
        if (req.circulationStatus() != null) c.setCirculationStatus(req.circulationStatus());
        if (req.shelfLocation() != null) c.setShelfLocation(req.shelfLocation().trim());
        if (req.notes() != null) c.setNotes(req.notes());
        BookCopy saved = copyRepository.save(c);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "COPY_UPDATED", "BOOK_COPY", String.valueOf(saved.getId()),
                "Updated copy " + saved.getAccessionNumber() + " -> " + saved.getCirculationStatus());
        return toCopyDto(saved);
    }

    @Transactional
    public CopyDto retireCopy(Long id, Long actorId) {
        BookCopy c = copyRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Physical copy not found: " + id));
        if (loanRepository.existsByCopyIdAndStatus(id, LoanStatus.ACTIVE) || c.getCirculationStatus() == CopyStatus.ON_LOAN) {
            throw new BusinessRuleException("Cannot retire a physical copy while it has an active loan.");
        }
        if (c.getCirculationStatus() == CopyStatus.RESERVED) {
            throw new BusinessRuleException("Cannot retire a RESERVED copy while a member holds it. Cancel or expire the reservation first.");
        }
        if (c.getCirculationStatus() == CopyStatus.RETIRED) {
            throw new BusinessRuleException("This physical copy is already retired.");
        }
        c.setCirculationStatus(CopyStatus.RETIRED);
        BookCopy saved = copyRepository.save(c);
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        auditService.record(actor, "COPY_RETIRED", "BOOK_COPY", String.valueOf(saved.getId()),
                "Retired copy " + saved.getAccessionNumber() + " (accession preserved)");
        return toCopyDto(saved);
    }

    /**
     * Adjusts a book's active (non-RETIRED) physical copy quantity by either creating
     * new AVAILABLE BookCopy records or safely retiring eligible AVAILABLE copies.
     * Never modifies an arbitrary counter and never deletes historical copy rows.
     */
    @Transactional
    public InventoryAdjustmentResultDto adjustInventory(Long bookId, AdjustInventoryRequest req, Long actorId) {
        Book book = bookRepository.findDetailedById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found: " + bookId));
        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;

        List<BookCopy> allCopies = copyRepository.findByBookIdForUpdate(bookId);
        List<BookCopy> activeCopies = allCopies.stream()
                .filter(c -> c.getCirculationStatus() != CopyStatus.RETIRED)
                .toList();
        int currentActive = activeCopies.size();
        int target = req.targetQuantity();

        List<String> addedAccessions = new ArrayList<>();
        List<String> retiredAccessions = new ArrayList<>();

        if (target > currentActive) {
            int delta = target - currentActive;
            if (delta > 100) {
                throw new BusinessRuleException("You can add at most 100 physical copies in a single inventory adjustment.");
            }
            String shelf = req.shelfLocation() != null && !req.shelfLocation().isBlank()
                    ? req.shelfLocation().trim() : book.getShelfLocation();
            String notes = req.notes() != null && !req.notes().isBlank()
                    ? req.notes().trim() : "Added via Edit Inventory";
            List<BookCopy> created = createCopiesInternal(book, delta, req.accessionPrefix(), LocalDate.now(), shelf, notes, actor);
            created.forEach(c -> addedAccessions.add(c.getAccessionNumber()));
            auditService.record(actor, "INVENTORY_INCREASED", "BOOK", String.valueOf(bookId),
                    "Increased active copies from " + currentActive + " to " + target + " for " + book.getTitle());
        } else if (target < currentActive) {
            int toRetireCount = currentActive - target;
            List<BookCopy> eligibleAvailable = activeCopies.stream()
                    .filter(c -> c.getCirculationStatus() == CopyStatus.AVAILABLE
                            && !loanRepository.existsByCopyIdAndStatus(c.getId(), LoanStatus.ACTIVE))
                    .sorted(Comparator.comparing(BookCopy::getAccessionNumber).reversed())
                    .toList();

            List<BookCopy> chosen;
            if (req.copyIdsToRetire() != null && !req.copyIdsToRetire().isEmpty()) {
                Set<Long> uniqueIds = new LinkedHashSet<>(req.copyIdsToRetire());
                if (uniqueIds.size() != toRetireCount) {
                    throw new BusinessRuleException("Select exactly " + toRetireCount
                            + " eligible AVAILABLE copy/copies to reduce inventory from " + currentActive + " to " + target + ".");
                }
                Map<Long, BookCopy> byId = new HashMap<>();
                for (BookCopy c : allCopies) byId.put(c.getId(), c);
                chosen = new ArrayList<>(toRetireCount);
                for (Long copyId : uniqueIds) {
                    BookCopy copy = byId.get(copyId);
                    if (copy == null) {
                        throw new BusinessRuleException("Copy ID " + copyId + " does not belong to this book.");
                    }
                    if (copy.getCirculationStatus() == CopyStatus.ON_LOAN
                            || loanRepository.existsByCopyIdAndStatus(copy.getId(), LoanStatus.ACTIVE)) {
                        throw new BusinessRuleException("Cannot retire copy " + copy.getAccessionNumber() + " because it is currently ON_LOAN.");
                    }
                    if (copy.getCirculationStatus() == CopyStatus.RESERVED) {
                        throw new BusinessRuleException("Cannot retire copy " + copy.getAccessionNumber() + " because it is currently RESERVED for a member.");
                    }
                    if (copy.getCirculationStatus() != CopyStatus.AVAILABLE) {
                        throw new BusinessRuleException("Only AVAILABLE copies can be retired via Edit Inventory (copy "
                                + copy.getAccessionNumber() + " is " + copy.getCirculationStatus() + ").");
                    }
                    chosen.add(copy);
                }
            } else {
                if (eligibleAvailable.size() < toRetireCount) {
                    long onLoan = activeCopies.stream().filter(c -> c.getCirculationStatus() == CopyStatus.ON_LOAN).count();
                    long reserved = activeCopies.stream().filter(c -> c.getCirculationStatus() == CopyStatus.RESERVED).count();
                    long other = activeCopies.size() - eligibleAvailable.size() - onLoan - reserved;
                    throw new BusinessRuleException("Cannot reduce active copies from " + currentActive + " to " + target
                            + ". Need to retire " + toRetireCount + " copy/copies, but only " + eligibleAvailable.size()
                            + " AVAILABLE copy/copies can be retired (" + onLoan + " on loan, " + reserved
                            + " reserved, " + Math.max(other, 0) + " lost/damaged).");
                }
                chosen = eligibleAvailable.subList(0, toRetireCount);
            }

            for (BookCopy copy : chosen) {
                copy.setCirculationStatus(CopyStatus.RETIRED);
                if (req.notes() != null && !req.notes().isBlank()) {
                    copy.setNotes(req.notes().trim());
                }
                copyRepository.save(copy);
                retiredAccessions.add(copy.getAccessionNumber());
            }
            auditService.record(actor, "INVENTORY_REDUCED", "BOOK", String.valueOf(bookId),
                    "Reduced active copies from " + currentActive + " to " + target
                            + " (retired: " + String.join(", ", retiredAccessions) + ")");
        }

        List<BookCopy> updatedCopies = copyRepository.findByBookIdOrderByAccessionNumberAsc(bookId);
        long[] counts = computeCounts(updatedCopies);
        int newActive = (int) (counts[0] - counts[6]);
        return new InventoryAdjustmentResultDto(
                toSummary(book, counts),
                currentActive,
                newActive,
                addedAccessions.size(),
                retiredAccessions.size(),
                addedAccessions,
                retiredAccessions
        );
    }

    private void applyBookFields(Book b, BookRequest req, String isbn) {
        b.setIsbn13(isbn);
        b.setTitle(req.title().trim());
        b.setEdition(req.edition() != null ? req.edition().trim() : null);
        b.setPublisher(req.publisher() != null ? req.publisher().trim() : null);
        b.setPublicationYear(req.publicationYear());
        b.setLanguage(req.language() != null && !req.language().isBlank() ? req.language().trim() : "English");
        b.setShelfLocation(req.shelfLocation() != null ? req.shelfLocation().trim() : null);
        b.setDescription(req.description());
        String coverUrl = req.coverImageUrl() != null && !req.coverImageUrl().isBlank() ? req.coverImageUrl().trim() : null;
        if (coverUrl != null && !coverUrl.matches("(?i)^https?://.+")) {
            throw new BusinessRuleException("Cover image URL must start with http:// or https://.");
        }
        b.setCoverImageUrl(coverUrl);

        if (req.authorIds() != null) {
            Set<Author> authors = new HashSet<>(authorRepository.findAllById(req.authorIds()));
            if (authors.size() != req.authorIds().size()) {
                throw new ResourceNotFoundException("One or more referenced authors do not exist.");
            }
            b.setAuthors(authors);
        }
        if (req.categoryIds() != null) {
            Set<Category> categories = new HashSet<>(categoryRepository.findAllById(req.categoryIds()));
            if (categories.size() != req.categoryIds().size()) {
                throw new ResourceNotFoundException("One or more referenced categories do not exist.");
            }
            b.setCategories(categories);
        }
    }

    private String normalizeIsbn(String isbn) {
        if (isbn == null || isbn.isBlank()) return null;
        return isbn.trim();
    }

    private long[] emptyCounts() {
        return new long[]{0, 0, 0, 0, 0, 0, 0};
    }

    private long[] computeCounts(List<BookCopy> copies) {
        long[] c = emptyCounts();
        c[0] = copies.size();
        for (BookCopy bc : copies) {
            switch (bc.getCirculationStatus()) {
                case AVAILABLE -> c[1]++;
                case ON_LOAN -> c[2]++;
                case RESERVED -> c[3]++;
                case LOST -> c[4]++;
                case DAMAGED -> c[5]++;
                case RETIRED -> c[6]++;
            }
        }
        return c;
    }

    private Map<Long, long[]> loadCopyCounts(List<Long> bookIds) {
        Map<Long, long[]> map = new HashMap<>();
        if (bookIds.isEmpty()) return map;
        for (Object[] row : copyRepository.summarizeCountsByBookIds(bookIds)) {
            long bookId = ((Number) row[0]).longValue();
            long total = ((Number) row[1]).longValue();
            long avail = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            long onLoan = row[3] != null ? ((Number) row[3]).longValue() : 0L;
            long reserved = row[4] != null ? ((Number) row[4]).longValue() : 0L;
            long lost = row[5] != null ? ((Number) row[5]).longValue() : 0L;
            long damaged = row[6] != null ? ((Number) row[6]).longValue() : 0L;
            long retired = row[7] != null ? ((Number) row[7]).longValue() : 0L;
            map.put(bookId, new long[]{total, avail, onLoan, reserved, lost, damaged, retired});
        }
        return map;
    }

    private BookSummaryDto toSummary(Book b, long[] counts) {
        List<AuthorDto> authors = b.getAuthors().stream()
                .sorted(Comparator.comparing(Author::getName))
                .map(a -> new AuthorDto(a.getId(), a.getName(), a.getBiography(), 0))
                .toList();
        List<CategoryDto> categories = b.getCategories().stream()
                .sorted(Comparator.comparing(Category::getName))
                .map(c -> new CategoryDto(c.getId(), c.getName(), c.getDescription(), 0))
                .toList();
        return new BookSummaryDto(
                b.getId(),
                b.getIsbn13(),
                b.getTitle(),
                b.getEdition(),
                b.getPublisher(),
                b.getPublicationYear(),
                b.getLanguage(),
                b.getShelfLocation(),
                b.getDescription(),
                b.getCoverImageUrl(),
                authors,
                categories,
                counts[0],
                counts[1],
                counts[2],
                counts[3],
                counts[4],
                counts[5],
                counts[6],
                b.getCreatedAt()
        );
    }

    public CopyDto toCopyDto(BookCopy c) {
        return new CopyDto(
                c.getId(),
                c.getBook().getId(),
                c.getBook().getTitle(),
                c.getBook().getIsbn13(),
                c.getAccessionNumber(),
                c.getAcquisitionDate(),
                c.getConditionStatus(),
                c.getCirculationStatus(),
                c.getShelfLocation(),
                c.getNotes(),
                c.getUpdatedAt()
        );
    }
}
