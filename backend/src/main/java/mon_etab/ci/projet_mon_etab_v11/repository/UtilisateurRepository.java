package mon_etab.ci.projet_mon_etab_v11.repository;

import mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Tous les comptes. Contrairement aux dépôts des sous-classes (élèves, parents…), les requêtes sur
 * {@code Utilisateur} ne passent pas par le filtre d'établissement (voir {@link Utilisateur}) : les méthodes
 * générales sont donc redéfinies ici pour ne voir que l'établissement courant (tous pour la plateforme).
 * <p>
 * {@link #findByEmail} reste global, volontairement : l'e-mail est unique sur toute la plateforme et sert à
 * la connexion, à retrouver le compte connecté et à refuser un e-mail déjà pris dans un autre établissement.
 */
@Repository
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    String DANS_ETABLISSEMENT = "(:etab = 0 or u.etablissementId = :etab)";

    Optional<Utilisateur> findByEmail(String email);

    @Query("select u from Utilisateur u where u.id = :id and " + DANS_ETABLISSEMENT)
    Optional<Utilisateur> trouver(@Param("id") Long id, @Param("etab") Long etablissement);

    @Query("select u from Utilisateur u where u.role = :role and " + DANS_ETABLISSEMENT)
    List<Utilisateur> trouverParRole(@Param("role") UserRole role, @Param("etab") Long etablissement);

    @Query("select u from Utilisateur u where " + DANS_ETABLISSEMENT)
    List<Utilisateur> trouverTous(@Param("etab") Long etablissement);

    @Query("select count(u) from Utilisateur u where " + DANS_ETABLISSEMENT)
    long compter(@Param("etab") Long etablissement);

    @Override
    default Optional<Utilisateur> findById(Long id) {
        return trouver(id, EtablissementCourant.actuel());
    }

    @Override
    default boolean existsById(Long id) {
        return findById(id).isPresent();
    }

    default List<Utilisateur> findByRole(UserRole role) {
        return trouverParRole(role, EtablissementCourant.actuel());
    }

    @Override
    default List<Utilisateur> findAll() {
        return trouverTous(EtablissementCourant.actuel());
    }

    @Override
    default long count() {
        return compter(EtablissementCourant.actuel());
    }

    @Override
    default void deleteById(Long id) {
        findById(id).ifPresent(this::delete);
    }
}
