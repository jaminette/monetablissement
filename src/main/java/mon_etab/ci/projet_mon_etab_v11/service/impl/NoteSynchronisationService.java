

package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.GradeType;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NoteSynchronisationService {

    private final NoteRepository noteRepository;
    private final EvaluationRepository evaluationRepository;
    private final NoteEvaluationRepository noteEvaluationRepository;

    @Transactional
    public void synchroniserNotesEvaluation(Long evaluationId) {
        log.info("🔄 Début de la synchronisation pour l'évaluation ID: {}", evaluationId);

        try {
            // Récupérer l'évaluation
            Evaluation evaluation = evaluationRepository.findById(evaluationId)
                    .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));

            log.info("📚 Évaluation trouvée: {} - Date: {} - Matière: {}",
                    evaluation.getTypeNote(), evaluation.getDateEvaluation(), evaluation.getMatiere().getNom());

            // Récupérer toutes les notes de cette évaluation
            List<NoteEvaluation> notesEvaluation = noteEvaluationRepository
                    .findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation);

            log.info("📝 Nombre de notes d'évaluation trouvées: {}", notesEvaluation.size());

            // Déterminer le trimestre en fonction de la date d'évaluation
            Trimestre trimestre = determinerTrimestre(evaluation.getDateEvaluation());
            log.info("📅 Trimestre déterminé: {}", trimestre);

            int notesSynchronisees = 0;

            // Synchroniser chaque note
            for (NoteEvaluation noteEval : notesEvaluation) {
                log.info("🔍 Élève: {} {} - Statut: {} - Note: {}",
                        noteEval.getEleve().getNom(), noteEval.getEleve().getPrenom(),
                        noteEval.getStatut(), noteEval.getNoteObtenue());

                if (noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE && noteEval.getNoteObtenue() != null) {
                    // Vérifier si une note existe déjà pour cet élève et cette évaluation
                    Note existingNote = noteRepository.findByEvaluationIdAndEleve(evaluationId, noteEval.getEleve());

                    if (existingNote != null) {
                        // Mettre à jour la note existante
                        existingNote.setValeur(noteEval.getNoteObtenue().doubleValue());
                        existingNote.setAppreciation(noteEval.getAppreciation());
                        existingNote.setType(mapTypeEvaluationToGradeType(evaluation.getTypeNote()));
                        existingNote.setTrimestre(trimestre);

                        Note savedNote = noteRepository.save(existingNote);
                        log.debug("🔄 Note mise à jour pour {}: {} - ID: {}",
                                noteEval.getEleve().getNom(), savedNote.getValeur(), savedNote.getId());
                    } else {
                        // Créer une nouvelle note avec lien vers l'évaluation
                        Note note = Note.builder()
                                .eleve(noteEval.getEleve())
                                .matiere(evaluation.getMatiere())
                                .valeur(noteEval.getNoteObtenue().doubleValue())
                                .appreciation(noteEval.getAppreciation())
                                .type(mapTypeEvaluationToGradeType(evaluation.getTypeNote()))
                                .trimestre(trimestre)
                                .evaluationId(evaluationId) // ✅ Nouveau : lien vers l'évaluation
                                .build();

                        Note savedNote = noteRepository.save(note);
                        log.debug("✅ Note créée pour {}: {} - ID: {}",
                                noteEval.getEleve().getNom(), savedNote.getValeur(), savedNote.getId());
                    }

                    notesSynchronisees++;
                }
            }

            log.info("✨ Synchronisation terminée avec succès! {} notes synchronisées sur {} au total",
                    notesSynchronisees, notesEvaluation.size());

        } catch (Exception e) {
            log.error("❌ Erreur lors de la synchronisation pour l'évaluation ID: {}", evaluationId, e);
            throw e;
        }
    }

    // Méthode pour déterminer le trimestre selon la date
    private Trimestre determinerTrimestre(LocalDate dateEvaluation) {
        int mois = dateEvaluation.getMonthValue();

        // Trimestre 1: Septembre, Octobre, Novembre, Décembre
        if (mois >= 9 || mois == 12) {
            return Trimestre.TRIMESTRE1;
        }
        // Trimestre 2: Janvier, Février, Mars
        else if (mois >= 1 && mois <= 3) {
            return Trimestre.TRIMESTRE2;
        }
        // Trimestre 3: Avril, Mai, Juin
        else {
            return Trimestre.TRIMESTRE3;
        }
    }

    // Mapper le type d'évaluation vers GradeType
    private GradeType mapTypeEvaluationToGradeType(String typeNote) {
        if (typeNote == null) return GradeType.TEST;

        String type = typeNote.toLowerCase();
        if (type.contains("contrôle") || type.contains("ds") || type.contains("devoir surveillé") || type.contains("test")) {
            return GradeType.TEST;
        } else if (type.contains("dm") || type.contains("devoir maison") || type.contains("homework")) {
            return GradeType.HOMEWORK;
        } else if (type.contains("examen") || type.contains("exam")) {
            return GradeType.EXAM;
        } else if (type.contains("participation") || type.contains("oral")) {
            return GradeType.PARTICIPATION;
        } else if (type.contains("projet") || type.contains("project")) {
            return GradeType.PROJECT;
        } else {
            return GradeType.TEST; // Défaut
        }
    }

    /**
     * Supprime toutes les notes synchronisées d'une évaluation supprimée
     */
    @Transactional
    public void supprimerNotesEvaluation(Long evaluationId) {
        log.info("🗑️ Début de la suppression des notes synchronisées pour l'évaluation ID: {}", evaluationId);

        try {
            // Récupérer l'évaluation
            Evaluation evaluation = evaluationRepository.findById(evaluationId)
                    .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));

            log.info("📚 Évaluation trouvée: {} - Date: {} - Matière: {}",
                    evaluation.getTypeNote(), evaluation.getDateEvaluation(), evaluation.getMatiere().getNom());

            // Supprimer directement toutes les notes synchronisées de cette évaluation
            List<Note> notesASupprimer = noteRepository.findByEvaluationId(evaluationId);

            if (!notesASupprimer.isEmpty()) {
                noteRepository.deleteAll(notesASupprimer);
                log.info("✨ Suppression terminée avec succès! {} notes synchronisées supprimées", notesASupprimer.size());
            } else {
                log.info("ℹ️ Aucune note synchronisée trouvée pour cette évaluation");
            }

        } catch (Exception e) {
            log.error("❌ Erreur lors de la suppression des notes pour l'évaluation ID: {}", evaluationId, e);
            throw e;
        }
    }

    /**
     * Met à jour les notes synchronisées d'une évaluation modifiée
     * Utilise maintenant la logique intégrée dans synchroniserNotesEvaluation
     */
    @Transactional
    public void mettreAJourNotesEvaluation(Long evaluationId) {
        log.info("🔄 Début de la mise à jour des notes synchronisées pour l'évaluation ID: {}", evaluationId);

        try {
            // La synchronisation gère maintenant automatiquement les mises à jour
            synchroniserNotesEvaluation(evaluationId);

            log.info("✨ Mise à jour terminée avec succès pour l'évaluation ID: {}", evaluationId);

        } catch (Exception e) {
            log.error("❌ Erreur lors de la mise à jour des notes pour l'évaluation ID: {}", evaluationId, e);
            throw e;
        }
    }
}
