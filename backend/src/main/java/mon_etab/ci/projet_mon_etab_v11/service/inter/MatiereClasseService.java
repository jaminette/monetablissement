package mon_etab.ci.projet_mon_etab_v11.service.inter;

import mon_etab.ci.projet_mon_etab_v11.dto.MatiereClasseDTO;

import java.util.List;

public interface MatiereClasseService {
    
    // CRUD de base
    MatiereClasseDTO addMatiereClasse(MatiereClasseDTO dto);
    MatiereClasseDTO updateMatiereClasse(Long id, MatiereClasseDTO dto);
    void deleteMatiereClasse(Long id);
    MatiereClasseDTO getMatiereClasseById(Long id);
    List<MatiereClasseDTO> getAllMatiereClasses();
    
    // Requêtes spécialisées
    MatiereClasseDTO getMatiereClasseByMatiereAndClasse(Long matiereId, Long classeId);
    List<MatiereClasseDTO> getMatieresByClasse(Long classeId);
    List<MatiereClasseDTO> getClassesByMatiere(Long matiereId);
    
    // Gestion des coefficients
    void definirCoefficient(Long matiereId, Long classeId, Double coefficient);
    Double getCoefficientMatiereClasse(Long matiereId, Long classeId);
    
    // Utilitaires
    boolean isMatiereEnseigneeEnClasse(Long matiereId, Long classeId);
    List<MatiereClasseDTO> getMatieresPrincipales(Long classeId);
}