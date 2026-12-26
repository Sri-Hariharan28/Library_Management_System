package com.codethon.library.entity;

import com.codethon.library.domain.CopyCondition;
import com.codethon.library.domain.CopyStatus;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "book_copies")
public class BookCopy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "accession_number", length = 60, nullable = false, unique = true)
    private String accessionNumber;

    @Column(name = "acquisition_date")
    private LocalDate acquisitionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_status", length = 20, nullable = false)
    private CopyCondition conditionStatus = CopyCondition.GOOD;

    @Enumerated(EnumType.STRING)
    @Column(name = "circulation_status", length = 20, nullable = false)
    private CopyStatus circulationStatus = CopyStatus.AVAILABLE;

    @Column(name = "shelf_location", length = 80)
    private String shelfLocation;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }
    public String getAccessionNumber() { return accessionNumber; }
    public void setAccessionNumber(String accessionNumber) { this.accessionNumber = accessionNumber; }
    public LocalDate getAcquisitionDate() { return acquisitionDate; }
    public void setAcquisitionDate(LocalDate acquisitionDate) { this.acquisitionDate = acquisitionDate; }
    public CopyCondition getConditionStatus() { return conditionStatus; }
    public void setConditionStatus(CopyCondition conditionStatus) { this.conditionStatus = conditionStatus; }
    public CopyStatus getCirculationStatus() { return circulationStatus; }
    public void setCirculationStatus(CopyStatus circulationStatus) { this.circulationStatus = circulationStatus; }
    public String getShelfLocation() { return shelfLocation; }
    public void setShelfLocation(String shelfLocation) { this.shelfLocation = shelfLocation; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
