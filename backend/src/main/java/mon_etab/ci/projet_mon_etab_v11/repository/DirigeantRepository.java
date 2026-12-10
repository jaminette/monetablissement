package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DirigeantRepository extends JpaRepository<Dirigeant, Long> {

    // Recherche par email (utile pour login ou vérification)
    Optional<Dirigeant> findByEmail(String email);
}
