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
public class ParametresService {

    static final long ID = 1L;

    private final ParametresEtablissementRepository repository;

    @Value("${bank.establishment.id:}")
    private String defautEtablissementId;

    @Value("${bank.school.account-id:}")
    private String defautCompteId;

    @Value("${bank.establishment.account-number:${bank.school.account-number:}}")
    private String defautNumeroCompte;

    /** Paramètres enregistrés (jamais null : une fiche vide est créée au premier appel). */
    @Transactional
    public ParametresEtablissement get() {
        return repository.findById(ID).orElseGet(() -> repository.save(ParametresEtablissement.builder()
                .id(ID)
                .anneeScolaire(anneeScolaireCourante())
                .devise("XOF")
                .pays("Côte d'Ivoire")
                .build()));
    }

    @Transactional
    public ParametresEtablissement enregistrer(ParametresEtablissement saisie) {
        saisie.setId(ID);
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

    public String etablissementId() {
        return ouDefaut(get().getBanqueEtablissementId(), defautEtablissementId);
    }

    public String compteId() {
        return ouDefaut(get().getBanqueCompteId(), defautCompteId);
    }

    public String numeroCompte() {
        return ouDefaut(get().getBanqueNumeroCompte(), defautNumeroCompte);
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
