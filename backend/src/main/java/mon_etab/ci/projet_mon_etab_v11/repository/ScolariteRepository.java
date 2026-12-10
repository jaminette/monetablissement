package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Scolarite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ScolariteRepository extends JpaRepository<Scolarite, Long> {
    Optional<Scolarite> findByEleveAndAnnee(Eleve eleve, AnneeScolaire annee);
    List<Scolarite> findByAnnee(AnneeScolaire annee);
    List<Scolarite> findByEleveIdOrderByAnneeDateDebutDesc(Long eleveId);
}
