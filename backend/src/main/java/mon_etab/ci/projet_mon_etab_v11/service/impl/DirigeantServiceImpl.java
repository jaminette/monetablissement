package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.DirigeantDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import mon_etab.ci.projet_mon_etab_v11.repository.DirigeantRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.DirigeantService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DirigeantServiceImpl implements DirigeantService {

    private final DirigeantRepository dirigeantRepository;

    @Override
    public List<DirigeantDTO> getAllDirigeants() {
        return dirigeantRepository.findAll()
                .stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public DirigeantDTO getDirigeantById(Long id) {
        Dirigeant dirigeant = dirigeantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Dirigeant non trouvé"));
        return mapToDTO(dirigeant);
    }

    @Override
    public DirigeantDTO getDirigeantByEmail(String email) {
        Dirigeant dirigeant = dirigeantRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Dirigeant non trouvé"));
        return mapToDTO(dirigeant);
    }

    @Override
    public DirigeantDTO addDirigeant(DirigeantDTO dto) {
        Dirigeant dirigeant = Dirigeant.builder()
                .nom(dto.getNom())
                .prenom(dto.getPrenom())
                .email(dto.getEmail())
                .motDePasse(dto.getMotDePasse())
                .build();
        return mapToDTO(dirigeantRepository.save(dirigeant));
    }

    @Override
    public DirigeantDTO updateDirigeant(Long id, DirigeantDTO dto) {
        Dirigeant dirigeant = dirigeantRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Dirigeant non trouvé"));
        dirigeant.setNom(dto.getNom());
        dirigeant.setPrenom(dto.getPrenom());
        dirigeant.setEmail(dto.getEmail());
        dirigeant.setMotDePasse(dto.getMotDePasse());
        return mapToDTO(dirigeantRepository.save(dirigeant));
    }

    @Override
    public void deleteDirigeant(Long id) {
        dirigeantRepository.deleteById(id);
    }

    private DirigeantDTO mapToDTO(Dirigeant dirigeant) {
        return DirigeantDTO.builder()
                .id(dirigeant.getId())
                .nom(dirigeant.getNom())
                .prenom(dirigeant.getPrenom())
                .email(dirigeant.getEmail())
                .motDePasse(dirigeant.getMotDePasse())
                .build();
    }
}
