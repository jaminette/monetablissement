package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.Frais;
import mon_etab.ci.projet_mon_etab_v11.entity.Paiement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {
    List<Paiement> findByAnnee(AnneeScolaire annee);
    List<Paiement> findByEleveIdAndAnneeOrderByDatePaiementDesc(Long eleveId, AnneeScolaire annee);
    List<Paiement> findByDatePaiementBetweenOrderByDatePaiementDesc(LocalDateTime du, LocalDateTime au);
    boolean existsByAlerteId(Long alerteId);
    java.util.Optional<Paiement> findFirstByReference(String reference);
    boolean existsByFrais(Frais frais);
}
