package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.MatiereClasse;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MatiereClasseRepository extends JpaRepository<MatiereClasse, Long> {

    // Trouver la configuration matière-classe spécifique
    Optional<MatiereClasse> findByMatiereAndClasse(Matiere matiere, Classe classe);
    
    // Toutes les matières d'une classe avec leurs coefficients
    List<MatiereClasse> findByClasse(Classe classe);
    
    // Toutes les classes où une matière est enseignée
    List<MatiereClasse> findByMatiere(Matiere matiere);
    
    // Matières principales d'une classe
    List<MatiereClasse> findByClasseAndImportance(Classe classe, String importance);
    
    // Vérifier si une matière est enseignée dans une classe
    boolean existsByMatiereAndClasse(Matiere matiere, Classe classe);
}