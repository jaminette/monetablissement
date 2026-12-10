package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.EvaluationDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Evaluation;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface EvaluationService {
    
    // ========== GESTION PAR LE PROFESSEUR ==========
    
    /**
     * Annonce une nouvelle évaluation
     * @param evaluationDTO Données de l'évaluation avec classe, date, durée, type
     * @return L'évaluation créée
     */
    EvaluationDTO annoncerEvaluation(EvaluationDTO evaluationDTO);
    
    /**
     * Modifier une évaluation annoncée (avant la date)
     */
    EvaluationDTO modifierEvaluation(Long id, EvaluationDTO evaluationDTO);
    
    /**
     * Supprimer une évaluation (uniquement si pas encore passée et aucune note saisie)
     */
    void supprimerEvaluation(Long id);

    /**
     * Obtenir les évaluations d'un enseignant
     */
    List<EvaluationDTO> getEvaluationsEnseignant(Long enseignantId);
    
    /**
     * Obtenir les évaluations passées à saisir pour un enseignant
     */
    List<EvaluationDTO> getEvaluationsASaisir(Long enseignantId);
    
    /**
     * Obtenir les évaluations annoncées (futures) pour un enseignant
     */
    List<EvaluationDTO> getEvaluationsAnnoncees(Long enseignantId);
    
    /**
     * Obtenir les évaluations terminées pour un enseignant
     */
    List<EvaluationDTO> getEvaluationsTerminees(Long enseignantId);
    
    /**
     * Obtenir les évaluations par classe et type (pour saisie des notes)
     */
    List<EvaluationDTO> getEvaluationsPourSaisie(Long classeId, String typeNote);
    
    // ========== AFFICHAGE POUR LES ÉLÈVES ==========
    
    /**
     * Obtenir les évaluations à venir pour une classe (affichage emploi du temps)
     */
    List<EvaluationDTO> getEvaluationsAVenirPourClasse(Long classeId);
    
    /**
     * Obtenir les évaluations d'aujourd'hui pour une classe
     */
    List<EvaluationDTO> getEvaluationsAujourdhui(Long classeId);
    
    /**
     * Masquer automatiquement les évaluations passées de l'emploi du temps
     */
    void masquerEvaluationsPassees();
    
    // ========== CONSULTATION GÉNÉRALE ==========
    
    /**
     * Obtenir une évaluation par ID avec statistiques
     */
    EvaluationDTO getEvaluationAvecStatistiques(Long id);
    
    /**
     * Obtenir les évaluations d'une classe sur une période
     */
    List<EvaluationDTO> getEvaluationsClassePeriode(Long classeId, LocalDate debut, LocalDate fin);
    
    /**
     * Obtenir les évaluations d'une matière
     */
    List<EvaluationDTO> getEvaluationsMatiere(Long matiereId);
    
    // ========== VALIDATION DU WORKFLOW ==========
    
    /**
     * Valider qu'une évaluation peut être modifiée
     */
    boolean peutEtreModifiee(Long evaluationId);
    
    /**
     * Valider qu'une évaluation peut être supprimée
     */
    boolean peutEtreSupprimee(Long evaluationId);
    
    /**
     * Vérifier si une évaluation est prête pour la saisie des notes
     */
    boolean estPretePourSaisie(Long evaluationId);
    
    // ========== UTILITAIRES ==========
    
    /**
     * Conversion entité vers DTO avec calculs
     */
    EvaluationDTO mapToDTO(Evaluation evaluation);
    
    /**
     * Conversion DTO vers entité
     */
    Evaluation mapToEntity(EvaluationDTO evaluationDTO);
    
    // ========== MÉTHODES DE COMPATIBILITÉ ==========
    // Pour maintenir la compatibilité avec les anciens controllers
    
    void deleteEvaluation(Long id);
    EvaluationDTO getEvaluationById(Long id);
    List<EvaluationDTO> getEvaluationsByEnseignant(Long enseignantId);
    EvaluationDTO addEvaluation(EvaluationDTO dto);
    EvaluationDTO updateEvaluation(Long id, EvaluationDTO dto);
    void envoyerNotificationEvaluation(Long evaluationId);
    
    // ========== MÉTHODES POUR LES ENDPOINTS REST ==========
    
    /**
     * Obtenir les notes d'une évaluation pour saisie
     */
    List<Object> getNotesEvaluation(Long evaluationId, Long enseignantId);
    
    /**
     * Sauvegarder les notes saisies
     */
    void sauvegarderNotes(Long evaluationId, List<Object> notes, Long enseignantId);
    
    /**
     * Valider une évaluation (avec vérification enseignant)
     */
    void validerEvaluation(Long evaluationId, Long enseignantId);

    EvaluationDTO getEvaluationById(Long evaluationId, Long enseignantId);

    /**
     * Supprimer une évaluation (avec vérification enseignant)
     */
    void supprimerEvaluation(Long evaluationId, Long enseignantId);
    
    // ========== MÉTHODES AJAX AVEC FILTRES ==========
    
    /**
     * Obtenir les évaluations à saisir avec filtres pour AJAX
     */
    List<EvaluationDTO> getEvaluationsASaisirAvecFiltres(Long enseignantId, Long classeId, Long matiereId, String typeNote);
    
    /**
     * Obtenir les évaluations d'un enseignant avec filtres pour AJAX
     */
    List<EvaluationDTO> getMesEvaluationsAvecFiltres(Long enseignantId, String statut, Long classeId, Long matiereId);
    
    /**
     * Obtenir les statistiques des évaluations d'un enseignant
     */
    Map<String, Object> getEvaluationStats(Long enseignantId);
}