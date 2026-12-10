package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.Frais;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FraisRepository extends JpaRepository<Frais, Long> {
    List<Frais> findByAnneeOrderByTypeAscLibelleAsc(AnneeScolaire annee);
}
