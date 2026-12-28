package mon_etab.ci.projet_mon_etab_v11.config.etablissement;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.List;
import java.util.Map;

/**
 * Dit à Hibernate à quel établissement appartient la session ouverte (multi-établissements, base partagée).
 * <ul>
 *   <li>une exécution forcée ({@link ExecutionEtablissement}) prime : connexion, mot de passe oublié,
 *       notification PayDunya, tâches planifiées, back-office ;</li>
 *   <li>un utilisateur connecté voit son établissement ; l'administrateur de la plateforme est « racine »
 *       (aucun filtre) ; un compte introuvable ne voit rien ;</li>
 *   <li>un visiteur (pages publiques) : l'établissement dont il a ouvert la vitrine ({@code /e/<code>}), sinon
 *       le seul établissement s'il n'y en a qu'un, sinon aucun (pages génériques de Smart Academy) ;</li>
 *   <li>hors requête (démarrage, données de démonstration) : l'établissement n° 1.</li>
 * </ul>
 * Attention : Hibernate lit cette valeur à l'ouverture de la session ; une session déjà ouverte la garde.
 */
@Component
public class EtablissementCourant implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

    /** Plateforme : aucun filtre (administrateur de la plateforme). */
    public static final Long RACINE = 0L;
    /** Aucun établissement : ne voit aucune donnée. */
    public static final Long AUCUN = -1L;
    /** Établissement historique (données d'avant le multi-établissements) et contexte public. */
    public static final Long DEFAUT = 1L;

    private static final String CLE_REQUETE = EtablissementCourant.class.getName() + ".";

    private static final ThreadLocal<Long> FORCE = new ThreadLocal<>();

    /** Attribut de session : établissement choisi par un visiteur (vitrine {@code /e/<code>}). */
    public static final String CHOIX_VISITEUR = EtablissementCourant.class.getName() + ".visiteur";

    /** Seul établissement de la plateforme (ou -1 s'il y en a plusieurs), relu au plus toutes les 15 secondes. */
    private volatile long[] seul = null; // {instant, id ou -1, génération}
    /** Incrémentée à chaque création d'établissement : invalide les valeurs mémorisées. */
    private static final java.util.concurrent.atomic.AtomicLong GENERATION = new java.util.concurrent.atomic.AtomicLong();

    private final ObjectProvider<JdbcTemplate> jdbc;

    /**
     * Établissement d'un utilisateur authentifié absent de la base. Par défaut {@link #AUCUN} : il ne voit rien.
     * Seuls les tests (comptes fictifs de Spring Security) le placent dans l'établissement n° 1.
     */
    private final Long compteInconnu;

    private static volatile EtablissementCourant instance;

    public EtablissementCourant(ObjectProvider<JdbcTemplate> jdbc,
                                @org.springframework.beans.factory.annotation.Value("${app.etablissement.compte-inconnu:-1}") Long compteInconnu) {
        this.jdbc = jdbc;
        this.compteInconnu = compteInconnu;
        instance = this;
    }

    /** Valeur du paramètre du filtre des comptes ({@code Utilisateur}) : l'établissement courant. */
    public static class Parametre implements java.util.function.Supplier<Long> {
        @Override
        public Long get() {
            return actuel();
        }
    }

    /** Établissement courant, hors des beans Spring (entités, dépôts). */
    public static Long actuel() {
        EtablissementCourant e = instance;
        return e == null ? DEFAUT : e.resolveCurrentTenantIdentifier();
    }

    /** Établissement d'un compte créé maintenant (même règle que pour les autres données). */
    public static Long pourEnregistrement() {
        return actuel();
    }

    @Override
    public void customize(Map<String, Object> proprietes) {
        proprietes.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }

    @Override
    public Long resolveCurrentTenantIdentifier() {
        Long force = FORCE.get();
        if (force != null) {
            return force;
        }
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken || a.getName() == null) {
            return visiteur();
        }
        return deCompte(a.getName());
    }

    /** Établissement d'un visiteur non connecté (voir la documentation de la classe). */
    private Long visiteur() {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete == null) {
            return DEFAUT;
        }
        if (requete.getAttribute(CHOIX_VISITEUR, RequestAttributes.SCOPE_SESSION) instanceof Long choisi) {
            return choisi;
        }
        Long unique = unique();
        return unique != null ? unique : AUCUN;
    }

    /** Le seul établissement, s'il n'y en a qu'un (sinon null). */
    public Long unique() {
        long maintenant = System.currentTimeMillis();
        long[] connu = seul;
        long generation = GENERATION.get();
        if (connu == null || maintenant - connu[0] > 15_000 || connu[2] != generation) {
            List<Long> ids = jdbc.getObject().queryForList("select id from etablissements order by id fetch first 2 rows only", Long.class);
            connu = new long[]{maintenant, ids.size() == 1 ? ids.get(0) : -1, generation};
            seul = connu;
        }
        return connu[1] > 0 ? connu[1] : null;
    }

    /** À appeler après la création d'un établissement. */
    public static void oublierUnique() {
        GENERATION.incrementAndGet();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    @Override
    public boolean isRoot(Long etablissement) {
        return RACINE.equals(etablissement);
    }

    /** Établissement de la session en cours de construction (ou à ouvrir) sur ce fil. */
    public Long courant() {
        return resolveCurrentTenantIdentifier();
    }

    /** Vrai si l'identifiant désigne un vrai établissement (ni la plateforme, ni « aucun »). */
    public static boolean reel(Long etablissement) {
        return etablissement != null && etablissement > 0;
    }

    /** Établissement d'un compte, d'après son e-mail (mis en mémoire pour la durée de la requête). */
    public Long deCompte(String email) {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        String cle = CLE_REQUETE + email;
        if (requete != null && requete.getAttribute(cle, RequestAttributes.SCOPE_REQUEST) instanceof Long connu) {
            return connu;
        }
        List<Map<String, Object>> lignes = jdbc.getObject().queryForList(
                "select etablissement_id, role from utilisateur where email = ?", email);
        Long resultat;
        if (lignes.isEmpty()) {
            resultat = compteInconnu;
        } else if (lignes.size() > 1) {
            resultat = AUCUN;
        } else if ("SUPER_ADMIN".equals(lignes.get(0).get("role"))) {
            resultat = RACINE;
        } else {
            Object id = lignes.get(0).get("etablissement_id");
            resultat = id instanceof Number n && n.longValue() > 0 ? n.longValue() : AUCUN;
        }
        if (requete != null) {
            requete.setAttribute(cle, resultat, RequestAttributes.SCOPE_REQUEST);
        }
        return resultat;
    }

    /** Établissement d'un utilisateur, d'après son identifiant ({@link #AUCUN} s'il n'existe pas). */
    public Long deUtilisateur(long utilisateurId) {
        List<Long> ids = jdbc.getObject().queryForList(
                "select etablissement_id from utilisateur where id = ?", Long.class, utilisateurId);
        return ids.size() == 1 && ids.get(0) != null ? ids.get(0) : AUCUN;
    }

    /** Établissement du compte visé par un lien « mot de passe oublié » (empreinte du jeton). */
    public Long deJeton(String empreinte) {
        List<Long> ids = jdbc.getObject().queryForList("select u.etablissement_id from jetons_reinitialisation j "
                + "join utilisateur u on u.id = j.utilisateur_id where j.empreinte = ?", Long.class, empreinte);
        return ids.size() == 1 && ids.get(0) != null ? ids.get(0) : AUCUN;
    }

    static Long force() {
        return FORCE.get();
    }

    static void forcer(Long etablissement) {
        if (etablissement == null) {
            FORCE.remove();
        } else {
            FORCE.set(etablissement);
        }
    }
}
