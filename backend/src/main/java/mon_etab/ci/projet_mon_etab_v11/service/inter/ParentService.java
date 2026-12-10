package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.ParentDTO;

import java.util.List;

public interface ParentService {

    ParentDTO addParent(ParentDTO dto);
    
    ParentDTO addParentComplet(ParentDTO dto, String motDePasse);

    ParentDTO updateParent(Long id, ParentDTO dto);

    ParentDTO getParentById(Long id);

    ParentDTO getParentByEmail(String email);

    List<ParentDTO> getAllParents();

    List<ParentDTO> searchParentsByNom(String nom);

    List<ParentDTO> searchParentsByPrenom(String prenom);

    void deleteParent(Long id);
}
