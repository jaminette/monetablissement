package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.EnseignantDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;

import java.util.List;

public interface EnseignantService {

    EnseignantDTO addEnseignant(EnseignantDTO dto);
    
    EnseignantDTO addEnseignantComplet(EnseignantDTO dto, String motDePasse, List<Long> classeIds, List<Long> matiereIds);

    EnseignantDTO updateEnseignant(Long id, EnseignantDTO dto);

    void deleteEnseignant(Long id);

    EnseignantDTO getEnseignantById(Long id);

    EnseignantDTO getEnseignantByEmail(String email);

    List<EnseignantDTO> getAllEnseignants();

    List<EnseignantDTO> getEnseignantsByClasse(Long classeId);

    List<EnseignantDTO> getEnseignantsByMatiere(Long matiereId);

    List<EnseignantDTO> getEnseignantsByMatiereAndClasse(Long matiereId, Long classeId);

    List<EnseignantDTO> searchEnseignantsByNom(String nom);
    
    EnseignantDTO mapToDTO(Enseignant enseignant);
}
