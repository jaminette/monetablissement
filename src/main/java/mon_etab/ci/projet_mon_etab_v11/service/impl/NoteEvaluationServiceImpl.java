package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EnseignantService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteEvaluationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NoteEvaluationServiceImpl implements NoteEvaluationService {
    
    private final NoteEvaluationRepository noteEvaluationRepository;
    private final EvaluationRepository evaluationRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final MatiereRepository matiereRepository;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final mon_etab.ci.projet_mon_etab_v11.service.BaremeService baremeService;
    
    // ========== SAISIE DES NOTES PAR LE PROFESSEUR ==========
    
    @Override
    public void initialiserNotesEvaluation(Long evaluationId) {
        log.info("Initialisation des notes pour l'évaluation ID: {}", evaluationId);
        
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Récupérer tous les élèves de la classe
        List<Eleve> elevesClasse = eleveRepository.findByClasse(evaluation.getClasse());
        
        for (Eleve eleve : elevesClasse) {
            // Vérifier si une note existe déjà
            if (noteEvaluationRepository.findByEvaluationAndEleve(evaluation, eleve).isEmpty()) {
                NoteEvaluation noteEvaluation = NoteEvaluation.builder()
                        .evaluation(evaluation)
                        .eleve(eleve)
                        .enseignant(evaluation.getEnseignant())
                        .statut(NoteEvaluation.StatutNote.NON_SAISIE)
                        .noteMax(BigDecimal.valueOf(baremeService.regles().echelle())) // Échelle du barème (10, 20 ou 100)
                        .build();
                
                noteEvaluationRepository.save(noteEvaluation);
            }
        }
        
        log.info("Notes initialisées pour {} élèves", elevesClasse.size());
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<NoteEvaluationDTO.SaisieRapideDTO> getGrilleSaisie(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        List<NoteEvaluation> notes = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation);
        
        return notes.stream()
                .map(note -> NoteEvaluationDTO.SaisieRapideDTO.builder()
                        .eleveId(note.getEleve().getId())
                        .eleveNom(note.getEleve().getNom())
                        .elevePrenom(note.getEleve().getPrenom())
                        .noteObtenue(note.getNoteObtenue())
                        .statut(note.getStatut())
                        .appreciation(note.getAppreciation())
                        .build())
                .collect(Collectors.toList());
    }
    
    @Override
    public NoteEvaluationDTO saisirNote(Long evaluationId, Long eleveId, NoteEvaluationDTO noteDTO) {
        log.info("Saisie de note - Évaluation: {}, Élève: {}", evaluationId, eleveId);
        
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        NoteEvaluation noteEvaluation = noteEvaluationRepository.findByEvaluationAndEleve(evaluation, eleve)
                .orElseThrow(() -> new RuntimeException("Note non trouvée"));
        
        // Mise à jour des données
        if (noteDTO.getStatut() == NoteEvaluation.StatutNote.ABSENT) {
            // Élève absent
            noteEvaluation.setStatut(NoteEvaluation.StatutNote.ABSENT);
            noteEvaluation.setNoteObtenue(null);
            noteEvaluation.setAppreciation("Élève absent");
        } else if (noteDTO.getNoteObtenue() != null) {
            // Note saisie
            validateNote(noteDTO.getNoteObtenue(), noteEvaluation.getNoteMax());
            
            noteEvaluation.setNoteObtenue(noteDTO.getNoteObtenue());
            noteEvaluation.setStatut(NoteEvaluation.StatutNote.NOTEE);
            noteEvaluation.genererAppreciation(); // Génération automatique
        } else {
            // Réinitialisation
            noteEvaluation.setStatut(NoteEvaluation.StatutNote.NON_SAISIE);
            noteEvaluation.setNoteObtenue(null);
            noteEvaluation.setAppreciation(null);
        }
        
        noteEvaluation.setDateSaisie(LocalDateTime.now());
        noteEvaluation = noteEvaluationRepository.save(noteEvaluation);
        
        // Mettre à jour le statut de l'évaluation si nécessaire
        updateEvaluationStatus(evaluation);
        
        return mapToDTO(noteEvaluation);
    }
    
    @Override
    public List<NoteEvaluationDTO> saisirNotesEvaluation(Long evaluationId, List<NoteEvaluationDTO.SaisieRapideDTO> notes) {
        log.info("Saisie en lot de {} notes pour l'évaluation ID: {}", notes.size(), evaluationId);
        
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        List<NoteEvaluationDTO> result = new ArrayList<>();
        
        for (NoteEvaluationDTO.SaisieRapideDTO saisie : notes) {
            try {
                NoteEvaluation noteEvaluation = noteEvaluationRepository
                        .findByEvaluationAndEleve(evaluation, 
                                eleveRepository.findById(saisie.getEleveId())
                                        .orElseThrow(() -> new RuntimeException("Élève non trouvé")))
                        .orElseThrow(() -> new RuntimeException("Note non trouvée"));
                
                // Traitement selon le statut
                if (saisie.getStatut() == NoteEvaluation.StatutNote.ABSENT) {
                    noteEvaluation.setStatut(NoteEvaluation.StatutNote.ABSENT);
                    noteEvaluation.setNoteObtenue(null);
                    noteEvaluation.setAppreciation("Élève absent");
                } else if (saisie.getNoteObtenue() != null) {
                    validateNote(saisie.getNoteObtenue(), noteEvaluation.getNoteMax());
                    
                    noteEvaluation.setNoteObtenue(saisie.getNoteObtenue());
                    noteEvaluation.setStatut(NoteEvaluation.StatutNote.NOTEE);
                    
                    // Utiliser l'appréciation personnalisée si fournie, sinon générer automatiquement
                    if (saisie.getAppreciation() != null && !saisie.getAppreciation().trim().isEmpty()) {
                        noteEvaluation.setAppreciation(saisie.getAppreciation());
                    } else {
                        noteEvaluation.genererAppreciation();
                    }
                } else {
                    // Case vide = considéré comme absent selon votre spécification
                    noteEvaluation.setStatut(NoteEvaluation.StatutNote.ABSENT);
                    noteEvaluation.setNoteObtenue(null);
                    noteEvaluation.setAppreciation("Élève absent");
                }
                
                noteEvaluation.setDateSaisie(LocalDateTime.now());
                noteEvaluation = noteEvaluationRepository.save(noteEvaluation);
                
                result.add(mapToDTO(noteEvaluation));
                
            } catch (Exception e) {
                log.error("Erreur lors de la saisie de la note pour l'élève ID: {}", saisie.getEleveId(), e);
                throw new RuntimeException("Erreur lors de la saisie de la note pour " + saisie.getEleveNomComplet() + ": " + e.getMessage());
            }
        }
        
        // Mettre à jour le statut de l'évaluation
        updateEvaluationStatus(evaluation);
        
        log.info("Saisie en lot terminée avec succès");
        return result;
    }
    
    @Override
    public void validerSaisieEvaluation(Long evaluationId) {
        log.info("Validation de la saisie pour l'évaluation ID: {}", evaluationId);
        
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Vérifier que toutes les notes sont saisies (ou marquées comme absentes)
        long notesNonSaisies = noteEvaluationRepository.countNotesNonSaisies(evaluation);
        
        if (notesNonSaisies > 0) {
            throw new RuntimeException("Il reste " + notesNonSaisies + " note(s) non saisie(s)");
        }
        
        evaluation.setStatut(Evaluation.StatutEvaluation.TERMINEE);
        evaluationRepository.save(evaluation);
        
        log.info("Saisie validée et évaluation terminée - ID: {}", evaluationId);
    }
    
    @Override
    public NoteEvaluationDTO marquerAbsent(Long evaluationId, Long eleveId) {
        NoteEvaluationDTO noteDTO = new NoteEvaluationDTO();
        noteDTO.setStatut(NoteEvaluation.StatutNote.ABSENT);
        
        return saisirNote(evaluationId, eleveId, noteDTO);
    }
    
    // ========== CONSULTATION DES NOTES PAR L'ÉLÈVE ==========
    
    @Override
    @Transactional(readOnly = true)
    public List<NoteEvaluationDTO> getNotesEleve(Long eleveId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        return noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(note -> note.getStatut() != NoteEvaluation.StatutNote.NON_SAISIE)
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<NoteEvaluationDTO> getNotesElevePeriode(Long eleveId, LocalDate debut, LocalDate fin) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        return noteEvaluationRepository.findByEleveAndPeriode(eleve, debut, fin)
                .stream()
                .filter(note -> note.getStatut() != NoteEvaluation.StatutNote.NON_SAISIE)
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<NoteEvaluationDTO> getNotesEleveMatiere(Long eleveId, Long matiereId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        
        return noteEvaluationRepository.findByEleveAndMatiere(eleve, matiere)
                .stream()
                .filter(note -> note.getStatut() != NoteEvaluation.StatutNote.NON_SAISIE)
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    @Transactional(readOnly = true)
    public Double getMoyenneElevePeriode(Long eleveId, LocalDate debut, LocalDate fin) {
        List<NoteEvaluationDTO> notes = getNotesElevePeriode(eleveId, debut, fin);
        
        List<Double> notesValides = notes.stream()
                .filter(note -> !note.isAbsent() && note.getNoteObtenue() != null)
                .map(note -> note.getNoteObtenue().doubleValue())
                .collect(Collectors.toList());
        
        if (notesValides.isEmpty()) {
            return null;
        }
        
        return notesValides.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<Object[]> getMoyennesEleveParMatiere(Long eleveId, LocalDate debut, LocalDate fin) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        return noteEvaluationRepository.getMoyennesParMatiere(eleve, debut, fin);
    }
    
    // ========== STATISTIQUES ET ANALYSE ==========
    
    @Override
    @Transactional(readOnly = true)
    public Object[] getStatistiquesEvaluation(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        List<Object[]> stats = noteEvaluationRepository.getStatistiquesEvaluation(evaluation);
        return stats.toArray();
    }
    
    @Override
    @Transactional(readOnly = true)
    public Double getMoyenneClasse(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        return noteEvaluationRepository.getMoyenneClasse(evaluation).orElse(null);
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<NoteEvaluationDTO> getNotesASaisir(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return noteEvaluationRepository.findNotesASaisir(enseignant)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    @Transactional(readOnly = true)
    public List<Object[]> getElevesEnDifficulte(LocalDate debut, LocalDate fin, double seuil) {
        return noteEvaluationRepository.getElevesEnDifficulte(debut, fin, seuil);
    }
    
    // ========== GESTION DES APPRÉCIATIONS ==========
    
    @Override
    public String genererAppreciation(Double noteObtenue, Double noteMax) {
        if (noteObtenue == null || noteMax == null || noteMax == 0) {
            return "Note non valide";
        }
        
        double pourcentage = (noteObtenue / noteMax) * 100;
        
        if (pourcentage >= 90) return "Excellent travail";
        if (pourcentage >= 80) return "Très bien";
        if (pourcentage >= 70) return "Bien";
        if (pourcentage >= 60) return "Assez bien";
        if (pourcentage >= 50) return "Passable";
        if (pourcentage >= 40) return "Insuffisant";
        return "Très insuffisant";
    }
    
    @Override
    public NoteEvaluationDTO modifierAppreciation(Long noteId, String nouvelleAppreciation) {
        NoteEvaluation note = noteEvaluationRepository.findById(noteId)
                .orElseThrow(() -> new RuntimeException("Note non trouvée"));
        
        if (!peutEtreModifiee(noteId)) {
            throw new RuntimeException("Cette note ne peut plus être modifiée");
        }
        
        note.setAppreciation(nouvelleAppreciation);
        note.setDateSaisie(LocalDateTime.now());
        note = noteEvaluationRepository.save(note);
        
        return mapToDTO(note);
    }
    
    // ========== VALIDATION ET CONTRÔLES ==========
    
    @Override
    public boolean peutEtreModifiee(Long noteId) {
        NoteEvaluation note = noteEvaluationRepository.findById(noteId)
                .orElseThrow(() -> new RuntimeException("Note non trouvée"));
        
        return note.getEvaluation().getStatut() != Evaluation.StatutEvaluation.TERMINEE;
    }
    
    @Override
    public boolean toutesNotesSaisies(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        return noteEvaluationRepository.countNotesNonSaisies(evaluation) == 0;
    }
    
    @Override
    public long getNombreNotesRestantes(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        return noteEvaluationRepository.countNotesNonSaisies(evaluation);
    }
    
    // ========== UTILITAIRES ==========
    
    @Override
    public NoteEvaluationDTO mapToDTO(NoteEvaluation noteEvaluation) {
        NoteEvaluationDTO dto = NoteEvaluationDTO.builder()
                .id(noteEvaluation.getId())
                .noteObtenue(noteEvaluation.getNoteObtenue())
                .noteMax(noteEvaluation.getNoteMax())
                .statut(noteEvaluation.getStatut())
                .appreciation(noteEvaluation.getAppreciation())
                .dateSaisie(noteEvaluation.getDateSaisie())
                .pourcentage(noteEvaluation.getPourcentage())
                .build();
        
        // Relations
        if (noteEvaluation.getEleve() != null) {
            dto.setEleve(eleveService.mapToDTO(noteEvaluation.getEleve()));
        }
        
        if (noteEvaluation.getEnseignant() != null) {
            dto.setEnseignant(enseignantService.mapToDTO(noteEvaluation.getEnseignant()));
        }
        
        if (noteEvaluation.getEvaluation() != null) {
            dto.setEvaluation(EvaluationDTO.builder()
                    .id(noteEvaluation.getEvaluation().getId())
                    .typeNote(noteEvaluation.getEvaluation().getTypeNote())
                    .dateEvaluation(noteEvaluation.getEvaluation().getDateEvaluation())
                    .build());
        }
        
        return dto;
    }
    
    @Override
    public NoteEvaluation mapToEntity(NoteEvaluationDTO dto) {
        return NoteEvaluation.builder()
                .id(dto.getId())
                .noteObtenue(dto.getNoteObtenue())
                .noteMax(dto.getNoteMax())
                .statut(dto.getStatut())
                .appreciation(dto.getAppreciation())
                .dateSaisie(dto.getDateSaisie())
                .build();
    }
    
    // ========== MÉTHODES PRIVÉES ==========
    
    private void validateNote(BigDecimal note, BigDecimal noteMax) {
        if (note.compareTo(BigDecimal.ZERO) < 0) {
            throw new RuntimeException("La note ne peut pas être négative");
        }
        if (note.compareTo(noteMax) > 0) {
            throw new RuntimeException("La note ne peut pas être supérieure à la note maximale (" + noteMax + ")");
        }
    }
    
    private void updateEvaluationStatus(Evaluation evaluation) {
        long notesNonSaisies = noteEvaluationRepository.countNotesNonSaisies(evaluation);
        
        if (evaluation.getStatut() == Evaluation.StatutEvaluation.ANNONCEE && notesNonSaisies > 0) {
            // Des notes ont été saisies, passer en "EN_COURS_SAISIE"
            long totalNotes = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation).size();
            if (notesNonSaisies < totalNotes) {
                evaluation.setStatut(Evaluation.StatutEvaluation.EN_COURS_SAISIE);
                evaluationRepository.save(evaluation);
            }
        }
    }
}