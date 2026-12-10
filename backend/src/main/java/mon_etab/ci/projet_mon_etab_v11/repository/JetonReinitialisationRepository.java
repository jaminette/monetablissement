package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.JetonReinitialisation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JetonReinitialisationRepository extends JpaRepository<JetonReinitialisation, Long> {
    Optional<JetonReinitialisation> findByEmpreinte(String empreinte);
    long countByUtilisateurIdAndCreeLeAfter(Long utilisateurId, LocalDateTime depuis);
    List<JetonReinitialisation> findByUtilisateurIdAndUtiliseLeIsNull(Long utilisateurId);
}
