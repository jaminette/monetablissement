package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.MatiereClasse;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereClasseService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatiereClasseServiceImpl implements MatiereClasseService {

    private final MatiereClasseRepository matiereClasseRepository;
    private final MatiereRepository matiereRepository;
    private final ClasseRepository classeRepository;

    @Override
    public MatiereClasseDTO addMatiereClasse(MatiereClasseDTO dto) {
        Matiere matiere = matiereRepository.findById(dto.getMatiere().getId())
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Classe classe = classeRepository.findById(dto.getClasse().getId())
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        MatiereClasse matiereClasse = MatiereClasse.builder()
                .matiere(matiere)
                .classe(classe)
                .coefficient(dto.getCoefficient())
                .heuresParSemaine(dto.getHeuresParSemaine())
                .importance(dto.getImportance())
                .build();

        return mapToDTO(matiereClasseRepository.save(matiereClasse));
    }

    @Override
    public MatiereClasseDTO updateMatiereClasse(Long id, MatiereClasseDTO dto) {
        MatiereClasse matiereClasse = matiereClasseRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Configuration matière-classe non trouvée"));

        matiereClasse.setCoefficient(dto.getCoefficient());
        matiereClasse.setHeuresParSemaine(dto.getHeuresParSemaine());
        matiereClasse.setImportance(dto.getImportance());

        return mapToDTO(matiereClasseRepository.save(matiereClasse));
    }

    @Override
    public void deleteMatiereClasse(Long id) {
        matiereClasseRepository.deleteById(id);
    }

    @Override
    public MatiereClasseDTO getMatiereClasseById(Long id) {
        MatiereClasse matiereClasse = matiereClasseRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Configuration matière-classe non trouvée"));
        return mapToDTO(matiereClasse);
    }

    @Override
    public List<MatiereClasseDTO> getAllMatiereClasses() {
        return matiereClasseRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public MatiereClasseDTO getMatiereClasseByMatiereAndClasse(Long matiereId, Long classeId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        return matiereClasseRepository.findByMatiereAndClasse(matiere, classe)
                .map(this::mapToDTO)
                .orElse(null);
    }

    @Override
    public List<MatiereClasseDTO> getMatieresByClasse(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return matiereClasseRepository.findByClasse(classe)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MatiereClasseDTO> getClassesByMatiere(Long matiereId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        return matiereClasseRepository.findByMatiere(matiere)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public void definirCoefficient(Long matiereId, Long classeId, Double coefficient) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        MatiereClasse matiereClasse = matiereClasseRepository.findByMatiereAndClasse(matiere, classe)
                .orElse(MatiereClasse.builder()
                        .matiere(matiere)
                        .classe(classe)
                        .coefficient(coefficient)
                        .heuresParSemaine(1) // valeur par défaut
                        .importance("PRINCIPALE")
                        .build());

        matiereClasse.setCoefficient(coefficient);
        matiereClasseRepository.save(matiereClasse);
    }

    @Override
    public Double getCoefficientMatiereClasse(Long matiereId, Long classeId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        return matiereClasseRepository.findByMatiereAndClasse(matiere, classe)
                .map(MatiereClasse::getCoefficient)
                .orElse(1.0); // coefficient par défaut
    }

    @Override
    public boolean isMatiereEnseigneeEnClasse(Long matiereId, Long classeId) {
        Matiere matiere = matiereRepository.findById(matiereId)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));

        return matiereClasseRepository.existsByMatiereAndClasse(matiere, classe);
    }

    @Override
    public List<MatiereClasseDTO> getMatieresPrincipales(Long classeId) {
        Classe classe = classeRepository.findById(classeId)
                .orElseThrow(() -> new RuntimeException("Classe non trouvée"));
        return matiereClasseRepository.findByClasseAndImportance(classe, "PRINCIPALE")
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    private MatiereClasseDTO mapToDTO(MatiereClasse matiereClasse) {
        return MatiereClasseDTO.builder()
                .id(matiereClasse.getId())
                .matiere(MatiereDTO.builder()
                        .id(matiereClasse.getMatiere().getId())
                        .nom(matiereClasse.getMatiere().getNom())
                        .build())
                .classe(ClasseDTO.builder()
                        .id(matiereClasse.getClasse().getId())
                        .nom(matiereClasse.getClasse().getNom())
                        .build())
                .coefficient(matiereClasse.getCoefficient())
                .heuresParSemaine(matiereClasse.getHeuresParSemaine())
                .importance(matiereClasse.getImportance())
                .build();
    }
}