package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AjustementFrais;
import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Frais;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AjustementFraisRepository extends JpaRepository<AjustementFrais, Long> {
    Optional<AjustementFrais> findByEleveAndFrais(Eleve eleve, Frais frais);
    List<AjustementFrais> findByFraisAnnee(AnneeScolaire annee);
    List<AjustementFrais> findByFrais(Frais frais);
}
