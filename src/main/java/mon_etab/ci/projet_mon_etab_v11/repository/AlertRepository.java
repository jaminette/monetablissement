package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Alert;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {
    List<Alert> findByStatus(AlertStatus status);
    List<Alert> findByTypeAndStatus(AlertType type, AlertStatus status);
}
