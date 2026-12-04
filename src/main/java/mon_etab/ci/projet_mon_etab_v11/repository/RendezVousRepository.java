package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.RendezVous;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RendezVousRepository extends JpaRepository<RendezVous, Long> {

    // Tous les rendez-vous d'un parent
    List<RendezVous> findByParentOrderByDateHeureAsc(Parent parent);

    // Tous les rendez-vous d'un enseignant
    List<RendezVous> findByEnseignantOrderByDateHeureAsc(Enseignant enseignant);

    // Rendez-vous d'un parent avec un enseignant spécifique
    List<RendezVous> findByParentAndEnseignantOrderByDateHeureAsc(Parent parent, Enseignant enseignant);

    // Rendez-vous d'un parent dans une plage de dates
    List<RendezVous> findByParentAndDateHeureBetweenOrderByDateHeureAsc(Parent parent, LocalDateTime debut, LocalDateTime fin);
}
