package mon_etab.ci.projet_mon_etab_v11.controller;

import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/** Page vitrine publique : à quoi sert Smart Academy, ses rôles, leurs modules et leur usage. */
@Controller
public class VitrineController {

    public record Module(String titre, String description, String icone) {}

    public record Role(String code, String nom, String icone, String couleur, String pourQui, List<String> usages, List<Module> modules) {}

    public record Atout(String titre, String texte, String icone) {}

    static final List<Role> ROLES = List.of(
            new Role("direction", "Direction", "fa-user-tie", "#0B1F5C",
                    "Le chef d'établissement : il configure l'établissement, pilote l'année et garde la main sur tous les modules.",
                    List.of("Configurer l'établissement, l'année scolaire, ses périodes et le barème de notation",
                            "Inscrire les élèves, composer les classes et planifier les cours",
                            "Éditer les bulletins, tenir les conseils de classe et décider du passage",
                            "Suivre l'encaissement des frais, relancer les familles, payer les vacataires",
                            "Créer les comptes du personnel administratif et choisir leurs accès"),
                    List.of(new Module("Tableau de bord", "Les chiffres clés de l'établissement", "fa-chart-pie"),
                            new Module("Statistiques", "Effectifs, cours, absences", "fa-chart-column"),
                            new Module("Élèves", "Inscriptions et fiches", "fa-user-graduate"),
                            new Module("Parents", "Comptes famille", "fa-people-roof"),
                            new Module("Filières", "Formations, facultés et cycles", "fa-sitemap"),
                            new Module("Classes", "Niveaux, divisions et effectifs", "fa-door-open"),
                            new Module("Matières", "Disciplines et coefficients", "fa-layer-group"),
                            new Module("Cours", "Planification hebdomadaire", "fa-book-open"),
                            new Module("Emplois du temps", "Calendrier par classe", "fa-calendar-week"),
                            new Module("Années scolaires", "Périodes, verrouillage, passage", "fa-calendar-days"),
                            new Module("Cartes scolaires", "Impression par classe ou par fiche", "fa-id-card"),
                            new Module("Bulletins", "Bulletins et relevés en PDF", "fa-file-lines"),
                            new Module("Conseils de classe", "Distinctions et appréciations", "fa-users-rectangle"),
                            new Module("Barème et notation", "Échelle /10, /20 ou crédits LMD", "fa-ruler"),
                            new Module("Discipline", "Incidents et sanctions", "fa-scale-balanced"),
                            new Module("Cahiers de textes", "Séances et devoirs par classe", "fa-book"),
                            new Module("Inscriptions", "Dossiers et frais d'inscription", "fa-file-signature"),
                            new Module("Scolarité et caisse", "Frais en tranches, reçus, relances", "fa-coins"),
                            new Module("Enseignants", "Équipe pédagogique", "fa-chalkboard-user"),
                            new Module("Vacations", "Heures des vacataires et paie", "fa-business-time"),
                            new Module("Personnel et accès", "Comptes et droits de l'administration", "fa-id-badge"),
                            new Module("Paramètres", "Identité, type d'établissement", "fa-gear"))),
            new Role("personnel", "Personnel administratif", "fa-id-badge", "#0E7490",
                    "Censeur, secrétaire, économe, éducateur… Chacun n'ouvre que les domaines que la direction lui confie.",
                    List.of("Secrétaire : inscriptions, fiches élèves, classes et cartes scolaires",
                            "Économe : caisse, reçus, relances et journal des encaissements",
                            "Éducateur : discipline, absences et cahiers de textes",
                            "Censeur : bulletins, conseils de classe et suivi pédagogique"),
                    List.of(new Module("Pilotage", "Tableau de bord et statistiques", "fa-chart-pie"),
                            new Module("Élèves", "Élèves, parents, inscriptions et cartes", "fa-user-graduate"),
                            new Module("Pédagogie", "Classes, cours, bulletins, années et barème", "fa-book-open"),
                            new Module("Vie scolaire", "Discipline et cahiers de textes", "fa-scale-balanced"),
                            new Module("Finances", "Scolarité et caisse", "fa-coins"),
                            new Module("Personnel", "Enseignants et vacations", "fa-chalkboard-user"))),
            new Role("enseignant", "Enseignant", "fa-chalkboard-user", "#0A6FC2",
                    "Le professeur, permanent ou vacataire : il fait l'appel, note ses élèves et tient son cahier de textes.",
                    List.of("Faire l'appel au début de chaque cours, depuis un téléphone",
                            "Programmer les évaluations et saisir les notes, la moyenne se calcule seule",
                            "Remplir le cahier de textes et donner les devoirs : les familles sont prévenues",
                            "Signaler un incident de discipline à la direction",
                            "Vacataire : suivre ses heures validées et payées"),
                    List.of(new Module("Tableau de bord", "Ma journée en un coup d'œil", "fa-chart-pie"),
                            new Module("Faire l'appel", "Présences, absences, retards", "fa-clipboard-check"),
                            new Module("Notes et évaluations", "Évaluations et saisie des notes", "fa-pen-to-square"),
                            new Module("Absences", "Suivi de mes classes", "fa-user-clock"),
                            new Module("Cahier de textes", "Séances et devoirs donnés", "fa-book"),
                            new Module("Emploi du temps", "Ma semaine de cours", "fa-calendar-week"),
                            new Module("Mes classes", "Listes et coordonnées", "fa-door-open"),
                            new Module("Discipline", "Signaler un incident", "fa-scale-balanced"),
                            new Module("Mes vacations", "Heures effectuées et paiements", "fa-business-time"))),
            new Role("parent", "Parent", "fa-people-roof", "#7C5CD6",
                    "Le responsable de l'élève : il suit la scolarité de ses enfants et règle les frais sans se déplacer.",
                    List.of("Voir les notes, les absences et l'emploi du temps de chaque enfant",
                            "Justifier une absence et connaître les devoirs à faire",
                            "Payer les frais de scolarité et télécharger les reçus",
                            "Demander un rendez-vous ou écrire à un enseignant",
                            "Recevoir les alertes par notification, e-mail ou SMS"),
                    List.of(new Module("Tableau de bord", "Vue d'ensemble", "fa-chart-pie"),
                            new Module("Mes enfants", "Notes, absences, emplois du temps", "fa-children"),
                            new Module("Devoirs et vie scolaire", "Cahier de textes et discipline", "fa-book"),
                            new Module("Cartes scolaires", "Cartes de mes enfants", "fa-id-card"),
                            new Module("Rendez-vous", "Rencontrer un enseignant", "fa-calendar-check"),
                            new Module("Contacter", "Écrire aux enseignants", "fa-envelope"),
                            new Module("Frais de scolarité", "Échéances, paiement en ligne et reçus", "fa-coins"))),
            new Role("eleve", "Élève / étudiant", "fa-user-graduate", "#0B7A5C",
                    "L'apprenant : il consulte ses notes, son emploi du temps et le travail à faire.",
                    List.of("Consulter ses notes et sa moyenne par période",
                            "Voir l'emploi du temps et les évaluations annoncées",
                            "Retrouver les devoirs du cahier de textes",
                            "Présenter sa carte scolaire numérique à l'entrée"),
                    List.of(new Module("Tableau de bord", "Ma semaine en un coup d'œil", "fa-chart-pie"),
                            new Module("Mes notes", "Bulletin par période", "fa-star-half-stroke"),
                            new Module("Emploi du temps", "Cours et évaluations", "fa-calendar-week"),
                            new Module("Devoirs et vie scolaire", "Travail à faire et discipline", "fa-book"),
                            new Module("Absences", "Absences et retards", "fa-user-clock"),
                            new Module("Ma carte scolaire", "À présenter à l'entrée", "fa-id-card"))));

