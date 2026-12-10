package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.HeureVacation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface HeureVacationRepository extends JpaRepository<HeureVacation, Long> {
    List<HeureVacation> findByDateBetweenOrderByDateAscIdAsc(LocalDate du, LocalDate au);
    List<HeureVacation> findByEnseignantIdAndDateBetweenOrderByDateAscIdAsc(Long enseignantId, LocalDate du, LocalDate au);
    List<HeureVacation> findByEnseignantIdOrderByDateDesc(Long enseignantId);
    List<HeureVacation> findByStatutOrderByDateAsc(mon_etab.ci.projet_mon_etab_v11.enums.StatutVacation statut);
    boolean existsByCoursIdAndDate(Long coursId, LocalDate date);
}
