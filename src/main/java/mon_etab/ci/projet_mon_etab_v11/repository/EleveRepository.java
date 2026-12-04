package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EleveRepository extends JpaRepository<Eleve, Long> {

    // Recherche par email (utile pour login)
    Optional<Eleve> findByEmail(String email);

    // Tous les élèves d'une classe
    List<Eleve> findByClasse(Classe classe);
    
    // Nombre d'élèves dans une classe
    long countByClasse(Classe classe);

    // Recherche par nom ou prénom (optionnel)
    List<Eleve> findByNomContainingIgnoreCase(String nom);
    List<Eleve> findByPrenomContainingIgnoreCase(String prenom);
}
