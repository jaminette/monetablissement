package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnseignantRepository extends JpaRepository<Enseignant, Long> {

    // Recherche par email (utile pour login)
    Optional<Enseignant> findByEmail(String email);

    // Tous les enseignants d'une classe
    List<Enseignant> findByClasses_Id(Long classeId);

    // Tous les enseignants qui enseignent une matière spécifique
    List<Enseignant> findByMatieres_Id(Long matiereId);

    // Enseignants qui enseignent une matière ET dans une classe spécifique
    List<Enseignant> findByMatieres_IdAndClasses_Id(Long matiereId, Long classeId);

    // Recherche par nom ou prénom (optionnel)
    List<Enseignant> findByNomContainingIgnoreCase(String nom);
    List<Enseignant> findByPrenomContainingIgnoreCase(String prenom);
}
