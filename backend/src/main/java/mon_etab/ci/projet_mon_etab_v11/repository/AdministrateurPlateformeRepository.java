package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdministrateurPlateformeRepository extends JpaRepository<AdministrateurPlateforme, Long> {

    Optional<AdministrateurPlateforme> findByEmail(String email);
}
