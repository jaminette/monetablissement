package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.NoteEvaluationDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.NoteEvaluation;

import java.time.LocalDate;
import java.util.List;

public interface NoteEvaluationService {
    
    // ========== SAISIE DES NOTES PAR LE PROFESSEUR ==========
    
    /**
     * Initialiser les notes d'une évaluation (créer les enregistrements vides pour tous les élèves)
     */
    void initialiserNotesEvaluation(Long evaluationId);
    
    /**
     * Obtenir la grille de saisie pour une évaluation
     */
    List<NoteEvaluationDTO.SaisieRapideDTO> getGrilleSaisie(Long evaluationId);
    
    /**
     * Saisir/modifier une note individuelle
     */
    NoteEvaluationDTO saisirNote(Long evaluationId, Long eleveId, NoteEvaluationDTO noteDTO);
    
    /**
     * Saisir toutes les notes d'une évaluation en une fois
     */
    List<NoteEvaluationDTO> saisirNotesEvaluation(Long evaluationId, List<NoteEvaluationDTO.SaisieRapideDTO> notes);
    
    /**
     * Valider la saisie d'une évaluation (passer le statut à TERMINEE)
     */
    void validerSaisieEvaluation(Long evaluationId);
    
    /**
     * Marquer un élève comme absent pour une évaluation
     */
    NoteEvaluationDTO marquerAbsent(Long evaluationId, Long eleveId);
    
    // ========== CONSULTATION DES NOTES PAR L'ÉLÈVE ==========
    
    /**
     * Obtenir toutes les notes d'un élève
     */
    List<NoteEvaluationDTO> getNotesEleve(Long eleveId);
    
    /**
     * Obtenir les notes d'un élève pour une période (trimestre)
     */
    List<NoteEvaluationDTO> getNotesElevePeriode(Long eleveId, LocalDate debut, LocalDate fin);
    
    /**
     * Obtenir les notes d'un élève par matière
     */
    List<NoteEvaluationDTO> getNotesEleveMatiere(Long eleveId, Long matiereId);
    
    /**
     * Calculer la moyenne d'un élève sur une période
     */
    Double getMoyenneElevePeriode(Long eleveId, LocalDate debut, LocalDate fin);
    
    /**
     * Calculer les moyennes d'un élève par matière sur une période
     */
    List<Object[]> getMoyennesEleveParMatiere(Long eleveId, LocalDate debut, LocalDate fin);
    
    // ========== STATISTIQUES ET ANALYSE ==========
    
    /**
     * Obtenir les statistiques d'une évaluation
     */
    Object[] getStatistiquesEvaluation(Long evaluationId);
    
    /**
     * Calculer la moyenne de classe pour une évaluation
     */
    Double getMoyenneClasse(Long evaluationId);
    
    /**
     * Obtenir les notes à saisir pour un enseignant
     */
    List<NoteEvaluationDTO> getNotesASaisir(Long enseignantId);
    
    /**
     * Identifier les élèves en difficulté sur une période
     */
    List<Object[]> getElevesEnDifficulte(LocalDate debut, LocalDate fin, double seuil);
    
    // ========== GESTION DES APPRÉCIATIONS ==========
    
    /**
     * Générer automatiquement l'appréciation basée sur la note
     */
    String genererAppreciation(Double noteObtenue, Double noteMax);
    
    /**
     * Modifier manuellement une appréciation
     */
    NoteEvaluationDTO modifierAppreciation(Long noteId, String nouvelleAppreciation);
    
    // ========== VALIDATION ET CONTRÔLES ==========
    
    /**
     * Vérifier si une note peut être modifiée
     */
    boolean peutEtreModifiee(Long noteId);
    
    /**
     * Vérifier si toutes les notes d'une évaluation sont saisies
     */
    boolean toutesNotesSaisies(Long evaluationId);
    
    /**
     * Obtenir le nombre de notes restantes à saisir
     */
    long getNombreNotesRestantes(Long evaluationId);
    
    // ========== UTILITAIRES ==========
    
    /**
     * Conversion entité vers DTO
     */
    NoteEvaluationDTO mapToDTO(NoteEvaluation noteEvaluation);
    
    /**
     * Conversion DTO vers entité
     */
    NoteEvaluation mapToEntity(NoteEvaluationDTO noteEvaluationDTO);
}