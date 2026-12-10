package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.SeanceCahier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SeanceCahierRepository extends JpaRepository<SeanceCahier, Long> {
    List<SeanceCahier> findByClasseIdAndDateBetweenOrderByDateDescIdDesc(Long classeId, LocalDate du, LocalDate au);
    List<SeanceCahier> findByClasseIdAndPourLeGreaterThanEqualOrderByPourLeAsc(Long classeId, LocalDate depuis);
    List<SeanceCahier> findTop40ByEnseignantIdOrderByDateDescIdDesc(Long enseignantId);
}
