package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Relance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RelanceRepository extends JpaRepository<Relance, Long> {
    List<Relance> findByEleveIdOrderByDateDesc(Long eleveId);
}
