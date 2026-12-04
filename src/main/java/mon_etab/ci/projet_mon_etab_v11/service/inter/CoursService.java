package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface CoursService {
    
    // CRUD de base
    CoursDTO addCours(CoursDTO dto);
    CoursDTO updateCours(Long id, CoursDTO dto);
    void deleteCours(Long id);
    CoursDTO getCoursById(Long id);
    List<CoursDTO> getAllCours();
    
    // Requêtes spécialisées
    List<CoursDTO> getCoursByClasse(Long classeId);
    List<CoursDTO> getCoursByEnseignant(Long enseignantId);
    List<CoursDTO> getCoursByEnseignantAndClasse(Long enseignantId, Long classeId);
    List<CoursDTO> getCoursByClasseAndJour(Long classeId, DayOfWeek jour);
    List<CoursDTO> getCoursExceptionnelsByClasse(Long classeId, LocalDate date);
    List<CoursDTO> getCoursByMatiere(Long matiereId);
    List<CoursDTO> getCoursByJour(DayOfWeek jour);
    
    // Validation des conflits horaires
    List<CoursDTO> detecterConflitsEnseignant(Long enseignantId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer);
    List<CoursDTO> detecterConflitsClasse(Long classeId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer);
    List<CoursDTO> detecterConflitsSalle(String salle, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer);
    boolean verifierDisponibiliteEnseignant(Long enseignantId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes);
    boolean verifierDisponibiliteClasse(Long classeId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes);
    boolean verifierDisponibiliteSalle(String salle, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes);
}
