package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import java.util.List;

public interface MatiereService {

    MatiereDTO addMatiere(MatiereDTO dto);

    MatiereDTO updateMatiere(Long id, MatiereDTO dto);

    void deleteMatiere(Long id);

    MatiereDTO getMatiereById(Long id);

    MatiereDTO getMatiereByNom(String nom);

    List<MatiereDTO> getAllMatieres();

    List<MatiereDTO> searchMatieresByNom(String nom);
}
