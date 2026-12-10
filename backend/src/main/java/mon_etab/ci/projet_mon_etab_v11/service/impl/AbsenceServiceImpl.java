package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.AbsenceDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Absence;
import mon_etab.ci.projet_mon_etab_v11.entity.Cours;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.repository.AbsenceRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.AbsenceService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.Optional;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@lombok.extern.slf4j.Slf4j
@Service
@RequiredArgsConstructor
public class AbsenceServiceImpl implements AbsenceService {

    private final AbsenceRepository absenceRepository;
    private final EleveRepository eleveRepository;
    private final CoursRepository coursRepository;
    private final mon_etab.ci.projet_mon_etab_v11.service.NotificationService notifications;

    @Override
    public List<AbsenceDTO> getAbsencesByEleve(Long eleveId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        return absenceRepository.findByEleve(eleve)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<AbsenceDTO> getAbsencesByEleveAndDate(Long eleveId, LocalDate date) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        return absenceRepository.findByEleveAndDate(eleve, date)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<AbsenceDTO> getAbsencesByEleveAndStatut(Long eleveId, String statut) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        return absenceRepository.findByEleveAndStatut(eleve,
                        mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus.valueOf(statut.toUpperCase()))
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<AbsenceDTO> getAbsencesBetweenDates(LocalDate start, LocalDate end) {
        return absenceRepository.findByDateBetween(start, end)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public AbsenceDTO addAbsence(AbsenceDTO dto) {
        Eleve eleve = eleveRepository.findById(dto.getEleve().getId())
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));

        // Charger l'entité Cours complète si fournie pour éviter les NPE plus tard
        Cours cours = null;
        if (dto.getCours() != null && dto.getCours().getId() != null) {
            cours = coursRepository.findById(dto.getCours().getId())
                    .orElseThrow(() -> new RuntimeException("Cours non trouvé"));
        }

        Absence absence = Absence.builder()
                .eleve(eleve)
                .date(dto.getDate())
                .type(dto.getType())
                .statut(dto.getStatut())
                .cours(cours)
                .build();
        Absence enregistree = absenceRepository.save(absence);
        prevenirFamille(enregistree);
        return mapToDTO(enregistree);
    }

