package com.codethon.library.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "loan_policies")
public class LoanPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_key", length = 40, nullable = false, unique = true)
    private String policyKey;

    @Column(name = "student_max_books", nullable = false)
    private int studentMaxBooks;

    @Column(name = "student_loan_days", nullable = false)
    private int studentLoanDays;

    @Column(name = "faculty_max_books", nullable = false)
    private int facultyMaxBooks;

    @Column(name = "faculty_loan_days", nullable = false)
    private int facultyLoanDays;

    @Column(name = "fine_per_day", precision = 10, scale = 2, nullable = false)
    private BigDecimal finePerDay;

    @Column(name = "fine_block_threshold", precision = 10, scale = 2, nullable = false)
    private BigDecimal fineBlockThreshold;

    @Column(name = "max_renewals", nullable = false)
    private int maxRenewals;

    @Column(name = "reservation_hold_days", nullable = false)
    private int reservationHoldDays;

    @Column(name = "lost_replacement_fee", precision = 10, scale = 2)
    private BigDecimal lostReplacementFee;

    @Column(name = "damaged_fee", precision = 10, scale = 2)
    private BigDecimal damagedFee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getPolicyKey() { return policyKey; }
    public void setPolicyKey(String policyKey) { this.policyKey = policyKey; }
    public int getStudentMaxBooks() { return studentMaxBooks; }
    public void setStudentMaxBooks(int studentMaxBooks) { this.studentMaxBooks = studentMaxBooks; }
    public int getStudentLoanDays() { return studentLoanDays; }
    public void setStudentLoanDays(int studentLoanDays) { this.studentLoanDays = studentLoanDays; }
    public int getFacultyMaxBooks() { return facultyMaxBooks; }
    public void setFacultyMaxBooks(int facultyMaxBooks) { this.facultyMaxBooks = facultyMaxBooks; }
    public int getFacultyLoanDays() { return facultyLoanDays; }
    public void setFacultyLoanDays(int facultyLoanDays) { this.facultyLoanDays = facultyLoanDays; }
    public BigDecimal getFinePerDay() { return finePerDay; }
    public void setFinePerDay(BigDecimal finePerDay) { this.finePerDay = finePerDay; }
    public BigDecimal getFineBlockThreshold() { return fineBlockThreshold; }
    public void setFineBlockThreshold(BigDecimal fineBlockThreshold) { this.fineBlockThreshold = fineBlockThreshold; }
    public int getMaxRenewals() { return maxRenewals; }
    public void setMaxRenewals(int maxRenewals) { this.maxRenewals = maxRenewals; }
    public int getReservationHoldDays() { return reservationHoldDays; }
    public void setReservationHoldDays(int reservationHoldDays) { this.reservationHoldDays = reservationHoldDays; }
    public BigDecimal getLostReplacementFee() { return lostReplacementFee; }
    public void setLostReplacementFee(BigDecimal lostReplacementFee) { this.lostReplacementFee = lostReplacementFee; }
    public BigDecimal getDamagedFee() { return damagedFee; }
    public void setDamagedFee(BigDecimal damagedFee) { this.damagedFee = damagedFee; }
    public User getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(User updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
