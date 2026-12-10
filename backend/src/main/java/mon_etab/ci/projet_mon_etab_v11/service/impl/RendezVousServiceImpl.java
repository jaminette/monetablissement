package mon_etab.ci.projet_mon_etab_v11.service.impl;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantLightDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.ParentLightDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.RendezVousDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.RendezVous;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.repository.RendezVousRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.service.inter.RendezVousService;
import mon_etab.ci.projet_mon_etab_v11.enums.RendezVousStatut;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RendezVousServiceImpl implements RendezVousService {

    private final RendezVousRepository rendezVousRepository;
    private final ParentRepository parentRepository;
    private final EnseignantRepository enseignantRepository;

    @Override
    public RendezVousDTO addRendezVous(RendezVousDTO dto) {
        Parent parent = parentRepository.findById(dto.getParent().getId())
                .orElseThrow(() -> new RuntimeException("Parent non trouvé"));
        Enseignant enseignant = enseignantRepository.findById(dto.getEnseignant().getId())
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));

        RendezVous rdv = RendezVous.builder()
                .parent(parent)
                .enseignant(enseignant)
                .dateHeure(dto.getDateHeure())
                .motif(dto.getMotif())
                .statut(RendezVousStatut.PENDING)
                .build();

        return mapToDTO(rendezVousRepository.save(rdv));
    }

    @Override
    public List<RendezVousDTO> getRendezVousByParent(Long parentId) {
        Parent parent = parentRepository.findById(parentId)
                .orElseThrow(() -> new RuntimeException("Parent non trouvé"));
        return rendezVousRepository.findByParentOrderByDateHeureAsc(parent)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    public List<RendezVousDTO> getRendezVousByEnseignant(Long enseignantId) {
        Enseignant enseignant = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new RuntimeException("Enseignant non trouvé"));
        return rendezVousRepository.findByEnseignantOrderByDateHeureAsc(enseignant)
                .stream().map(this::mapToDTO).collect(Collectors.toList());
    }

    @Override
    public void deleteRendezVous(Long id) {
        rendezVousRepository.deleteById(id);
    }

    @Override
    public RendezVousDTO updateRendezVousStatus(Long id, RendezVousStatut statut) {
        var rdv = rendezVousRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Rendez-vous non trouvé"));
        rdv.setStatut(statut);
        return mapToDTO(rendezVousRepository.save(rdv));
    }

    private RendezVousDTO mapToDTO(RendezVous rdv) {
        return RendezVousDTO.builder()
                .id(rdv.getId())
                .parent(new ParentLightDTO(
                        rdv.getParent().getId(),
                        rdv.getParent().getNom(),
                        rdv.getParent().getPrenom(),
                        rdv.getParent().getEmail()
                ))
                .enseignant(new EnseignantLightDTO(
                        rdv.getEnseignant().getId(),
                        rdv.getEnseignant().getNom(),
                        rdv.getEnseignant().getPrenom(),
                        rdv.getEnseignant().getEmail()
                ))
                .dateHeure(rdv.getDateHeure())
                .motif(rdv.getMotif())
                .statut(rdv.getStatut())
                .build();
    }

}