    /** Prévient le parent d'une absence ou d'un retard (application, e-mail, SMS). */
    private void prevenirFamille(Absence a) {
        try {
            Eleve e = a.getEleve();
            boolean retard = a.getType() == AbsenceType.LATE;
            String quand = (a.getDate() != null ? a.getDate() : LocalDate.now()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                    + (a.getCours() != null && a.getCours().getMatiere() != null ? " en " + a.getCours().getMatiere().getNom() : "")
                    + (a.getCours() != null && a.getCours().getHeureDebut() != null ? " (" + a.getCours().getHeureDebut() + ")" : "");
            notifications.notifierFamille(e, mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification.ABSENCE,
                    (retard ? "Retard de " : "Absence de ") + e.getPrenom(),
                    e.getPrenom() + " " + e.getNom() + (retard ? " est arrivé(e) en retard le " : " a été noté(e) absent(e) le ") + quand + ".",
                    "/parent/enfant/" + e.getId() + "/absences", "/eleve/absences", false);
        } catch (RuntimeException ex) {
            log.warn("Notification d'absence non envoyée : {}", ex.getMessage());
        }
    }

    @Override
    public void deleteAbsence(Long id) {
        absenceRepository.deleteById(id);
    }

    @Override
    public List<AbsenceDTO> getAbsencesRecentes(int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        return absenceRepository.findAllByOrderByDateDesc(pageable)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Long> getStatistiquesAbsences() {
        Map<String, Long> stats = new HashMap<>();
        LocalDate aujourdhui = LocalDate.now();
        
        // Absences aujourd'hui
        long absencesAujourdhui = absenceRepository.countByDateAndType(aujourdhui, AbsenceType.ABSENCE);
        stats.put("absencesAujourdhui", absencesAujourdhui);
        
        // Retards aujourd'hui
        long retardsAujourdhui = absenceRepository.countByDateAndType(aujourdhui, AbsenceType.LATE);
        stats.put("retardsAujourdhui", retardsAujourdhui);
        
        // Non justifiées
        long nonJustifiees = absenceRepository.countByStatut(AbsenceStatus.UNJUSTIFIED);
        stats.put("nonJustifiees", nonJustifiees);
        
        // En attente
        long enAttente = absenceRepository.countByStatut(AbsenceStatus.PENDING);
        stats.put("enAttente", enAttente);
        
        return stats;
    }

    @Override
    public AbsenceDTO marquerAbsence(Long eleveId, String statut, String motif, Long coursId, Long enseignantId) {
        Eleve eleve = eleveRepository.findById(eleveId)
                .orElseThrow(() -> new RuntimeException("Élève non trouvé"));
        
        Cours cours = null;
        if (coursId != null) {
            cours = coursRepository.findById(coursId)
                    .orElseThrow(() -> new RuntimeException("Cours non trouvé"));
        }
        
        AbsenceType type = "LATE".equals(statut) ? AbsenceType.LATE : AbsenceType.ABSENCE;
        AbsenceStatus status = AbsenceStatus.valueOf(statut.equals("LATE") ? "UNJUSTIFIED" : statut);
        
        Absence absence = Absence.builder()
                .eleve(eleve)
                .date(LocalDate.now())
                .type(type)
                .statut(status)
                .motif(motif)
                .cours(cours)
                .build();
        Absence enregistree = absenceRepository.save(absence);
        prevenirFamille(enregistree);
        return mapToDTO(enregistree);
    }

    @Override
    public AbsenceDTO modifierAbsence(Long absenceId, String statut, String motif) {
        Absence absence = absenceRepository.findById(absenceId)
                .orElseThrow(() -> new RuntimeException("Absence non trouvée"));
        
        absence.setStatut(AbsenceStatus.valueOf(statut));
        if (motif != null && !motif.trim().isEmpty()) {
            absence.setMotif(motif);
        }
        
        return mapToDTO(absenceRepository.save(absence));
    }

    @Override
    public void supprimerAbsence(Long absenceId) {
        if (!absenceRepository.existsById(absenceId)) {
            throw new RuntimeException("Absence non trouvée");
        }
        absenceRepository.deleteById(absenceId);
    }

    private AbsenceDTO mapToDTO(Absence absence) {
        Cours cours = absence.getCours();
        LocalDateTime dateHeure = null;

        if (cours != null) {
            if (cours.getDateExceptionnelle() != null) {
                dateHeure = LocalDateTime.of(cours.getDateExceptionnelle(), cours.getHeureDebut());
            } else if (cours.getJour() != null && cours.getHeureDebut() != null) {
                dateHeure = LocalDateTime.of(
                        LocalDate.now().with(java.time.temporal.TemporalAdjusters.nextOrSame(cours.getJour())),
                        cours.getHeureDebut()
                );
            }
        }

        return AbsenceDTO.builder()
                .id(absence.getId())
                .eleve(EleveDTO.builder()
                        .id(absence.getEleve().getId())
                        .nom(absence.getEleve().getNom())
                        .prenom(absence.getEleve().getPrenom())
                        .email(absence.getEleve().getEmail()) // si tu as l’email
                        .classe(absence.getEleve().getClasse() == null ? null
                                : mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO.builder()
                                        .id(absence.getEleve().getClasse().getId())
                                        .nom(absence.getEleve().getClasse().getNom()).build())
                        .photoPath(absence.getEleve().getPhotoPath())
                        .build())
                .date(absence.getDate())
                .type(absence.getType())
                .statut(absence.getStatut())
                .motif(absence.getMotif())
                .cours(cours != null ? CoursDTO.builder()
                        .id(cours.getId())
                        .matiere(cours.getMatiere() != null ? new MatiereDTO(cours.getMatiere().getId(), cours.getMatiere().getNom()) : null)
                        .salle(cours.getSalle())
                        .jour(cours.getJour())
                        .heureDebut(cours.getHeureDebut())
                        .dureeEnMinutes(cours.getDureeEnMinutes())
                        .dateExceptionnelle(cours.getDateExceptionnelle())
                        .build() : null)
                .build();
    }
}
