package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.ParametresEtablissementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

/**
 * Point d'accès unique aux paramètres de l'établissement.
 * Les valeurs saisies dans « Paramètres » priment ; à défaut, celles de application.properties.
 */
@Service
@RequiredArgsConstructor
@Transactional // la session (et donc l'établissement) est celle de la transaction
public class ParametresService {

    private final ParametresEtablissementRepository repository;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    /**
     * Établissement de la session Hibernate en cours (et non celui de l'utilisateur, qui peut différer si la
     * session a été ouverte avant la connexion) : chaque établissement a sa fiche, d'identifiant égal au sien.
     */
    private Long etablissement() {
        Object id = em.unwrap(org.hibernate.Session.class).getTenantIdentifierValue();
        return id instanceof Long l ? l : null;
    }

    /** Paramètres enregistrés (jamais null : une fiche vide est créée au premier appel). */
    @Transactional
    public ParametresEtablissement get() {
        Long id = etablissement();
        if (!mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.reel(id)) {
            // Plateforme ou contexte sans établissement : valeurs par défaut, rien n'est enregistré
            return ParametresEtablissement.builder()
                    .anneeScolaire(anneeScolaireCourante())
                    .devise("XOF")
                    .pays("Côte d'Ivoire")
                    .build();
        }
        return repository.findById(id).orElseGet(() -> repository.save(ParametresEtablissement.builder()
                .id(id)
                .anneeScolaire(anneeScolaireCourante())
                .devise("XOF")
                .pays("Côte d'Ivoire")
                .build()));
    }

    @Transactional
    public ParametresEtablissement enregistrer(ParametresEtablissement saisie) {
        Long id = etablissement();
        if (!mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.reel(id)) {
            throw new IllegalStateException("Aucun établissement : paramètres non enregistrables");
        }
        saisie.setId(id);
        saisie.setEtablissementId(id);
        return repository.save(saisie);
    }

    /** Fiche « identité » renseignée ? Sert au guide de démarrage. */
    public boolean identiteRenseignee() {
        return StringUtils.hasText(get().getNom());
    }

    public String nomEtablissement() {
        String nom = get().getNom();
        return StringUtils.hasText(nom) ? nom : "Smart Academy";
    }

    /** Type d'établissement (collège / lycée par défaut). */
    public mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement type() {
        var t = get().getTypeEtablissement();
        return t != null ? t : mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SECONDAIRE;
    }

    /** Université ou formation professionnelle : chaque classe appartient à une filière. */
    public boolean filieresObligatoires() {
        return type().isFilieresObligatoires();
    }

    /** « Étudiant » dans le supérieur, « Élève » ailleurs. */
    public String libelleEleve() {
        return type() == mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SUPERIEUR
                || type() == mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.PROFESSIONNEL ? "Étudiant" : "Élève";
    }

    public String devise() {
        return ouDefaut(get().getDevise(), "XOF");
    }

    public static String anneeScolaireCourante() {
        int debut = Trimestre.anneeScolaire(LocalDate.now());
        return debut + "-" + (debut + 1);
    }

    private static String ouDefaut(String valeur, String defaut) {
        return StringUtils.hasText(valeur) ? valeur.trim() : (defaut == null ? "" : defaut);
    }
}
