package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import java.util.List;

public interface ClasseService {
    List<ClasseDTO> getAllClasses();
    List<ClasseDTO> getClassesByEnseignant(Long enseignantId);
    ClasseDTO getClasseById(Long id);
    ClasseDTO addClasse(ClasseDTO dto);
    ClasseDTO updateClasse(Long id, ClasseDTO dto);
    void deleteClasse(Long id);
}
