package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface AbsenceService {

    List<AbsenceDTO> getAbsencesByEleve(Long eleveId);

    List<AbsenceDTO> getAbsencesByEleveAndDate(Long eleveId, LocalDate date);

    List<AbsenceDTO> getAbsencesByEleveAndStatut(Long eleveId, String statut);

    List<AbsenceDTO> getAbsencesBetweenDates(LocalDate start, LocalDate end);

    AbsenceDTO addAbsence(AbsenceDTO absenceDTO);

    void deleteAbsence(Long id);

    // Nouvelles méthodes pour la gestion dynamique des absences
    List<AbsenceDTO> getAbsencesRecentes(int limit);

    Map<String, Long> getStatistiquesAbsences();

    AbsenceDTO marquerAbsence(Long eleveId, String statut, String motif, Long coursId, Long enseignantId);

    AbsenceDTO modifierAbsence(Long absenceId, String statut, String motif);

    void supprimerAbsence(Long absenceId);
}
