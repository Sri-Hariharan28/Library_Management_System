package com.codethon.library.fine;

import com.codethon.library.circulation.dto.CirculationDtos.FineDto;
import com.codethon.library.common.PageResponse;
import com.codethon.library.domain.FineStatus;
import com.codethon.library.domain.FineType;
import com.codethon.library.entity.BookCopy;
import com.codethon.library.entity.Fine;
import com.codethon.library.entity.Loan;
import com.codethon.library.entity.User;
import com.codethon.library.repository.FineRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class FineService {

    public static final List<FineStatus> UNPAID_STATUSES = List.of(FineStatus.UNPAID, FineStatus.PARTIALLY_PAID);

    private final FineRepository fineRepository;

    public FineService(FineRepository fineRepository) {
        this.fineRepository = fineRepository;
    }

    @Transactional(readOnly = true)
    public BigDecimal getOutstandingBalance(Long memberId) {
        BigDecimal sum = fineRepository.sumOutstandingByMemberId(memberId, UNPAID_STATUSES);
        return sum != null ? sum.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public Fine createOverdueFineIfAbsent(Loan loan, long overdueDays, BigDecimal ratePerDay) {
        if (overdueDays <= 0 || ratePerDay.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        if (fineRepository.existsByLoanIdAndFineType(loan.getId(), FineType.OVERDUE)) {
            return null;
        }
        BigDecimal amount = ratePerDay.multiply(BigDecimal.valueOf(overdueDays)).setScale(2, RoundingMode.HALF_UP);
        Fine f = new Fine();
        f.setMember(loan.getMember());
        f.setLoan(loan);
        f.setCopy(loan.getCopy());
        f.setFineType(FineType.OVERDUE);
        f.setAmount(amount);
        f.setPaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        f.setStatus(FineStatus.UNPAID);
        f.setReason("Overdue return (" + overdueDays + " day" + (overdueDays == 1 ? "" : "s") + " × ₹" + ratePerDay.toPlainString() + "/day)");
        return fineRepository.save(f);
    }

    @Transactional
    public Fine createCopyIncidentFine(User member, Loan loan, BookCopy copy, FineType type, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        Fine f = new Fine();
        f.setMember(member);
        f.setLoan(loan);
        f.setCopy(copy);
        f.setFineType(type);
        f.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        f.setPaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        f.setStatus(FineStatus.UNPAID);
        f.setReason(reason);
        return fineRepository.save(f);
    }

    @Transactional(readOnly = true)
    public PageResponse<FineDto> getMemberFines(Long memberId, Pageable pageable) {
        return PageResponse.from(fineRepository.findByMemberIdOrderByAssessedAtDesc(memberId, pageable), this::toDto);
    }

    @Transactional(readOnly = true)
    public PageResponse<FineDto> searchFines(Long memberId, FineStatus status, FineType fineType, Pageable pageable) {
        return PageResponse.from(fineRepository.searchFines(memberId, status, fineType, pageable), this::toDto);
    }

    public FineDto toDto(Fine f) {
        return new FineDto(
                f.getId(),
                f.getMember().getId(),
                f.getMember().getCollegeId(),
                f.getMember().getFullName(),
                f.getLoan() != null ? f.getLoan().getId() : null,
                f.getCopy() != null ? f.getCopy().getId() : null,
                f.getCopy() != null ? f.getCopy().getBook().getTitle() : null,
                f.getCopy() != null ? f.getCopy().getAccessionNumber() : null,
                f.getFineType(),
                f.getAmount(),
                f.getPaidAmount(),
                f.getBalance(),
                f.getStatus(),
                f.getReason(),
                f.getAssessedAt()
        );
    }
}
