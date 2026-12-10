package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.JournalAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface JournalActionRepository extends JpaRepository<JournalAction, Long> {
    List<JournalAction> findByQuandBetweenOrderByQuandDescIdDesc(LocalDateTime du, LocalDateTime au);
    long countByAuteurAndActionAndQuandAfter(String auteur, String action, LocalDateTime depuis);
}
