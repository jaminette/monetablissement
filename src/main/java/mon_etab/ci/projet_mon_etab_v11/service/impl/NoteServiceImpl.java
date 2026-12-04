package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.NoteDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.NotesParMatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.entity.Note;
import mon_etab.ci.projet_mon_etab_v11.entity.NoteEvaluation;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.NoteEvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.NoteRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class NoteServiceImpl implements NoteService {

    private final NoteRepository noteRepository;
    private final NoteEvaluationRepository noteEvaluationRepository;
    private final EleveRepository eleveRepository;
    private final MatiereRepository matiereRepository;

    @Override
    public NoteDTO saveNote(NoteDTO dto) {
        Eleve eleve = eleveRepository.findById(dto.getEleve().getId())
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        Matiere matiere = matiereRepository.findById(dto.getMatiere().getId())
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));

        Note note = Note.builder()
                .eleve(eleve)
                .matiere(matiere)
                .valeur(dto.getValeur())
                .appreciation(dto.getAppreciation())
                .type(dto.getType())
                .trimestre(dto.getTrimestre())
                .build();

        return mapToDTO(noteRepository.save(note));
    }

    @Override
    public void deleteNote(Long noteId) {
        noteRepository.deleteById(noteId);
    }

    @Override
    public List<NoteDTO> getNotesByEleve(Long eleveId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        // Lire depuis NoteEvaluation au lieu de Note
        return noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .map(this::mapNoteEvaluationToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<NoteDTO> getNotesByEleveAndTrimestre(Long eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        // Lire depuis NoteEvaluation au lieu de Note
        return noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .filter(noteEval -> determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation()).equals(trimestre))
                .map(this::mapNoteEvaluationToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<NoteDTO> getNotesByEleveAndMatiere(Long eleveId, Long matiereId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        
        // Lire depuis NoteEvaluation au lieu de Note
        return noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .filter(noteEval -> noteEval.getEvaluation().getMatiere().getId().equals(matiereId))
                .map(this::mapNoteEvaluationToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<NoteDTO> getNotesByMatiereAndTrimestre(Long matiereId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        
        // Utiliser la nouvelle méthode du repository
        LocalDate[] periode = calculerPeriodeTrimestre(trimestre);
        return noteEvaluationRepository.findByMatiereAndPeriode(matiere, periode[0], periode[1])
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .map(this::mapNoteEvaluationToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public Double calculerMoyenneTrimestrielle(Long eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        // Lire depuis NoteEvaluation au lieu de Note
        List<NoteEvaluation> notes = noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .filter(noteEval -> determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation()).equals(trimestre))
                .collect(Collectors.toList());
                
        return notes.isEmpty() ? 0.0 :
                notes.stream().mapToDouble(noteEval -> noteEval.getNoteObtenue().doubleValue()).average().orElse(0.0);
    }

    @Override
    public Double calculerMoyenneParMatiere(Long eleveId, Long matiereId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));

        // Lire depuis NoteEvaluation au lieu de Note
        List<NoteEvaluation> notes = noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)
                .stream()
                .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                .filter(noteEval -> noteEval.getEvaluation().getMatiere().getId().equals(matiereId))
                .filter(noteEval -> determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation()).equals(trimestre))
                .collect(Collectors.toList());
                
        return notes.isEmpty() ? null :
                notes.stream().mapToDouble(noteEval -> noteEval.getNoteObtenue().doubleValue()).average().orElse(0.0);
    }

    @Override
    public Integer calculerRangParMatiere(Long eleveId, Long matiereId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));

        if (eleve.getClasse() == null) return null;

        // Récupérer tous les élèves de la classe
        List<Eleve> elevesClasse = eleveRepository.findByClasse(eleve.getClasse());

        // Calculer les moyennes de tous les élèves pour cette matière et ce trimestre
        List<Double> moyennes = elevesClasse.stream()
                .map(e -> {
                    List<NoteEvaluation> notes = noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(e)
                            .stream()
                            .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                            .filter(noteEval -> noteEval.getEvaluation().getMatiere().getId().equals(matiereId))
                            .filter(noteEval -> determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation()).equals(trimestre))
                            .collect(Collectors.toList());
                    return notes.isEmpty() ? 0.0 :
                            notes.stream().mapToDouble(noteEval -> noteEval.getNoteObtenue().doubleValue()).average().orElse(0.0);
                })
                .sorted((a, b) -> Double.compare(b, a)) // Tri décroissant
                .collect(Collectors.toList());

        // Calculer la moyenne de l'élève actuel
        Double moyenneEleve = calculerMoyenneParMatiere(eleveId, matiereId, trimestre);
        if (moyenneEleve == null) return null;

        // Trouver le rang
        for (int i = 0; i < moyennes.size(); i++) {
            if (Math.abs(moyennes.get(i) - moyenneEleve) < 0.01) { // Comparaison avec tolérance
                return i + 1;
            }
        }

        return moyennes.size(); // Par défaut, dernier rang
    }

    @Override
    public List<NotesParMatiereDTO> getNotesGroupeesParMatiere(Long eleveId, mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        log.info("🔍 Récupération notes groupées - Élève ID: {}, Trimestre: {}", eleveId, trimestre);

        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));

        log.info("📚 Élève trouvé: {} {}", eleve.getNom(), eleve.getPrenom());

        // ÉTAPE 1: Essayer d'abord avec NoteEvaluation
        List<NoteEvaluation> toutesLesNotesEval = noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve);
        log.info("🔍 DIAGNOSTIC - Total notes évaluation pour l'élève: {}", toutesLesNotesEval.size());
        
        if (!toutesLesNotesEval.isEmpty()) {
            for (NoteEvaluation noteEval : toutesLesNotesEval) {
                log.info("📝 Note trouvée: Matière={}, Note={}, Statut={}, Date={}", 
                    noteEval.getEvaluation().getMatiere().getNom(),
                    noteEval.getNoteObtenue(),
                    noteEval.getStatut(),
                    noteEval.getEvaluation().getDateEvaluation());
            }

            // Filtrer par statut NOTEE
            List<NoteEvaluation> notesNotees = toutesLesNotesEval.stream()
                    .filter(noteEval -> noteEval.getStatut() == NoteEvaluation.StatutNote.NOTEE)
                    .collect(Collectors.toList());
            log.info("🔍 Notes avec statut NOTEE: {}", notesNotees.size());

            // Filtrer par trimestre
            List<NoteEvaluation> notesEvaluations = notesNotees.stream()
                    .filter(noteEval -> {
                        mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestreNote = 
                            determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation());
                        log.info("📅 Note date: {}, Trimestre calculé: {}, Trimestre recherché: {}", 
                            noteEval.getEvaluation().getDateEvaluation(), trimestreNote, trimestre);
                        return trimestreNote.equals(trimestre);
                    })
                    .collect(Collectors.toList());
            
            log.info("📝 Notes d'évaluation trouvées pour ce trimestre: {}", notesEvaluations.size());

            // Si aucune note pour ce trimestre, essayer avec toutes les notes comme fallback
            if (notesEvaluations.isEmpty() && !notesNotees.isEmpty()) {
                log.warn("⚠️ FALLBACK - Aucune note pour le trimestre {}, utilisation de toutes les notes notées", trimestre);
                notesEvaluations = notesNotees;
            }

            if (!notesEvaluations.isEmpty()) {
                // Grouper par matière
                Map<Matiere, List<NoteEvaluation>> notesParMatiere = notesEvaluations.stream()
                        .collect(Collectors.groupingBy(noteEval -> noteEval.getEvaluation().getMatiere()));

                log.info("📊 Matières avec notes: {}", notesParMatiere.keySet().stream()
                        .map(Matiere::getNom)
                        .collect(Collectors.joining(", ")));

                // Calculer le nombre total d'élèves dans la classe
                int totalEleves = eleve.getClasse() != null ?
                        eleveRepository.findByClasse(eleve.getClasse()).size() : 0;

                return notesParMatiere.entrySet().stream()
                        .map(entry -> {
                            Matiere matiere = entry.getKey();
                            List<NoteEvaluation> notesMatiere = entry.getValue();

                            log.info("🎯 Traitement matière: {} avec {} notes", matiere.getNom(), notesMatiere.size());

                            // Convertir les notes en DTO
                            List<NoteDTO> notesDTO = notesMatiere.stream()
                                    .map(this::mapNoteEvaluationToDTO)
                                    .collect(Collectors.toList());

                            // Calculer moyenne et rang
                            Double moyenne = calculerMoyenneParMatiere(eleveId, matiere.getId(), trimestre);
                            Integer rang = calculerRangParMatiere(eleveId, matiere.getId(), trimestre);

                            log.info("📈 Matière: {}, Notes DTO: {}, Moyenne: {}, Rang: {}", 
                                matiere.getNom(), notesDTO.size(), moyenne, rang);

                            return NotesParMatiereDTO.builder()
                                    .matiere(MatiereDTO.builder()
                                            .id(matiere.getId())
                                            .nom(matiere.getNom())
                                            .build())
                                    .notes(notesDTO)
                                    .moyenne(moyenne)
                                    .rang(rang)
                                    .totalEleves(totalEleves)
                                    .trimestre(trimestre)
                                    .build();
                        })
                        .collect(Collectors.toList());
            }
        }

        // ÉTAPE 2: FALLBACK - Utiliser les anciennes données Note si NoteEvaluation est vide
        log.warn("⚠️ FALLBACK COMPLET - Utilisation des anciennes données Note");
        List<Note> anciennesNotes = noteRepository.findByEleveAndTrimestre(eleve, trimestre);
        log.info("📝 Anciennes notes trouvées: {}", anciennesNotes.size());

        if (anciennesNotes.isEmpty()) {
            // Essayer avec toutes les notes de l'élève
            anciennesNotes = noteRepository.findByEleve(eleve);
            log.info("📝 Toutes les anciennes notes de l'élève: {}", anciennesNotes.size());
        }

        // Grouper par matière
        Map<Matiere, List<Note>> notesParMatiere = anciennesNotes.stream()
                .collect(Collectors.groupingBy(Note::getMatiere));

        // Calculer le nombre total d'élèves dans la classe
        int totalEleves = eleve.getClasse() != null ?
                eleveRepository.findByClasse(eleve.getClasse()).size() : 0;

        return notesParMatiere.entrySet().stream()
                .map(entry -> {
                    Matiere matiere = entry.getKey();
                    List<Note> notesMatiere = entry.getValue();

                    log.info("🎯 Traitement matière (anciennes données): {} avec {} notes", matiere.getNom(), notesMatiere.size());

                    // Convertir les notes en DTO
                    List<NoteDTO> notesDTO = notesMatiere.stream()
                            .map(this::mapToDTO)
                            .collect(Collectors.toList());

                    // Calculer moyenne (simple)
                    Double moyenne = notesMatiere.stream()
                            .mapToDouble(Note::getValeur)
                            .average()
                            .orElse(0.0);

                    return NotesParMatiereDTO.builder()
                            .matiere(MatiereDTO.builder()
                                    .id(matiere.getId())
                                    .nom(matiere.getNom())
                                    .build())
                            .notes(notesDTO)
                            .moyenne(moyenne)
                            .rang(1) // Rang par défaut
                            .totalEleves(totalEleves)
                            .trimestre(trimestre)
                            .build();
                })
                .collect(Collectors.toList());
    }

    // Mapping Note -> NoteDTO
    private NoteDTO mapToDTO(Note note) {
        return NoteDTO.builder()
                .id(note.getId())
                .eleve(EleveDTO.builder()
                        .id(note.getEleve().getId())
                        .nom(note.getEleve().getNom())
                        .prenom(note.getEleve().getPrenom())
                        .email(note.getEleve().getEmail()) // si disponible
                        .classe(null) // ou construire un ClasseDTO si nécessaire
                        .photoPath(note.getEleve().getPhotoPath())
                        .build())
                .matiere(MatiereDTO.builder()
                        .id(note.getMatiere().getId())
                        .nom(note.getMatiere().getNom())
                        .build())
                .valeur(note.getValeur())
                .appreciation(note.getAppreciation())
                .type(note.getType())
                .trimestre(note.getTrimestre())
                .build();
    }

    // Mapping NoteEvaluation -> NoteDTO
    private NoteDTO mapNoteEvaluationToDTO(NoteEvaluation noteEval) {
        return NoteDTO.builder()
                .id(noteEval.getId())
                .eleve(EleveDTO.builder()
                        .id(noteEval.getEleve().getId())
                        .nom(noteEval.getEleve().getNom())
                        .prenom(noteEval.getEleve().getPrenom())
                        .email(noteEval.getEleve().getEmail())
                        .photoPath(noteEval.getEleve().getPhotoPath())
                        .build())
                .matiere(MatiereDTO.builder()
                        .id(noteEval.getEvaluation().getMatiere().getId())
                        .nom(noteEval.getEvaluation().getMatiere().getNom())
                        .build())
                .valeur(noteEval.getNoteObtenue().doubleValue())
                .appreciation(noteEval.getAppreciation())
                .type(convertirStringVersGradeType(noteEval.getEvaluation().getTypeNote()))
                .trimestre(determinerTrimestreFromDate(noteEval.getEvaluation().getDateEvaluation()))
                .build();
    }

    // Méthodes utilitaires
    private LocalDate[] calculerPeriodeTrimestre(mon_etab.ci.projet_mon_etab_v11.enums.Trimestre trimestre) {
        int annee = LocalDate.now().getYear();
        
        switch (trimestre) {
            case TRIMESTRE1:
                return new LocalDate[]{
                    LocalDate.of(annee, 9, 1),   // 1er septembre
                    LocalDate.of(annee, 12, 31)  // 31 décembre
                };
            case TRIMESTRE2:
                return new LocalDate[]{
                    LocalDate.of(annee + 1, 1, 1),   // 1er janvier
                    LocalDate.of(annee + 1, 3, 31)   // 31 mars
                };
            case TRIMESTRE3:
                return new LocalDate[]{
                    LocalDate.of(annee + 1, 4, 1),   // 1er avril
                    LocalDate.of(annee + 1, 6, 30)   // 30 juin
                };
            default:
                // Par défaut, année scolaire complète
                return new LocalDate[]{
                    LocalDate.of(annee, 9, 1),
                    LocalDate.of(annee + 1, 6, 30)
                };
        }
    }
    
    private mon_etab.ci.projet_mon_etab_v11.enums.Trimestre determinerTrimestreFromDate(LocalDate dateEvaluation) {
        int mois = dateEvaluation.getMonthValue();
        
        if (mois >= 9 || mois <= 12) {
            return mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE1;
        } else if (mois >= 1 && mois <= 3) {
            return mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE2;
        } else {
            return mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.TRIMESTRE3;
        }
    }

    // Méthode utilitaire pour convertir String vers GradeType
    private mon_etab.ci.projet_mon_etab_v11.enums.GradeType convertirStringVersGradeType(String typeNote) {
        if (typeNote == null) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.TEST; // Valeur par défaut
        }
        
        String typeNormalized = typeNote.toLowerCase().trim();
        
        if (typeNormalized.contains("contrôle") || typeNormalized.contains("controle") || 
            typeNormalized.contains("test") || typeNormalized.contains("ds")) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.TEST;
        } else if (typeNormalized.contains("examen") || typeNormalized.contains("exam")) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.EXAM;
        } else if (typeNormalized.contains("devoir") || typeNormalized.contains("dm")) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.HOMEWORK;
        } else if (typeNormalized.contains("participation") || typeNormalized.contains("oral")) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.PARTICIPATION;
        } else if (typeNormalized.contains("projet") || typeNormalized.contains("tpe")) {
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.PROJECT;
        } else {
            // Par défaut, traiter comme un contrôle
            return mon_etab.ci.projet_mon_etab_v11.enums.GradeType.TEST;
        }
    }
}
