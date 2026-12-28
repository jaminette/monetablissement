package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface NoteEvaluationRepository extends JpaRepository<NoteEvaluation, Long> {
    
    // ========== RECHERCHES POUR LA SAISIE DES NOTES ==========
    
    // Notes d'une évaluation (pour affichage/modification)
    // L'élève en entité racine (et non en jointure) : Hibernate 6.6 rend une jointure filtrée vers un élève sans la
    // table utilisateur, d'où un SQL invalide pour trier sur nom/prénom (voir Utilisateur)
    @Query("select n from NoteEvaluation n, Eleve e where e = n.eleve and n.evaluation = :evaluation order by e.nom asc, e.prenom asc")
    List<NoteEvaluation> findByEvaluationOrderByEleveNomAscElevePrenomAsc(@Param("evaluation") Evaluation evaluation);
    
    // Note spécifique d'un élève pour une évaluation
    Optional<NoteEvaluation> findByEvaluationAndEleve(Evaluation evaluation, Eleve eleve);
    
    // Vérifier si toutes les notes d'une évaluation sont saisies
    @Query("SELECT COUNT(n) FROM NoteEvaluation n WHERE n.evaluation = :evaluation " +
           "AND n.statut = 'NON_SAISIE'")
    long countNotesNonSaisies(@Param("evaluation") Evaluation evaluation);
    
    // Statistiques d'une évaluation
    @Query("SELECT n.statut, COUNT(n) FROM NoteEvaluation n WHERE n.evaluation = :evaluation " +
           "GROUP BY n.statut")
    List<Object[]> getStatistiquesEvaluation(@Param("evaluation") Evaluation evaluation);
    
    // ========== RECHERCHES POUR L'ÉLÈVE ==========
    
    // Toutes les notes d'un élève
    List<NoteEvaluation> findByEleveOrderByEvaluationDateEvaluationDesc(Eleve eleve);
    
    // Notes d'un élève pour une période (trimestre/semestre)
    @Query("SELECT n FROM NoteEvaluation n WHERE n.eleve = :eleve " +
           "AND n.evaluation.dateEvaluation BETWEEN :debut AND :fin " +
           "ORDER BY n.evaluation.dateEvaluation DESC")
    List<NoteEvaluation> findByEleveAndPeriode(@Param("eleve") Eleve eleve,
                                             @Param("debut") LocalDate debut,
                                             @Param("fin") LocalDate fin);
    
    // Notes d'un élève pour une matière
    @Query("SELECT n FROM NoteEvaluation n WHERE n.eleve = :eleve " +
           "AND n.evaluation.matiere = :matiere " +
           "ORDER BY n.evaluation.dateEvaluation DESC")
    List<NoteEvaluation> findByEleveAndMatiere(@Param("eleve") Eleve eleve,
                                             @Param("matiere") Matiere matiere);
    
    // Notes pour une matière sur une période
    @Query("SELECT n FROM NoteEvaluation n WHERE n.evaluation.matiere = :matiere " +
           "AND n.evaluation.dateEvaluation BETWEEN :debut AND :fin " +
           "ORDER BY n.evaluation.dateEvaluation DESC")
    List<NoteEvaluation> findByMatiereAndPeriode(@Param("matiere") Matiere matiere,
                                                @Param("debut") LocalDate debut,
                                                @Param("fin") LocalDate fin);
    
    // Moyennes d'un élève par matière sur une période
    @Query("SELECT n.evaluation.matiere, AVG(CAST(n.noteObtenue AS double)), COUNT(n) " +
           "FROM NoteEvaluation n WHERE n.eleve = :eleve " +
           "AND n.statut = 'NOTEE' " +
           "AND n.evaluation.dateEvaluation BETWEEN :debut AND :fin " +
           "GROUP BY n.evaluation.matiere " +
           "ORDER BY n.evaluation.matiere.nom")
    List<Object[]> getMoyennesParMatiere(@Param("eleve") Eleve eleve,
                                       @Param("debut") LocalDate debut,
                                       @Param("fin") LocalDate fin);
    
    // ========== RECHERCHES POUR LE PROFESSEUR ==========
    
    // Notes saisies par un enseignant
    List<NoteEvaluation> findByEnseignantOrderByDateSaisieDesc(Enseignant enseignant);
    
    // Notes à saisir pour un enseignant (évaluations passées non terminées)
    @Query("SELECT n FROM NoteEvaluation n WHERE n.enseignant = :enseignant " +
           "AND n.evaluation.dateEvaluation <= CURRENT_DATE " +
           "AND n.statut = 'NON_SAISIE' " +
           "ORDER BY n.evaluation.dateEvaluation ASC")
    List<NoteEvaluation> findNotesASaisir(@Param("enseignant") Enseignant enseignant);
    
    // ========== RECHERCHES POUR L'ADMINISTRATION ==========
    
    // Statistiques générales sur une période
    @Query("SELECT n.statut, COUNT(n) FROM NoteEvaluation n " +
           "WHERE n.evaluation.dateEvaluation BETWEEN :debut AND :fin " +
           "GROUP BY n.statut")
    List<Object[]> getStatistiquesGenerales(@Param("debut") LocalDate debut,
                                          @Param("fin") LocalDate fin);
    
    // Moyennes de classe pour une évaluation
    @Query("SELECT AVG(CAST(n.noteObtenue AS double)) FROM NoteEvaluation n " +
           "WHERE n.evaluation = :evaluation AND n.statut = 'NOTEE'")
    Optional<Double> getMoyenneClasse(@Param("evaluation") Evaluation evaluation);
    
    // Élèves en difficulté (moyenne < seuil sur une période)
    @Query("SELECT n.eleve, AVG(CAST(n.noteObtenue AS double)) as moyenne " +
           "FROM NoteEvaluation n WHERE n.statut = 'NOTEE' " +
           "AND n.evaluation.dateEvaluation BETWEEN :debut AND :fin " +
           "GROUP BY n.eleve " +
           "HAVING AVG(CAST(n.noteObtenue AS double)) < :seuil " +
           "ORDER BY moyenne ASC")
    List<Object[]> getElevesEnDifficulte(@Param("debut") LocalDate debut,
                                       @Param("fin") LocalDate fin,
                                       @Param("seuil") double seuil);
}