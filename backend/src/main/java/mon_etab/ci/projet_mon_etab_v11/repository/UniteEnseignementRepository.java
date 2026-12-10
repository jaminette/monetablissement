package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.UniteEnseignement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UniteEnseignementRepository extends JpaRepository<UniteEnseignement, Long> {
    List<UniteEnseignement> findByClasseIdOrderByPeriodeAscCodeAsc(Long classeId);
    boolean existsByClasseIdAndCodeIgnoreCase(Long classeId, String code);
}
