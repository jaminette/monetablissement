package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;
import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout.Status;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SalaryPayoutRepository extends JpaRepository<SalaryPayout, Long> {
    List<SalaryPayout> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);
    Optional<SalaryPayout> findByTeacherIdAndMonthAndStatus(Long teacherId, String month, Status status);
}