    /** Exemples de postes du personnel administratif : intitulé, domaines ouverts, icône. */
    static final List<String[]> POSTES = List.of(
            new String[]{"Secrétaire", "Inscriptions, fiches élèves, comptes parents et cartes scolaires", "fa-folder-open"},
            new String[]{"Économe / comptable", "Encaissements, reçus, relances et journal de caisse", "fa-coins"},
            new String[]{"Éducateur / surveillant", "Absences, discipline et cahiers de textes", "fa-scale-balanced"},
            new String[]{"Censeur", "Emplois du temps, bulletins et conseils de classe", "fa-book-open"},
            new String[]{"Responsable du personnel", "Enseignants et heures des vacataires", "fa-chalkboard-user"});

    static final List<Atout> ATOUTS = List.of(
            new Atout("Inscriptions et dossiers", "Fiches élèves avec photo, classes, filières, comptes parents créés à l'inscription et cartes scolaires imprimables.", "fa-user-graduate"),
            new Atout("Notes et bulletins", "Barème adapté au primaire (/10), au secondaire (/20) ou au supérieur (crédits LMD), bulletins PDF et conseils de classe.", "fa-file-lines"),
            new Atout("Scolarité et caisse", "Frais en tranches, paiement en ligne par Mobile Money ou carte, reçus numérotés, relances et journal de caisse en FCFA.", "fa-coins"),
            new Atout("Vie scolaire", "Appel en classe, absences à justifier, cahier de textes, devoirs et discipline.", "fa-scale-balanced"),
            new Atout("Familles informées", "Notifications dans l'application, par e-mail et par SMS : absence, note, devoir, paiement, bulletin.", "fa-bell"),
            new Atout("Équipe administrative", "Secrétaire, économe, éducateur, censeur : chacun son compte, limité aux domaines choisis par la direction. Heures des vacataires relevées et payées.", "fa-id-badge"));

