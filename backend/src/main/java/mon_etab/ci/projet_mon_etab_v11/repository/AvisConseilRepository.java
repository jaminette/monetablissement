package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.AvisConseil;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvisConseilRepository extends JpaRepository<AvisConseil, Long> {
    List<AvisConseil> findByAnneeAndPeriodeAndEleveClasseId(AnneeScolaire annee, int periode, Long classeId);
    List<AvisConseil> findByAnneeAndPeriodeAndEleveIdIn(AnneeScolaire annee, int periode, java.util.Collection<Long> eleveIds);
}
