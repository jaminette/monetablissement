package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.DirigeantDTO;
import java.util.List;

public interface DirigeantService {
    List<DirigeantDTO> getAllDirigeants();
    DirigeantDTO getDirigeantById(Long id);
    DirigeantDTO getDirigeantByEmail(String email);
    DirigeantDTO addDirigeant(DirigeantDTO dto);
    DirigeantDTO updateDirigeant(Long id, DirigeantDTO dto);
    void deleteDirigeant(Long id);
}
