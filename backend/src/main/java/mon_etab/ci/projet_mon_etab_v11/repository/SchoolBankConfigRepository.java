package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.SchoolBankConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface SchoolBankConfigRepository extends JpaRepository<SchoolBankConfig, Long> {

    // Méthode historique attendue par BankSettingsServiceImpl
    Optional<SchoolBankConfig> findTopByOrderByIdAsc();

    // Nouvelle approche: prendre la plus récente
    @Query("select c from SchoolBankConfig c order by c.id desc")
    java.util.List<SchoolBankConfig> findAllOrderByIdDesc();

    default Optional<SchoolBankConfig> findLatest() {
        var all = findAllOrderByIdDesc();
        return (all != null && !all.isEmpty()) ? Optional.of(all.get(0)) : Optional.empty();
    }
}
