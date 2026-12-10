package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.RendezVousDTO;
import mon_etab.ci.projet_mon_etab_v11.enums.RendezVousStatut;
import java.util.List;

public interface RendezVousService {

    RendezVousDTO addRendezVous(RendezVousDTO dto);

    List<RendezVousDTO> getRendezVousByParent(Long parentId);

    List<RendezVousDTO> getRendezVousByEnseignant(Long enseignantId);

    void deleteRendezVous(Long id);

    RendezVousDTO updateRendezVousStatus(Long id, RendezVousStatut statut);
}
