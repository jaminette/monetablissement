package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Facture;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FactureRepository extends JpaRepository<Facture, Long> {

    List<Facture> findAllByOrderByEcheanceDescIdDesc();

    List<Facture> findByEtablissementIdOrderByEcheanceDescIdDesc(Long etablissementId);
}
