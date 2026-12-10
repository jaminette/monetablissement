package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Evaluation;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.entity.NoteEvaluation;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.NoteEvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.NoteRepository;
import mon_etab.ci.projet_mon_etab_v11.service.impl.NoteServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NoteServiceImplTest {

    @Mock NoteRepository noteRepository;
    @Mock NoteEvaluationRepository noteEvaluationRepository;
    @Mock EleveRepository eleveRepository;
    @Mock MatiereRepository matiereRepository;
    @Spy CalendrierScolaire calendrier = new CalendrierScolaire();
    @InjectMocks NoteServiceImpl service;

    private final Eleve eleve = Eleve.builder().id(1L).nom("Dupont").prenom("Jean").nationalite("CI").build();
    private final Matiere maths = matiere(10L, "Mathématiques");
    private final Matiere francais = matiere(20L, "Français");

    @BeforeEach
    void setUp() {
        lenient().when(eleveRepository.findById(1L)).thenReturn(Optional.of(eleve));
        // Année 2026-2027 en trimestres, quelle que soit la date du jour
        calendrier.definir(CalendrierScolaire.parDefaut(LocalDate.of(2026, 10, 1)));
    }

    @Test
    void moyenneTrimestrielleNeCompteQueLesNotesDuTrimestre() {
        when(noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)).thenReturn(List.of(
                note(maths, "2026-10-05", "12", NoteEvaluation.StatutNote.NOTEE),
                note(francais, "2026-11-20", "16", NoteEvaluation.StatutNote.NOTEE),
                note(maths, "2027-02-10", "4", NoteEvaluation.StatutNote.NOTEE)   // trimestre 2
        ));

        assertThat(service.calculerMoyenneTrimestrielle(1L, Trimestre.TRIMESTRE1)).isEqualTo(14.0);
        assertThat(service.calculerMoyenneTrimestrielle(1L, Trimestre.TRIMESTRE2)).isEqualTo(4.0);
        assertThat(service.calculerMoyenneTrimestrielle(1L, Trimestre.TRIMESTRE3)).isEqualTo(0.0);
    }

    @Test
    void lesNotesDUneAnneePrecedenteNeComptentPas() {
        when(noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)).thenReturn(List.of(
                note(maths, "2026-10-05", "12", NoteEvaluation.StatutNote.NOTEE),
                note(maths, "2025-10-05", "2", NoteEvaluation.StatutNote.NOTEE)   // 1er trimestre de l'an dernier
        ));

        assertThat(service.calculerMoyenneTrimestrielle(1L, Trimestre.TRIMESTRE1)).isEqualTo(12.0);
    }

    @Test
    void moyenneIgnoreLesNotesNonValidees() {
        when(noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)).thenReturn(List.of(
                note(maths, "2026-10-05", "10", NoteEvaluation.StatutNote.NOTEE),
                note(maths, "2026-10-12", "0", NoteEvaluation.StatutNote.ABSENT)
        ));

        assertThat(service.calculerMoyenneTrimestrielle(1L, Trimestre.TRIMESTRE1)).isEqualTo(10.0);
    }

    @Test
    void moyenneParMatiere() {
        when(matiereRepository.findById(10L)).thenReturn(Optional.of(maths));
        when(noteEvaluationRepository.findByEleveOrderByEvaluationDateEvaluationDesc(eleve)).thenReturn(List.of(
                note(maths, "2026-10-05", "12", NoteEvaluation.StatutNote.NOTEE),
                note(maths, "2026-11-05", "15", NoteEvaluation.StatutNote.NOTEE),
                note(francais, "2026-11-20", "2", NoteEvaluation.StatutNote.NOTEE)
        ));

        assertThat(service.calculerMoyenneParMatiere(1L, 10L, Trimestre.TRIMESTRE1)).isEqualTo(13.5);
        assertThat(service.calculerMoyenneParMatiere(1L, 10L, Trimestre.TRIMESTRE2)).isNull();
    }

    @Test
    void eleveInconnu() {
        when(eleveRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.calculerMoyenneTrimestrielle(99L, Trimestre.TRIMESTRE1))
                .hasMessageContaining("Élève non trouvé");
    }

    private static Matiere matiere(Long id, String nom) {
        Matiere m = new Matiere();
        m.setId(id);
        m.setNom(nom);
        return m;
    }

    private static NoteEvaluation note(Matiere matiere, String date, String valeur, NoteEvaluation.StatutNote statut) {
        Evaluation evaluation = Evaluation.builder()
                .matiere(matiere)
                .dateEvaluation(LocalDate.parse(date))
                .build();
        return NoteEvaluation.builder()
                .evaluation(evaluation)
                .noteObtenue(new BigDecimal(valeur))
                .statut(statut)
                .build();
    }
}
