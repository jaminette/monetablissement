package mon_etab.ci.projet_mon_etab_v11.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Journalise chaque action enregistrée (POST réussi) des espaces : libellé lisible, chemin et paramètres utiles.
 * Les mots de passe, codes et jetons ne sont jamais recopiés.
 */
@Configuration
@RequiredArgsConstructor
public class JournalInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private final JournalService journal;

    private record Regle(Pattern chemin, DomaineJournal domaine, String libelle) {}

    private static final List<Regle> REGLES = new ArrayList<>();

    private static void r(String regex, DomaineJournal d, String libelle) {
        REGLES.add(new Regle(Pattern.compile(regex), d, libelle));
    }

    static {
        DomaineJournal F = DomaineJournal.FINANCES, N = DomaineJournal.NOTES, S = DomaineJournal.SCOLARITE, V = DomaineJournal.VIE_SCOLAIRE,
                P = DomaineJournal.PERSONNEL, C = DomaineJournal.COMPTES, R = DomaineJournal.PARAMETRES;
        r("/dirigeant/scolarite/eleves/\\d+/encaisser", F, "Encaissement");
        r("/dirigeant/scolarite/paiements/\\d+/annuler", F, "Annulation d'un paiement");
        r("/dirigeant/scolarite/eleves/\\d+/ajuster", F, "Remise ou souscription");
        r("/dirigeant/scolarite/frais/copier", F, "Reprise des frais de l'année précédente");
        r("/dirigeant/scolarite/frais/\\d+/supprimer", F, "Suppression d'un frais");
        r("/dirigeant/scolarite/frais.*", F, "Enregistrement d'un frais");
        r("/dirigeant/scolarite/relances", F, "Envoi de relances");
        r("/dirigeant/inscriptions/\\d+/confirmer", F, "Paiement d'inscription confirmé");
        r("/dirigeant/inscriptions/\\d+/rejeter", F, "Paiement d'inscription rejeté");
        r("/dirigeant/banque/alertes/\\d+/confirmer", F, "Alerte bancaire confirmée");
        r("/dirigeant/banque/alertes/\\d+/rejeter", F, "Alerte bancaire rejetée");
        r("/dirigeant/banque/salaires/run", F, "Paiement des salaires");
        r("/dirigeant/banque/bourses/verser", F, "Versement de bourses");
        r("/dirigeant/banque/.*", F, "Opération bancaire");
        r("/enseignant/evaluations/\\d+/notes/sauvegarder", N, "Saisie de notes");
        r("/enseignant/evaluations/\\d+/valider", N, "Validation des notes");
        r("/enseignant/evaluations/annoncer", N, "Annonce d'une évaluation");
        r("/dirigeant/matieres/coefficient", N, "Changement de coefficient");
        r("/dirigeant/annees/periodes/\\d+/verrou", S, "Verrouillage ou ouverture d'une période");
        r("/dirigeant/annees/cloturer", S, "Clôture de l'année scolaire");
        r("/dirigeant/annees/preparer", S, "Préparation de l'année suivante");
        r("/dirigeant/annees/passage/\\d+", S, "Décisions de passage");
        r("/dirigeant/annees/\\d+/supprimer", S, "Suppression d'une année");
        r("/dirigeant/annees.*", S, "Modification d'une année scolaire");
        r("/dirigeant/conseil", S, "Conseil de classe enregistré");
        r("/dirigeant/bareme/retablir", R, "Barème rétabli");
        r("/dirigeant/bareme", R, "Barème modifié");
        r("/dirigeant/(classes/\\d+/ues.*|ues/.*)", R, "Unités d'enseignement");
        r("/dirigeant/parametres.*", R, "Paramètres de l'établissement");
        r("/dirigeant/discipline/\\d+/traiter", V, "Sanction décidée");
        r("/(dirigeant|enseignant)/discipline", V, "Incident signalé");
        r("/enseignant/cahier.*", V, "Cahier de textes");
        r("/enseignant/appel/faire", V, "Appel");
        r("/parent/absences/justifier", V, "Absence justifiée");
        r("/dirigeant/vacations/\\d+/valider", P, "Vacations validées");
        r("/dirigeant/vacations/\\d+/payer", P, "Vacations payées");
        r("/dirigeant/vacations/statut", P, "Statut vacataire / taux horaire");
        r("/dirigeant/vacations.*", P, "Relevé des vacations");
        r("/dirigeant/personnel/\\d+/mot-de-passe", C, "Mot de passe provisoire du personnel");
        r("/dirigeant/personnel.*", C, "Compte du personnel (création ou accès)");
        r("/dirigeant/parents/\\d+/reinit-password", C, "Mot de passe d'un parent réinitialisé");
        r("/compte/mot-de-passe", C, "Changement de son mot de passe");
        r("/compte/double-auth.*", C, "Double authentification");
        r("/dirigeant/(eleves|enseignants|parents|classes|matieres|cours|filieres)/(\\d+/)?supprimer", S, "Suppression");
        r("/dirigeant/(eleves|enseignants|parents|classes|matieres|cours|filieres).*", S, "Création ou modification");
    }

    private static final Set<String> PARAMETRES = Set.of("montant", "mode", "reference", "motif", "remise", "souscrit", "fonction", "modules", "actif",
            "vacataire", "taux", "mois", "sanction", "detail", "nature", "libelle", "type", "nom", "prenom", "email", "classeId", "matiereId",
            "seuil", "verrou", "minutes", "date", "decoupage", "systeme", "echelle", "seuilAdmission", "coefficient", "periode", "enseignantId", "eleveId");

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/dirigeant/**", "/enseignant/**", "/parent/**", "/eleve/**", "/compte/**", "/carte/**")
                .excludePathPatterns("/dirigeant/cours/verifier-conflits");
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse rep, Object handler, Exception ex) {
        if (!"POST".equals(req.getMethod()) || ex != null || rep.getStatus() >= 400) {
            return;
        }
        // Refus métier : redirection avec ?error= ou message flash « error »
        String lieu = rep.getHeader("Location");
        if (lieu != null && (lieu.contains("?error=") || lieu.contains("&error="))) {
            return;
        }
        var flash = RequestContextUtils.getOutputFlashMap(req);
        if (flash != null && flash.containsKey("error")) {
            return;
        }
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        Regle regle = REGLES.stream().filter(x -> x.chemin().matcher(chemin).matches()).findFirst().orElse(null);
        DomaineJournal domaine = regle != null ? regle.domaine() : DomaineJournal.SCOLARITE;
        String action = regle != null ? regle.libelle() : "Action";
        journal.noterPour(req.getUserPrincipal() != null ? req.getUserPrincipal().getName() : null, domaine, action, detail(chemin, req));
    }

    static String detail(String chemin, HttpServletRequest req) {
        StringBuilder b = new StringBuilder(chemin);
        List<String> morceaux = new ArrayList<>();
        new TreeMap<>(req.getParameterMap()).forEach((k, v) -> {
            String cle = k.toLowerCase(Locale.ROOT);
            boolean secret = cle.contains("pass") || cle.contains("mdp") || cle.contains("mot") || cle.contains("code") || cle.contains("jeton")
                    || cle.contains("token") || cle.contains("csrf") || cle.equals("actuel") || cle.equals("nouveau") || cle.equals("confirmation");
            if (!secret && PARAMETRES.contains(k) && v.length > 0) {
                String val = String.join(",", v).strip();
                if (!val.isEmpty()) morceaux.add(k + "=" + (val.length() > 60 ? val.substring(0, 59) + "…" : val));
            }
        });
        if (!morceaux.isEmpty()) b.append(" · ").append(String.join(", ", morceaux));
        return b.toString();
    }
}