    /** Prépare le modèle et renvoie la vue (aussi utilisée par « / » pour un visiteur). */
    /** Vidéos de démonstration (static/videos/<code>.mp4, .vtt et .jpg), dans l'ordre de lecture. */
    public record Video(String code, String titre, String resume, String icone, String couleur) {}

    static final List<Video> VIDEOS = List.of(
            new Video("direction", "La direction", "Configurer, inscrire, planifier, encaisser", "fa-user-tie", "#0B1F5C"),
            new Video("personnel", "Le personnel", "Des accès sur mesure pour l'administration", "fa-id-badge", "#0E7490"),
            new Video("enseignant", "L'enseignant", "L'appel, les notes et le cahier de textes", "fa-chalkboard-user", "#0A6FC2"),
            new Video("parent", "Le parent", "Suivre ses enfants et payer en ligne", "fa-people-roof", "#7C5CD6"),
            new Video("eleve", "L'élève", "Notes, emploi du temps et devoirs", "fa-user-graduate", "#0B7A5C"));

    private final ParametresService parametres;

    public VitrineController(ParametresService parametres) {
        this.parametres = parametres;
    }

    /** Coordonnées publiques de l'établissement pour le pied de page (champs vides ignorés). */
    public record Coordonnees(String nom, String sigle, String adresse, String ville, String pays, String telephone,
                              String email, String siteWeb, String lienSite, String directionRegionale, String code) {
        public boolean contact() { return adresse != null || ville != null || telephone != null || email != null || siteWeb != null; }
    }

    static Coordonnees coordonnees(ParametresService service) {
        try {
            ParametresEtablissement p = service.get();
            String site = net(p.getSiteWeb());
            String lien = site == null ? null : (site.matches("(?i)https?://.*") ? site : "https://" + site);
            String nom = net(p.getNom());
            return new Coordonnees(nom != null && !"Smart Academy".equals(nom) ? nom : null, net(p.getSigle()), net(p.getAdresse()),
                    net(p.getVille()), net(p.getPays()), net(p.getTelephone()), net(p.getEmail()),
                    site == null ? null : site.replaceFirst("(?i)^https?://", "").replaceFirst("/$", ""), lien,
                    net(p.getDirectionRegionale()), net(p.getCodeEtablissement()));
        } catch (RuntimeException e) {
            return new Coordonnees(null, null, null, null, null, null, null, null, null, null, null);
        }
    }

    private static String net(String v) {
        return v == null || v.isBlank() ? null : v.strip();
    }

    static String vitrine(Model model, ParametresService service) {
        model.addAttribute("etab", coordonnees(service));
        model.addAttribute("annee", java.time.Year.now().getValue());
        model.addAttribute("videos", VIDEOS);
        model.addAttribute("postes", POSTES);
        model.addAttribute("roles", ROLES);
        model.addAttribute("atouts", ATOUTS);
        model.addAttribute("nbModules", ROLES.stream().mapToInt(r -> r.modules().size()).sum());
        return "vitrine";
    }

    @GetMapping("/presentation")
    public String presentation(Model model) {
        return vitrine(model, parametres);
    }
}
