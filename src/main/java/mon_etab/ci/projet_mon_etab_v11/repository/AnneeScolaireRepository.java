package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutAnnee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AnneeScolaireRepository extends JpaRepository<AnneeScolaire, Long> {
    Optional<AnneeScolaire> findFirstByStatutOrderByDateDebutDesc(StatutAnnee statut);
    List<AnneeScolaire> findAllByOrderByDateDebutDesc();
    boolean existsByLibelle(String libelle);
}
