package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.UtilisateurDTO;

import java.util.List;

public interface UtilisateurService {

    UtilisateurDTO getUtilisateurById(Long id);

    UtilisateurDTO getUtilisateurByEmail(String email);

    List<UtilisateurDTO> getAllUtilisateurs();

    UtilisateurDTO saveUtilisateur(UtilisateurDTO dto);

    void deleteUtilisateur(Long id);
}
