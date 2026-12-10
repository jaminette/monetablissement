package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.NoteDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.NotesParMatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;

import java.util.List;

public interface NoteService {

    // Ajouter ou modifier une note
    NoteDTO saveNote(NoteDTO dto);

    // Supprimer une note
    void deleteNote(Long noteId);

    // Récupérer toutes les notes d'un élève
    List<NoteDTO> getNotesByEleve(Long eleveId);

    // Récupérer les notes d'un élève pour un trimestre spécifique
    List<NoteDTO> getNotesByEleveAndTrimestre(Long eleveId, Trimestre trimestre);

    // Récupérer les notes d'un élève pour une matière spécifique
    List<NoteDTO> getNotesByEleveAndMatiere(Long eleveId, Long matiereId);

    // Récupérer les notes pour générer un bulletin par matière et trimestre
    List<NoteDTO> getNotesByMatiereAndTrimestre(Long matiereId, Trimestre trimestre);

    // Calculer la moyenne générale d'un élève pour un trimestre
    Double calculerMoyenneTrimestrielle(Long eleveId, Trimestre trimestre);

    Double calculerMoyenneParMatiere(Long eleveId, Long matiereId, Trimestre trimestre);

    Integer calculerRangParMatiere(Long eleveId, Long matiereId, Trimestre trimestre);

    List<NotesParMatiereDTO> getNotesGroupeesParMatiere(Long eleveId, Trimestre trimestre);
}
