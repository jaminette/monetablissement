package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;

import java.util.List;

public interface EleveService {

    EleveDTO addEleve(EleveDTO dto);
    
    EleveDTO addEleveComplet(EleveDTO dto, String motDePasse, Long parentId);

    EleveDTO updateEleve(Long id, EleveDTO dto);

    void deleteEleve(Long id);

    EleveDTO getEleveById(Long id);

    EleveDTO getEleveByEmail(String email);

    List<EleveDTO> getAllEleves();

    List<EleveDTO> getElevesByClasse(Long classeId);

    List<EleveDTO> searchElevesByNom(String nom);
    
    EleveDTO mapToDTO(Eleve eleve);

    // + à ajouter
    Eleve getEleveEntityByEmail(String email);
}
