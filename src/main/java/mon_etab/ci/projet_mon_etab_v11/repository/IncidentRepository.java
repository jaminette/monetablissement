package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    List<Incident> findByEleveIdOrderByDateDescIdDesc(Long eleveId);
    List<Incident> findBySanctionIsNullOrderByDateDesc();
    List<Incident> findByDateBetweenOrderByDateDescIdDesc(LocalDate du, LocalDate au);
    List<Incident> findTop50BySignaleParIdOrderByDateDescIdDesc(Long utilisateurId);
    long countBySanctionIsNull();
}
