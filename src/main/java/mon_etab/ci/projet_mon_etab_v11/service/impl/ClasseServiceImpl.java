package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClasseServiceImpl implements ClasseService {

    private final ClasseRepository classeRepository;
    private final mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository filiereRepository;
    private final EnseignantRepository enseignantRepository;

    @Override
    public List<ClasseDTO> getAllClasses() {
        return classeRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<ClasseDTO> getClassesByEnseignant(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        
        return enseignant.getClasses()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public ClasseDTO getClasseById(Long id) {
        Classe classe = classeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return mapToDTO(classe);
    }

    @Override
    public ClasseDTO addClasse(ClasseDTO dto) {
        Classe classe = Classe.builder()
                .nom(dto.getNom())
                .niveau(dto.getNiveau())
                .filiere(dto.getFiliereId() == null ? null : filiereRepository.findById(dto.getFiliereId()).orElse(null))
                .build();
        return mapToDTO(classeRepository.save(classe));
    }

    @Override
    public ClasseDTO updateClasse(Long id, ClasseDTO dto) {
        Classe classe = classeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        classe.setNom(dto.getNom());
        classe.setNiveau(dto.getNiveau());
        classe.setFiliere(dto.getFiliereId() == null ? null : filiereRepository.findById(dto.getFiliereId()).orElse(null));
        return mapToDTO(classeRepository.save(classe));
    }

    @Override
    public void deleteClasse(Long id) {
        classeRepository.deleteById(id);
    }

    // Mapper avec élèves
    private ClasseDTO mapToDTO(Classe classe) {
        List<EleveDTO> elevesDTO = null;
        if (classe.getEleves() != null) {
            elevesDTO = classe.getEleves().stream()
                    .map(e -> EleveDTO.builder()
                            .id(e.getId())
                            .nom(e.getNom())
                            .prenom(e.getPrenom())
                            .email(e.getEmail())
                            .photoPath(e.getPhotoPath())
                            .build())
                    .collect(Collectors.toList());
        }
        
        return ClasseDTO.builder()
                .id(classe.getId())
                .nom(classe.getNom())
                .niveau(classe.getNiveau())
                .filiereId(classe.getFiliere() != null ? classe.getFiliere().getId() : null)
                .filiereNom(classe.getFiliere() != null ? classe.getFiliere().getNom() : null)
                .filiereCode(classe.getFiliere() != null ? classe.getFiliere().getCode() : null)
                .eleves(elevesDTO)
                .build();
    }
}
