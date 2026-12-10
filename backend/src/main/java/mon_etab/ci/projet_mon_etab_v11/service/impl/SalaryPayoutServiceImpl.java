package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;
import mon_etab.ci.projet_mon_etab_v11.repository.SalaryPayoutRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.SalaryPayoutService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SalaryPayoutServiceImpl implements SalaryPayoutService {

    private final SalaryPayoutRepository repository;

    @Override
    public SalaryPayout ensurePendingForTeacherCurrentMonth(Long teacherId, Double amount, String currency) {
        String month = YearMonth.now().toString(); // YYYY-MM
        return repository.findByTeacherIdAndMonthAndStatus(teacherId, month, SalaryPayout.Status.PENDING)
                .orElseGet(() -> {
                    SalaryPayout p = SalaryPayout.builder()
                            .teacherId(teacherId)
                            .month(month)
                            .amount(amount)
                            .currency(currency != null ? currency : "XOF")
                            .status(SalaryPayout.Status.PENDING)
                            .createdAt(LocalDateTime.now())
                            .build();
                    log.info("[PAYROLL] Pending créé teacherId={} month={} amount={} {}", teacherId, month, amount, currency);
                    return repository.save(p);
                });
    }

    @Override
    public SalaryPayout getPendingForTeacher(Long teacherId) {
        String month = YearMonth.now().toString();
        return repository.findByTeacherIdAndMonthAndStatus(teacherId, month, SalaryPayout.Status.PENDING)
                .orElse(null);
    }

    @Override
    public List<SalaryPayout> getHistoryForTeacher(Long teacherId, int limit) {
        List<SalaryPayout> all = repository.findByTeacherIdOrderByCreatedAtDesc(teacherId);
        if (all == null || all.isEmpty()) return List.of();
        return all.stream().limit(limit > 0 ? limit : 10).toList();
    }

    @Override
    public SalaryPayout markAsPaid(Long payoutId, String transactionId) {
        return repository.findById(payoutId).map(p -> {
            p.setStatus(SalaryPayout.Status.PAID);
            p.setPaidAt(LocalDateTime.now());
            p.setTransactionId(transactionId);
            return repository.save(p);
        }).orElse(null);
    }
}
