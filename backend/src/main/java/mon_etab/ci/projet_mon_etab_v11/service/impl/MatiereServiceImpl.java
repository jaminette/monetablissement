package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatiereServiceImpl implements MatiereService {

    private final MatiereRepository matiereRepository;

    @Override
    public MatiereDTO addMatiere(MatiereDTO dto) {
        Matiere matiere = Matiere.builder()
                .nom(dto.getNom())
                .build();
        return mapToDTO(matiereRepository.save(matiere));
    }

    @Override
    public MatiereDTO updateMatiere(Long id, MatiereDTO dto) {
        Matiere matiere = matiereRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        matiere.setNom(dto.getNom());
        return mapToDTO(matiereRepository.save(matiere));
    }

    @Override
    public void deleteMatiere(Long id) {
        matiereRepository.deleteById(id);
    }

    @Override
    public MatiereDTO getMatiereById(Long id) {
        Matiere matiere = matiereRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        return mapToDTO(matiere);
    }

    @Override
    public MatiereDTO getMatiereByNom(String nom) {
        Matiere matiere = matiereRepository.findByNom(nom)
                .orElseThrow(() -> new RuntimeException("Matière non trouvée"));
        return mapToDTO(matiere);
    }

    @Override
    public List<MatiereDTO> getAllMatieres() {
        return matiereRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<MatiereDTO> searchMatieresByNom(String nom) {
        return matiereRepository.findByNomContainingIgnoreCase(nom)
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    private MatiereDTO mapToDTO(Matiere matiere) {
        return MatiereDTO.builder()
                .id(matiere.getId())
                .nom(matiere.getNom())
                .build();
    }
}
