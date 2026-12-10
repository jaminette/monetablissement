package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Absence;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AbsenceRepository extends JpaRepository<Absence, Long> {
    boolean existsByEleve(mon_etab.ci.projet_mon_etab_v11.entity.Eleve eleve);


    // Trouver toutes les absences d'un élève
    List<Absence> findByEleve(Eleve eleve);

    // Trouver les absences d'un élève pour une date spécifique
    List<Absence> findByEleveAndDate(Eleve eleve, LocalDate date);

    // Optionnel : toutes les absences d'un élève avec un certain statut
    List<Absence> findByEleveAndStatut(Eleve eleve, AbsenceStatus statut);

    // Optionnel : toutes les absences dans une plage de dates
    List<Absence> findByDateBetween(LocalDate start, LocalDate end);

    // Nouvelles méthodes pour les statistiques et la gestion dynamique
    List<Absence> findAllByOrderByDateDesc(Pageable pageable);

    long countByDateAndType(LocalDate date, AbsenceType type);

    long countByStatut(AbsenceStatus statut);
}
