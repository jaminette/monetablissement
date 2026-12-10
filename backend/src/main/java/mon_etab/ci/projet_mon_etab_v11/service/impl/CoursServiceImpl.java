package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Cours;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.CoursService;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CoursServiceImpl implements CoursService {

    private final CoursRepository coursRepository;
    private final ClasseRepository classeRepository;
    private final EnseignantRepository enseignantRepository;
    private final MatiereRepository matiereRepository;

    @Override
    public CoursDTO addCours(CoursDTO dto) {
        Matiere matiere = matiereRepository.findById(dto.getMatiere().getId())
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Enseignant enseignant = enseignantRepository.findById(dto.getEnseignant().getId())
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        Classe classe = classeRepository.findById(dto.getClasse().getId())
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        // Validation des conflits horaires
        validerConflitsHoraires(dto.getEnseignant().getId(), dto.getClasse().getId(), 
                               dto.getSalle(), dto.getJour(), dto.getHeureDebut(), 
                               dto.getDureeEnMinutes(), null);

        Cours cours = Cours.builder()
                .matiere(matiere)
                .enseignant(enseignant)
                .classe(classe)
                .salle(dto.getSalle())
                .jour(dto.getJour())
                .heureDebut(dto.getHeureDebut())
                .dureeEnMinutes(dto.getDureeEnMinutes())
                .dateExceptionnelle(dto.getDateExceptionnelle())
                .build();

        return mapToDTO(coursRepository.save(cours));
    }

    @Override
    public CoursDTO updateCours(Long id, CoursDTO dto) {
        Cours cours = coursRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cours non trouvé"));

        // Validation des conflits horaires (en excluant le cours actuel)
        Long enseignantId = dto.getEnseignant() != null ? dto.getEnseignant().getId() : cours.getEnseignant().getId();
        Long classeId = dto.getClasse() != null ? dto.getClasse().getId() : cours.getClasse().getId();
        String salle = dto.getSalle() != null ? dto.getSalle() : cours.getSalle();
        
        validerConflitsHoraires(enseignantId, classeId, salle, 
                               dto.getJour(), dto.getHeureDebut(), 
                               dto.getDureeEnMinutes(), id);

        if (dto.getMatiere() != null) {
            Matiere matiere = matiereRepository.findById(dto.getMatiere().getId())
                    .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
            cours.setMatiere(matiere);
        }

        if (dto.getEnseignant() != null) {
            Enseignant enseignant = enseignantRepository.findById(dto.getEnseignant().getId())
                    .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
            cours.setEnseignant(enseignant);
        }

        if (dto.getClasse() != null) {
            Classe classe = classeRepository.findById(dto.getClasse().getId())
                    .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
            cours.setClasse(classe);
        }

        cours.setSalle(dto.getSalle());
        cours.setJour(dto.getJour());
        cours.setHeureDebut(dto.getHeureDebut());
        cours.setDureeEnMinutes(dto.getDureeEnMinutes());
        cours.setDateExceptionnelle(dto.getDateExceptionnelle());

        return mapToDTO(coursRepository.save(cours));
    }

    @Override
    public void deleteCours(Long id) {
        coursRepository.deleteById(id);
    }

    @Override
    public CoursDTO getCoursById(Long id) {
        Cours cours = coursRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Cours non trouvé"));
        return mapToDTO(cours);
    }

    @Override
    public List<CoursDTO> getAllCours() {
        return coursRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByMatiere(Long matiereId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        return coursRepository.findByMatiereOrderByJourAscHeureDebutAsc(matiere)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByJour(DayOfWeek jour) {
        return coursRepository.findByJourOrderByHeureDebutAsc(jour)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByClasse(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return coursRepository.findByClasseOrderByJourAscHeureDebutAsc(classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByEnseignant(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        return coursRepository.findByEnseignantOrderByJourAscHeureDebutAsc(enseignant)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByEnseignantAndClasse(Long enseignantId, Long classeId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return coursRepository.findByEnseignantAndClasseOrderByJourAscHeureDebutAsc(enseignant, classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursByClasseAndJour(Long classeId, DayOfWeek jour) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return coursRepository.findByClasseAndJourOrderByHeureDebutAsc(classe, jour)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> getCoursExceptionnelsByClasse(Long classeId, LocalDate date) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return coursRepository.findByClasseAndDateExceptionnelle(classe, date)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    // Méthode privée pour valider tous les conflits horaires
    private void validerConflitsHoraires(Long enseignantId, Long classeId, String salle, 
                                        DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, 
                                        Long coursIdAIgnorer) {
        // Vérifier les conflits d'enseignant
        List<CoursDTO> conflitsEnseignant = detecterConflitsEnseignant(enseignantId, jour, heureDebut, dureeEnMinutes, coursIdAIgnorer);
        if (!conflitsEnseignant.isEmpty()) {
            CoursDTO conflitEns = conflitsEnseignant.get(0);
            throw new RuntimeException(String.format(
                "Conflit horaire : l'enseignant %s %s a déjà cours avec la classe %s de %s à %s", 
                conflitEns.getEnseignant().getPrenom(), 
                conflitEns.getEnseignant().getNom(),
                conflitEns.getClasse().getNom(),
                conflitEns.getHeureDebut(),
                conflitEns.getHeureDebut().plusMinutes(conflitEns.getDureeEnMinutes())
            ));
        }
        
        // Vérifier les conflits de classe
        List<CoursDTO> conflitsClasse = detecterConflitsClasse(classeId, jour, heureDebut, dureeEnMinutes, coursIdAIgnorer);
        if (!conflitsClasse.isEmpty()) {
            CoursDTO conflitClasse = conflitsClasse.get(0);
            throw new RuntimeException(String.format(
                "Conflit horaire : la classe %s a déjà cours de %s avec %s %s de %s à %s",
                conflitClasse.getClasse().getNom(),
                conflitClasse.getMatiere().getNom(),
                conflitClasse.getEnseignant().getPrenom(),
                conflitClasse.getEnseignant().getNom(),
                conflitClasse.getHeureDebut(),
                conflitClasse.getHeureDebut().plusMinutes(conflitClasse.getDureeEnMinutes())
            ));
        }
        
        // Vérifier les conflits de salle
        List<CoursDTO> conflitsSalle = detecterConflitsSalle(salle, jour, heureDebut, dureeEnMinutes, coursIdAIgnorer);
        if (!conflitsSalle.isEmpty()) {
            CoursDTO conflitSalle = conflitsSalle.get(0);
            throw new RuntimeException(String.format(
                "Conflit horaire : la salle %s est déjà occupée par le cours de %s (classe %s) de %s à %s",
                salle,
                conflitSalle.getMatiere().getNom(),
                conflitSalle.getClasse().getNom(),
                conflitSalle.getHeureDebut(),
                conflitSalle.getHeureDebut().plusMinutes(conflitSalle.getDureeEnMinutes())
            ));
        }
    }

    @Override
    public List<CoursDTO> detecterConflitsEnseignant(Long enseignantId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        LocalTime heureFin = heureDebut.plusMinutes(dureeEnMinutes);
        
        return coursRepository.findByEnseignantAndJour(enseignant, jour)
                .stream()
                .filter(cours -> coursIdAIgnorer == null || !cours.getId().equals(coursIdAIgnorer))
                .filter(cours -> {
                    LocalTime coursHeureFin = cours.getHeureDebut().plusMinutes(cours.getDureeEnMinutes());
                    return !(heureFin.isBefore(cours.getHeureDebut()) || heureDebut.isAfter(coursHeureFin));
                })
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> detecterConflitsClasse(Long classeId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        
        LocalTime heureFin = heureDebut.plusMinutes(dureeEnMinutes);
        
        return coursRepository.findByClasseAndJour(classe, jour)
                .stream()
                .filter(cours -> coursIdAIgnorer == null || !cours.getId().equals(coursIdAIgnorer))
                .filter(cours -> {
                    LocalTime coursHeureFin = cours.getHeureDebut().plusMinutes(cours.getDureeEnMinutes());
                    return !(heureFin.isBefore(cours.getHeureDebut()) || heureDebut.isAfter(coursHeureFin));
                })
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<CoursDTO> detecterConflitsSalle(String salle, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes, Long coursIdAIgnorer) {
        if (salle == null || salle.trim().isEmpty()) {
            return List.of(); // Pas de conflit si pas de salle définie
        }
        
        LocalTime heureFin = heureDebut.plusMinutes(dureeEnMinutes);
        
        return coursRepository.findBySalleAndJour(salle.trim(), jour)
                .stream()
                .filter(cours -> coursIdAIgnorer == null || !cours.getId().equals(coursIdAIgnorer))
                .filter(cours -> {
                    LocalTime coursHeureFin = cours.getHeureDebut().plusMinutes(cours.getDureeEnMinutes());
                    return !(heureFin.isBefore(cours.getHeureDebut()) || heureDebut.isAfter(coursHeureFin));
                })
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public boolean verifierDisponibiliteEnseignant(Long enseignantId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes) {
        return detecterConflitsEnseignant(enseignantId, jour, heureDebut, dureeEnMinutes, null).isEmpty();
    }

    @Override
    public boolean verifierDisponibiliteClasse(Long classeId, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes) {
        return detecterConflitsClasse(classeId, jour, heureDebut, dureeEnMinutes, null).isEmpty();
    }

    @Override
    public boolean verifierDisponibiliteSalle(String salle, DayOfWeek jour, LocalTime heureDebut, int dureeEnMinutes) {
        return detecterConflitsSalle(salle, jour, heureDebut, dureeEnMinutes, null).isEmpty();
    }

    private CoursDTO mapToDTO(Cours cours) {
        return CoursDTO.builder()
                .id(cours.getId())
                .matiere(cours.getMatiere() != null ? 
                        new MatiereDTO(cours.getMatiere().getId(), cours.getMatiere().getNom()) : null)
                .enseignant(cours.getEnseignant() != null ? 
                        EnseignantDTO.builder()
                                .id(cours.getEnseignant().getId())
                                .nom(cours.getEnseignant().getNom())
                                .prenom(cours.getEnseignant().getPrenom())
                                .build() : null)
                .classe(cours.getClasse() != null ? 
                        ClasseDTO.builder()
                                .id(cours.getClasse().getId())
                                .nom(cours.getClasse().getNom())
                                .build() : null)
                .salle(cours.getSalle())
                .jour(cours.getJour())
                .heureDebut(cours.getHeureDebut())
                .dureeEnMinutes(cours.getDureeEnMinutes())
                .dateExceptionnelle(cours.getDateExceptionnelle())
                .build();
    }
}
