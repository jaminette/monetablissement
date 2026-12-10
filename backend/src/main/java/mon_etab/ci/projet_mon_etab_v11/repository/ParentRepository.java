package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParentRepository extends JpaRepository<Parent, Long> {

    // Recherche par email (login)
    Optional<Parent> findByEmail(String email);

    // Recherche par nom (partiel, insensible à la casse)
    List<Parent> findByNomContainingIgnoreCase(String nom);

    // Recherche par prénom (partiel, insensible à la casse)
    List<Parent> findByPrenomContainingIgnoreCase(String prenom);
}
