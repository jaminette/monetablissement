package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EvaluationService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteEvaluationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationRepository evaluationRepository;
    private final NoteEvaluationRepository noteEvaluationRepository;
    private final EnseignantRepository enseignantRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EleveRepository eleveRepository;
    private final NoteEvaluationService noteEvaluationService;
    private final NoteSynchronisationService noteSynchronisationService;
    private final mon_etab.ci.projet_mon_etab_v11.service.NotificationService notifications;
    private final mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire calendrier;
    private final mon_etab.ci.projet_mon_etab_v11.service.BaremeService baremeService;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;

    /** Refuse toute modification de notes d'une période verrouillée ou d'une année clôturée. */
    private void verifierPeriodeOuverte(LocalDate date) {
        if (calendrier.estVerrouillee(date)) {
            throw new IllegalStateException("Période close : les notes de cette évaluation ne peuvent plus être modifiées.");
        }
    }

    // ========== GESTION PAR LE PROFESSEUR ==========

    @Override
    public EvaluationDTO annoncerEvaluation(EvaluationDTO evaluationDTO) {
        log.info("Annonce d'une nouvelle évaluation par l'enseignant ID: {}", evaluationDTO.getEnseignant().getId());

        validateEvaluationData(evaluationDTO);
        verifierPeriodeOuverte(evaluationDTO.getDateEvaluation());

        Evaluation evaluation = Evaluation.builder()
                .typeNote(evaluationDTO.getTypeNote())
                .dateEvaluation(evaluationDTO.getDateEvaluation())
                .dureeMinutes(evaluationDTO.getDureeMinutes())
                .description(evaluationDTO.getDescription())
                .dateAnnonce(LocalDateTime.now())
                .statut(Evaluation.StatutEvaluation.ANNONCEE)
                .visible(true)
                .build();

        setEvaluationRelations(evaluation, evaluationDTO);

        evaluation = evaluationRepository.save(evaluation);

        noteEvaluationService.initialiserNotesEvaluation(evaluation.getId());

        log.info("✅ Évaluation annoncée avec succès - ID: {}, Type: {}, Date: {}",
                evaluation.getId(), evaluation.getTypeNote(), evaluation.getDateEvaluation());

        return mapToDTO(evaluation);
    }

    @Override
    public EvaluationDTO modifierEvaluation(Long id, EvaluationDTO evaluationDTO) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));

        // Vérifier propriétaire si enseignantId fourni
        if (evaluationDTO.getEnseignantId() != null &&
                !evaluation.getEnseignant().getId().equals(evaluationDTO.getEnseignantId())) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }

        if (!peutEtreModifiee(id)) {
            throw new RuntimeException("Cette évaluation ne peut plus être modifiée");
        }

        evaluation.setTypeNote(evaluationDTO.getTypeNote());
        evaluation.setDateEvaluation(evaluationDTO.getDateEvaluation());
        evaluation.setDureeMinutes(evaluationDTO.getDureeMinutes());
        evaluation.setDescription(evaluationDTO.getDescription());

        if (evaluationDTO.getClasse() != null) {
            Classe classe = classeRepository.findById(evaluationDTO.getClasse().getId())
                    .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
            evaluation.setClasse(classe);
        }

        if (evaluationDTO.getMatiere() != null) {
            Matiere matiere = matiereRepository.findById(evaluationDTO.getMatiere().getId())
                    .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
            evaluation.setMatiere(matiere);
        }

        evaluation = evaluationRepository.save(evaluation);

        log.info("✅ Évaluation modifiée - ID: {}, Type: {}", evaluation.getId(), evaluationDTO.getTypeNote());
        return mapToDTO(evaluation);
    }

    @Override
    public void supprimerEvaluation(Long id) {
        if (!peutEtreSupprimee(id)) {
            throw new RuntimeException("Cette évaluation ne peut pas être supprimée");
        }
        supprimerEvaluation(id, false);
    }

    /**
     * Supprime une évaluation avec option de forcer pour les évaluations terminées
     */
    public void supprimerEvaluation(Long id, boolean forcerSuppressionTerminee) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));

        if (!forcerSuppressionTerminee && !peutEtreSupprimee(id)) {
            throw new RuntimeException("Cette évaluation ne peut pas être supprimée. Utilisez la suppression forcée pour les évaluations terminées.");
        }

        log.info("🗑️ Début de la suppression de l'évaluation ID: {} (terminée: {}, forcée: {})",
                id, evaluation.getStatut() == Evaluation.StatutEvaluation.TERMINEE, forcerSuppressionTerminee);

        try {
            noteSynchronisationService.supprimerNotesEvaluation(id);
            log.info("✅ Notes synchronisées supprimées avec succès");
        } catch (Exception e) {
            log.warn("⚠️ Erreur lors de la suppression des notes synchronisées: {}", e.getMessage());
        }

        List<NoteEvaluation> notes = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation);
        noteEvaluationRepository.deleteAll(notes);
        log.info("✅ {} notes d'évaluation supprimées", notes.size());

        evaluationRepository.deleteById(id);
        log.info("✅ Évaluation supprimée - ID: {} (était {})", id, evaluation.getStatut());
    }

    @Override
    public EvaluationDTO getEvaluationById(Long evaluationId, Long enseignantId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));

        if (!evaluation.getEnseignant().getId().equals(enseignantId)) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }

        return mapToDTO(evaluation);
    }

    @Override
    public List<EvaluationDTO> getEvaluationsEnseignant(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return evaluationRepository.findByEnseignantOrderByDateEvaluationDesc(enseignant)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsASaisir(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return evaluationRepository.findEvaluationsASaisir(enseignant)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsPourSaisie(Long classeId, String typeNote) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        
        return evaluationRepository.findByClasseAndTypeNoteForSaisie(classe, typeNote)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    // ========== AFFICHAGE POUR LES ÉLÈVES ==========
    
    @Override
    public List<EvaluationDTO> getEvaluationsAVenirPourClasse(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        
        return evaluationRepository.findEvaluationsAVenir(classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsAujourdhui(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        
        return evaluationRepository.findEvaluationsAujourdhui(classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    @Scheduled(cron = "0 0 1 * * ?") // Tous les jours à 1h du matin
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void masquerEvaluationsPassees() {
        // Tâche de nuit, sans utilisateur : elle traite les évaluations de tous les établissements
        execution.executer(mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.RACINE, this::masquerPartout);
    }

    private void masquerPartout() {
        log.info("Masquage automatique des évaluations passées...");
        
        List<Evaluation> evaluationsPassees = evaluationRepository.findAll()
                .stream()
                .filter(e -> e.getDateEvaluation().isBefore(LocalDate.now()) && e.getVisible())
                .collect(Collectors.toList());
        
        for (Evaluation evaluation : evaluationsPassees) {
            evaluation.setVisible(false);
            evaluationRepository.save(evaluation);
        }
        
        log.info("{} évaluations masquées", evaluationsPassees.size());
    }
    
    // ========== CONSULTATION GÉNÉRALE ==========
    
    @Override
    public EvaluationDTO getEvaluationAvecStatistiques(Long id) {
        Evaluation evaluation = evaluationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        EvaluationDTO dto = mapToDTO(evaluation);
        
        // Ajouter les statistiques
        long totalEleves = eleveRepository.countByClasse(evaluation.getClasse());
        long notesSaisies = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation)
                .stream()
                .mapToLong(n -> n.getStatut() != NoteEvaluation.StatutNote.NON_SAISIE ? 1 : 0)
                .sum();
        long absents = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation)
                .stream()
                .mapToLong(n -> n.getStatut() == NoteEvaluation.StatutNote.ABSENT ? 1 : 0)
                .sum();
        
        dto.setNbNotesASaisir(totalEleves);
        dto.setNbNotesSaisies(notesSaisies);
        dto.setNbAbsents(absents);
        
        return dto;
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsClassePeriode(Long classeId, LocalDate debut, LocalDate fin) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        
        return evaluationRepository.findByClasseAndPeriode(classe, debut, fin)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsMatiere(Long matiereId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        
        return evaluationRepository.findByMatiereOrderByDateEvaluationDesc(matiere)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    // ========== VALIDATION DU WORKFLOW ==========
    
    @Override
    public boolean peutEtreModifiee(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Peut être modifiée si pas encore passée et statut ANNONCEE
        return !evaluation.isPassee() && 
               evaluation.getStatut() == Evaluation.StatutEvaluation.ANNONCEE;
    }
    
    @Override
    public boolean peutEtreSupprimee(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Peut être supprimée si pas encore passée et aucune note saisie
        boolean aucuneNoteSaisie = noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation)
                .stream()
                .allMatch(n -> n.getStatut() == NoteEvaluation.StatutNote.NON_SAISIE);
        
        return !evaluation.isPassee() && aucuneNoteSaisie;
    }
    
    @Override
    public boolean estPretePourSaisie(Long evaluationId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        return evaluation.isPassee() && 
               evaluation.getStatut() != Evaluation.StatutEvaluation.TERMINEE;
    }
    
    // ========== UTILITAIRES ==========
    
    @Override
    public EvaluationDTO mapToDTO(Evaluation evaluation) {
        EvaluationDTO dto = EvaluationDTO.builder()
                .id(evaluation.getId())
                .typeNote(evaluation.getTypeNote())
                .dateEvaluation(evaluation.getDateEvaluation())
                .dureeMinutes(evaluation.getDureeMinutes())
                .description(evaluation.getDescription())
                .dateAnnonce(evaluation.getDateAnnonce())
                .statut(evaluation.getStatut())
                .visible(evaluation.getVisible())
                .passee(evaluation.isPassee())
                .doitEtreMasquee(evaluation.doitEtreMasquee())
                .build();
        
        // Relations
        if (evaluation.getEnseignant() != null) {
            dto.setEnseignant(EnseignantDTO.builder()
                    .id(evaluation.getEnseignant().getId())
                    .nom(evaluation.getEnseignant().getNom())
                    .prenom(evaluation.getEnseignant().getPrenom())
                    .build());
        }
        
        if (evaluation.getClasse() != null) {
            dto.setClasse(ClasseDTO.builder()
                    .id(evaluation.getClasse().getId())
                    .nom(evaluation.getClasse().getNom())
                    .build());
        }
        
        if (evaluation.getMatiere() != null) {
            dto.setMatiere(MatiereDTO.builder()
                    .id(evaluation.getMatiere().getId())
                    .nom(evaluation.getMatiere().getNom())
                    .build());
        }
        
        return dto;
    }
    
    @Override
    public Evaluation mapToEntity(EvaluationDTO dto) {
        Evaluation.EvaluationBuilder builder = Evaluation.builder()
                .id(dto.getId())
                .typeNote(dto.getTypeNote())
                .dateEvaluation(dto.getDateEvaluation())
                .dureeMinutes(dto.getDureeMinutes())
                .description(dto.getDescription())
                .dateAnnonce(dto.getDateAnnonce())
                .statut(dto.getStatut())
                .visible(dto.getVisible());
        
        Evaluation evaluation = builder.build();
        setEvaluationRelations(evaluation, dto);
        
        return evaluation;
    }
    
    // ========== MÉTHODES PRIVÉES ==========
    
    private void validateEvaluationData(EvaluationDTO dto) {
        if (dto.getTypeNote() == null || dto.getTypeNote().trim().isEmpty()) {
            throw new RuntimeException("Le type de note est obligatoire");
        }
        if (dto.getDateEvaluation() == null) {
            throw new RuntimeException("La date d'évaluation est obligatoire");
        }
        if (dto.getDateEvaluation().isBefore(LocalDate.now())) {
            throw new RuntimeException("La date d'évaluation ne peut pas être dans le passé");
        }
        if (dto.getDureeMinutes() == null || dto.getDureeMinutes() <= 0) {
            throw new RuntimeException("La durée doit être positive");
        }
    }
    
    private void setEvaluationRelations(Evaluation evaluation, EvaluationDTO dto) {
        if (dto.getEnseignant() != null) {
            Enseignant enseignant = enseignantRepository.findById(dto.getEnseignant().getId())
                    .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
            evaluation.setEnseignant(enseignant);
        }
        
        if (dto.getClasse() != null) {
            Classe classe = classeRepository.findById(dto.getClasse().getId())
                    .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
            evaluation.setClasse(classe);
        }
        
        if (dto.getMatiere() != null) {
            Matiere matiere = matiereRepository.findById(dto.getMatiere().getId())
                    .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
            evaluation.setMatiere(matiere);
        }
    }
    
    // ========== MÉTHODES DE COMPATIBILITÉ ==========
    
    @Override
    public void deleteEvaluation(Long id) {
        supprimerEvaluation(id);
    }
    
    @Override
    public EvaluationDTO getEvaluationById(Long id) {
        return getEvaluationAvecStatistiques(id);
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsByEnseignant(Long enseignantId) {
        return getEvaluationsEnseignant(enseignantId);
    }
    
    @Override
    public EvaluationDTO addEvaluation(EvaluationDTO dto) {
        return annoncerEvaluation(dto);
    }
    
    @Override
    public EvaluationDTO updateEvaluation(Long id, EvaluationDTO dto) {
        return modifierEvaluation(id, dto);
    }
    
    @Override
    public void envoyerNotificationEvaluation(Long evaluationId) {
        log.info("Notification d'évaluation envoyée pour l'évaluation ID: {}", evaluationId);
        // Dans votre nouveau flux, les notifications sont automatiques via l'affichage
    }

    // ========== MÉTHODES POUR LE WORKFLOW ==========
    
    @Override
    public List<EvaluationDTO> getEvaluationsAnnoncees(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return evaluationRepository.findByEnseignantAndStatutOrderByDateEvaluationAsc(
                enseignant, Evaluation.StatutEvaluation.ANNONCEE)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getEvaluationsTerminees(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return evaluationRepository.findByEnseignantAndStatutOrderByDateEvaluationDesc(
                enseignant, Evaluation.StatutEvaluation.TERMINEE)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    // ========== MÉTHODES POUR LES ENDPOINTS REST ==========
    
    @Override
    public List<Object> getNotesEvaluation(Long evaluationId, Long enseignantId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Vérifier que l'enseignant est bien le propriétaire de l'évaluation
        if (!evaluation.getEnseignant().getId().equals(enseignantId)) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }
        
        return noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation)
                .stream()
                .map(note -> {
                    return Map.of(
                        "id", note.getId(),
                        "eleveId", note.getEleve().getId(),
                        "eleveNom", note.getEleve().getNom(),
                        "elevePrenom", note.getEleve().getPrenom(),
                        "note", note.getNoteObtenue() != null ? note.getNoteObtenue() : "",
                        "statut", note.getStatut().name(),
                        "appreciation", note.getAppreciation() != null ? note.getAppreciation() : "",
                        "photo", java.util.Objects.requireNonNullElse(
                                mon_etab.ci.projet_mon_etab_v11.service.PhotoService.url(note.getEleve().getPhotoPath()), "")
                    );
                })
                .collect(Collectors.toList());
    }
    
    @Override
    public void sauvegarderNotes(Long evaluationId, List<Object> notes, Long enseignantId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Vérifier que l'enseignant est bien le propriétaire
        if (!evaluation.getEnseignant().getId().equals(enseignantId)) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }
        verifierPeriodeOuverte(evaluation.getDateEvaluation());
        
        // Traiter chaque note
        for (Object noteData : notes) {
            if (noteData instanceof Map) {
                Map<String, Object> noteMap = (Map<String, Object>) noteData;
                Long noteId = Long.valueOf(noteMap.get("id").toString());
                
                NoteEvaluation noteEvaluation = noteEvaluationRepository.findById(noteId)
                        .orElseThrow(() -> new RuntimeException("Note non trouvée"));
                
                String noteStr = noteMap.get("note").toString();
                if (!noteStr.isEmpty()) {
                    Double noteValue = Double.valueOf(noteStr.replace(',', '.'));
                    if (noteEvaluation.getNoteMax() == null) {
                        noteEvaluation.setNoteMax(BigDecimal.valueOf(baremeService.regles().echelle()));
                    }
                    if (noteValue < 0 || noteValue > noteEvaluation.getNoteMax().doubleValue()) {
                        throw new IllegalArgumentException("Note invalide (" + noteStr + ") : elle doit être comprise entre 0 et "
                                + noteEvaluation.getNoteMax().stripTrailingZeros().toPlainString() + ".");
                    }
                    noteEvaluation.setNoteObtenue(BigDecimal.valueOf(noteValue));
                    noteEvaluation.setStatut(NoteEvaluation.StatutNote.NOTEE);
                    noteEvaluation.genererAppreciation(); // Génération automatique
                    Object saisie = noteMap.get("appreciation");
                    if (saisie != null && !saisie.toString().isBlank()) {
                        // Appréciation écrite par l'enseignant : elle remplace l'appréciation automatique
                        String texte = saisie.toString().trim();
                        noteEvaluation.setAppreciation(texte.length() > 255 ? texte.substring(0, 255) : texte);
                    }
                } else {
                    // Note vide = élève absent
                    noteEvaluation.setNoteObtenue(null);
                    noteEvaluation.setStatut(NoteEvaluation.StatutNote.ABSENT);
                    noteEvaluation.setAppreciation("Absent");
                }
                
                noteEvaluationRepository.save(noteEvaluation);
            }
        }
        
        // Mettre à jour le statut de l'évaluation
        evaluation.setStatut(Evaluation.StatutEvaluation.EN_COURS_SAISIE);
        evaluationRepository.save(evaluation);
        
        log.info("Notes sauvegardées pour l'évaluation ID: {}", evaluationId);
    }
    
    @Override
    public void validerEvaluation(Long evaluationId, Long enseignantId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Vérifier que l'enseignant est bien le propriétaire
        if (!evaluation.getEnseignant().getId().equals(enseignantId)) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }
        verifierPeriodeOuverte(evaluation.getDateEvaluation());
        
        evaluation.setStatut(Evaluation.StatutEvaluation.TERMINEE);
        evaluationRepository.save(evaluation);
        // Chaque élève noté (et son parent) est prévenu de sa note
        for (NoteEvaluation n : noteEvaluationRepository.findByEvaluationOrderByEleveNomAscElevePrenomAsc(evaluation)) {
            if (n.getNoteObtenue() == null || n.getEleve() == null) {
                continue;
            }
            try {
                String note = n.getNoteObtenue().stripTrailingZeros().toPlainString().replace('.', ',') + "/"
                        + (n.getNoteMax() != null ? n.getNoteMax().stripTrailingZeros().toPlainString() : "20");
                String mat = evaluation.getMatiere() != null ? evaluation.getMatiere().getNom() : "";
                String texte = (evaluation.getTypeNote() != null ? evaluation.getTypeNote() : "Évaluation") + " du "
                        + evaluation.getDateEvaluation().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")) + " : " + note + ".";
                notifications.notifier(n.getEleve(), mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification.NOTE, "Nouvelle note en " + mat, texte, "/eleve/notes", false);
                if (n.getEleve().getParent() != null) {
                    notifications.notifier(n.getEleve().getParent(), mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification.NOTE, "Nouvelle note de " + n.getEleve().getPrenom() + " en " + mat,
                            texte, "/parent/enfant/" + n.getEleve().getId() + "/notes", false);
                }
            } catch (RuntimeException ex) {
                log.warn("Notification de note non envoyée : {}", ex.getMessage());
            }
        }
        
        log.info("Évaluation validée - ID: {}", evaluationId);
    }
    
    @Override
    public void supprimerEvaluation(Long evaluationId, Long enseignantId) {
        Evaluation evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new RuntimeException("Évaluation non trouvée"));
        
        // Vérifier que l'enseignant est bien le propriétaire
        if (!evaluation.getEnseignant().getId().equals(enseignantId)) {
            throw new RuntimeException("Accès non autorisé à cette évaluation");
        }
        
        // Utiliser la méthode existante qui fait déjà les vérifications
        supprimerEvaluation(evaluationId);
    }
    
    // ========== MÉTHODES AJAX AVEC FILTRES ==========
    
    @Override
    public List<EvaluationDTO> getEvaluationsASaisirAvecFiltres(Long enseignantId, Long classeId, Long matiereId, String typeNote) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        List<Evaluation> evaluations = evaluationRepository.findEvaluationsASaisir(enseignant);
        
        // Appliquer les filtres
        return evaluations.stream()
                .filter(e -> classeId == null || e.getClasse().getId().equals(classeId))
                .filter(e -> matiereId == null || e.getMatiere().getId().equals(matiereId))
                .filter(e -> typeNote == null || typeNote.isEmpty() || e.getTypeNote().equalsIgnoreCase(typeNote))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public List<EvaluationDTO> getMesEvaluationsAvecFiltres(Long enseignantId, String statut, Long classeId, Long matiereId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        List<Evaluation> evaluations = evaluationRepository.findByEnseignantOrderByDateEvaluationDesc(enseignant);
        
        // Appliquer les filtres
        return evaluations.stream()
                .filter(e -> statut == null || statut.isEmpty() || e.getStatut().name().equalsIgnoreCase(statut))
                .filter(e -> classeId == null || e.getClasse().getId().equals(classeId))
                .filter(e -> matiereId == null || e.getMatiere().getId().equals(matiereId))
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }
    
    @Override
    public Map<String, Object> getEvaluationStats(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        List<Evaluation> evaluations = evaluationRepository.findByEnseignantOrderByDateEvaluationDesc(enseignant);
        
        long totalEvaluations = evaluations.size();
        long evaluationsAnnoncees = evaluations.stream()
                .filter(e -> e.getStatut() == Evaluation.StatutEvaluation.ANNONCEE)
                .count();
        long evaluationsASaisir = evaluations.stream()
                .filter(e -> e.isPassee() && e.getStatut() != Evaluation.StatutEvaluation.TERMINEE)
                .count();
        long evaluationsTerminees = evaluations.stream()
                .filter(e -> e.getStatut() == Evaluation.StatutEvaluation.TERMINEE)
                .count();
        
        return Map.of(
            "totalEvaluations", totalEvaluations,
            "evaluationsAnnoncees", evaluationsAnnoncees,
            "evaluationsASaisir", evaluationsASaisir,
            "evaluationsTerminees", evaluationsTerminees
        );
    }
}