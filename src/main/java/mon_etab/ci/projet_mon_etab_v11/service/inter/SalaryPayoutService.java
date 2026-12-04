package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;

import java.util.List;

public interface SalaryPayoutService {
    SalaryPayout ensurePendingForTeacherCurrentMonth(Long teacherId, Double amount, String currency);
    SalaryPayout getPendingForTeacher(Long teacherId);
    List<SalaryPayout> getHistoryForTeacher(Long teacherId, int limit);
    SalaryPayout markAsPaid(Long payoutId, String transactionId);
}
