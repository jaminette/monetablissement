package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Notification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByDestinataireIdOrderByCreeLeDesc(Long destinataireId, Pageable page);
    List<Notification> findTop50ByDestinataireIdAndCreeLeAfterOrderByCreeLeDesc(Long destinataireId, java.time.LocalDateTime depuis);
    long countByDestinataireIdAndLueFalse(Long destinataireId);

    @Modifying
    @Query("update Notification n set n.lue = true where n.destinataire.id = :id and n.lue = false")
    int toutLire(Long id);
}
