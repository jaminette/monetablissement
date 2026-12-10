package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MatiereRepository extends JpaRepository<Matiere, Long> {

    // Recherche par nom exact
    Optional<Matiere> findByNom(String nom);

    // Recherche par nom partiel (utile pour interface)
    List<Matiere> findByNomContainingIgnoreCase(String nom);
}
