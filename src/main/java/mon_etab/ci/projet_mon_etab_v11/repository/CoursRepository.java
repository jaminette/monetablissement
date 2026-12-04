package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Cours;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.util.List;

@Repository
public interface CoursRepository extends JpaRepository<Cours, Long> {

    // Tous les cours d'une classe triés par jour et heure
    List<Cours> findByClasseOrderByJourAscHeureDebutAsc(Classe classe);

    // Tous les cours d'un enseignant triés par jour et heure
    List<Cours> findByEnseignantOrderByJourAscHeureDebutAsc(Enseignant enseignant);

    // Tous les cours d'un enseignant pour une classe spécifique
    List<Cours> findByEnseignantAndClasseOrderByJourAscHeureDebutAsc(Enseignant enseignant, Classe classe);

    // Tous les cours d'une classe pour un jour spécifique
    List<Cours> findByClasseAndJourOrderByHeureDebutAsc(Classe classe, DayOfWeek jour);

    // Cours exceptionnels sur une date précise pour une classe
    List<Cours> findByClasseAndDateExceptionnelle(Classe classe, java.time.LocalDate date);
    
    // Tous les cours d'une matière triés par jour et heure
    List<Cours> findByMatiereOrderByJourAscHeureDebutAsc(Matiere matiere);
    
    // Tous les cours d'un jour spécifique triés par heure
    List<Cours> findByJourOrderByHeureDebutAsc(DayOfWeek jour);
    
    // Méthodes pour la validation des conflits horaires
    List<Cours> findByEnseignantAndJour(Enseignant enseignant, DayOfWeek jour);
    List<Cours> findByClasseAndJour(Classe classe, DayOfWeek jour);
    List<Cours> findBySalleAndJour(String salle, DayOfWeek jour);
}
