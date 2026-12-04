package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Note;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.enums.GradeType;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NoteRepository extends JpaRepository<Note, Long> {
    boolean existsByEleve(mon_etab.ci.projet_mon_etab_v11.entity.Eleve eleve);


    // Toutes les notes d'un élève
    List<Note> findByEleve(Eleve eleve);

    // Toutes les notes d'un élève pour un trimestre spécifique
    List<Note> findByEleveAndTrimestre(Eleve eleve, Trimestre trimestre);

    // Toutes les notes d'un élève pour une matière spécifique
    List<Note> findByEleveAndMatiere(Eleve eleve, Matiere matiere);

    // Notes par matière et trimestre (utile pour bulletins)
    List<Note> findByMatiereAndTrimestre(Matiere matiere, Trimestre trimestre);


    // Notes d'un élève pour une matière et un trimestre spécifiques
    List<Note> findByEleveAndMatiereAndTrimestre(Eleve eleve, Matiere matiere, Trimestre trimestre);

    // Notes d'un élève pour une matière, type et trimestre spécifiques (pour synchronisation)
    List<Note> findByEleveAndMatiereAndTypeAndTrimestre(Eleve eleve, Matiere matiere, GradeType type, Trimestre trimestre);

    // Notes par évaluation (pour suppression/modification précise)
    List<Note> findByEvaluationId(Long evaluationId);

    // Note spécifique d'un élève pour une évaluation
    Note findByEvaluationIdAndEleve(Long evaluationId, Eleve eleve);

}
