package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface EvaluationRepository extends JpaRepository<Evaluation, Long> {
    
    // ========== RECHERCHES POUR LE PROFESSEUR ==========
    
    // Évaluations d'un enseignant
    List<Evaluation> findByEnseignantOrderByDateEvaluationDesc(Enseignant enseignant);
    
    // Évaluations d'un enseignant par statut
    List<Evaluation> findByEnseignantAndStatutOrderByDateEvaluationDesc(Enseignant enseignant, Evaluation.StatutEvaluation statut);
    List<Evaluation> findByEnseignantAndStatutOrderByDateEvaluationAsc(Enseignant enseignant, Evaluation.StatutEvaluation statut);
    
    // Évaluations passées d'un enseignant (pour saisie des notes)
    @Query("SELECT e FROM Evaluation e WHERE e.enseignant = :enseignant " +
           "AND e.dateEvaluation <= CURRENT_DATE " + 
           "AND e.statut IN ('ANNONCEE', 'EN_COURS_SAISIE') " +
           "ORDER BY e.dateEvaluation DESC")
    List<Evaluation> findEvaluationsASaisir(@Param("enseignant") Enseignant enseignant);
    
    // Pour la saisie: évaluations par classe et type
    @Query("SELECT e FROM Evaluation e WHERE e.classe = :classe " +
           "AND e.typeNote = :typeNote " +
           "AND e.dateEvaluation <= CURRENT_DATE " +
           "AND e.statut IN ('ANNONCEE', 'EN_COURS_SAISIE') " +
           "ORDER BY e.dateEvaluation DESC")
    List<Evaluation> findByClasseAndTypeNoteForSaisie(@Param("classe") Classe classe, @Param("typeNote") String typeNote);
    
    // ========== RECHERCHES POUR L'ÉLÈVE ==========
    
    // Évaluations à venir pour une classe (affichage emploi du temps)
    @Query("SELECT e FROM Evaluation e WHERE e.classe = :classe " +
           "AND e.dateEvaluation > CURRENT_DATE " +
           "AND e.visible = true " +
           "ORDER BY e.dateEvaluation ASC")
    List<Evaluation> findEvaluationsAVenir(@Param("classe") Classe classe);
    
    // Évaluations passées d'une classe (masquées automatiquement)
    @Query("SELECT e FROM Evaluation e WHERE e.classe = :classe " +
           "AND e.dateEvaluation <= CURRENT_DATE " +
           "ORDER BY e.dateEvaluation DESC")
    List<Evaluation> findEvaluationsPassees(@Param("classe") Classe classe);
    
    // ========== RECHERCHES GÉNÉRALES ==========
    
    // Par classe
    List<Evaluation> findByClasseOrderByDateEvaluationDesc(Classe classe);
    
    // Par matière
    List<Evaluation> findByMatiereOrderByDateEvaluationDesc(Matiere matiere);
    
    // Par période (pour les trimestres/semestres)
    @Query("SELECT e FROM Evaluation e WHERE e.classe = :classe " +
           "AND e.dateEvaluation BETWEEN :debut AND :fin " +
           "ORDER BY e.dateEvaluation ASC")
    List<Evaluation> findByClasseAndPeriode(@Param("classe") Classe classe, 
                                          @Param("debut") LocalDate debut, 
                                          @Param("fin") LocalDate fin);
    
    // Évaluations d'aujourd'hui pour une classe
    @Query("SELECT e FROM Evaluation e WHERE e.classe = :classe " +
           "AND e.dateEvaluation = CURRENT_DATE")
    List<Evaluation> findEvaluationsAujourdhui(@Param("classe") Classe classe);
    
    // Pour l'administration: toutes les évaluations récentes
    @Query("SELECT e FROM Evaluation e WHERE e.dateEvaluation BETWEEN :debut AND :fin " +
           "ORDER BY e.dateEvaluation DESC")
    List<Evaluation> findByPeriode(@Param("debut") LocalDate debut, @Param("fin") LocalDate fin);
    
    // Statistiques: nombre d'évaluations par enseignant
    @Query("SELECT COUNT(e) FROM Evaluation e WHERE e.enseignant = :enseignant " +
           "AND e.dateEvaluation BETWEEN :debut AND :fin")
    long countByEnseignantAndPeriode(@Param("enseignant") Enseignant enseignant,
                                   @Param("debut") LocalDate debut,
                                   @Param("fin") LocalDate fin);
}