package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AlertType;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import mon_etab.ci.projet_mon_etab_v11.service.PrerequisService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Page d'accueil (modèle Softwind) : bandeau, éléments en attente et toutes les applications
 * du rôle, filtrables par catégorie. Remplace la redirection directe vers le tableau de bord.
 */
@Controller
@RequiredArgsConstructor
public class AccueilController {

    private final ParametresService parametres;
    private final PrerequisService prerequis;
    private final AlertRepository alertRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EnseignantRepository enseignantRepository;
    private final EleveRepository eleveRepository;
    private final CoursRepository coursRepository;
    private final FiliereRepository filiereRepository;
    private final EnseignantService enseignantService;
    private final CoursService coursService;
    private final EvaluationService evaluationService;
    private final ParentService parentService;
    private final AbsenceService absenceService;
    private final RendezVousService rendezVousService;
    private final EleveService eleveService;
    private final NoteService noteService;

    /** Une application de la grille. */
    public record App(String titre, String description, String icone, String couleur, String lien, String categorie, long badge) {}

    /** Indicateur de la page d'accueil : valeur, détail, et éventuellement une série (barres) ou un pourcentage (anneau). */
    public record Kpi(String libelle, String valeur, String detail, String icone, String couleur, List<Long> serie, Integer pct) {}

    /** Bouton d'action rapide de la carte d'accueil. */
    public record Action(String libelle, String lien, String icone, boolean primaire) {}

    /** Effectif d'une classe (barres de la page d'accueil de la direction). */
    public record Effectif(String nom, long nombre, int pct) {}

    /** Bandeau « cours en cours / prochain cours » (enseignant, élève). */
    public record Hero(String etat, String titre, String detail, Long coursId, boolean enCours) {}

    /** Un élément des blocs « en attente ». */
    public record Attente(String titre, String detail, String lien, String icone) {}

    @GetMapping("/")
    public String accueil(Authentication auth, Model model) {
        if (auth == null) {
            return "redirect:/login";
        }
        String role = auth.getAuthorities().stream().map(a -> a.getAuthority()).findFirst().orElse("");
        List<App> apps = new ArrayList<>();
        List<Attente> validations = new ArrayList<>();
        List<Attente> taches = new ArrayList<>();
        String eleves = parametres.libelleEleve() + "s";
        List<Action> actions = new ArrayList<>();
        List<Kpi> kpis = new ArrayList<>();
        String sousTitre = "";

        switch (role) {
            case "ROLE_ADMIN" -> {
                long inscriptions = compter(() -> (long) alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.PENDING).size());
                long sansClasse = compter(() -> eleveRepository.findAll().stream().filter(e -> e.getClasse() == null).count());
                apps.add(new App("Tableau de bord", "Indicateurs de l'établissement", "fa-chart-pie", "#0B1F5C", "/dirigeant/dashboard", "Pilotage", 0));
                apps.add(new App("Statistiques", "Effectifs, cours, absences", "fa-chart-column", "#0E7490", "/dirigeant/statistiques", "Pilotage", 0));
                apps.add(new App(eleves, "Inscriptions et fiches", "fa-user-graduate", "#0A6FC2", "/dirigeant/eleves", "Scolarité", sansClasse));
                if (parametres.filieresObligatoires() || filiereRepository.count() > 0) {
                    apps.add(new App("Filières", "Formations, facultés et cycles", "fa-sitemap", "#7C5CD6", "/dirigeant/filieres", "Scolarité", 0));
                }
                apps.add(new App("Classes", "Niveaux, divisions et effectifs", "fa-door-open", "#D9822B", "/dirigeant/classes", "Scolarité", 0));
                apps.add(new App("Matières", "Disciplines et coefficients", "fa-layer-group", "#9333EA", "/dirigeant/matieres", "Scolarité", 0));
                apps.add(new App("Cours", "Planification hebdomadaire", "fa-book-open", "#1F8F5A", "/dirigeant/cours", "Scolarité", 0));
                apps.add(new App("Emplois du temps", "Calendrier par classe", "fa-calendar-week", "#0E7490", "/dirigeant/cours/emploi-du-temps", "Scolarité", 0));
                apps.add(new App("Cartes scolaires", "Impression par classe ou par fiche", "fa-id-card", "#C2410C", "/dirigeant/classes", "Scolarité", 0));
                apps.add(new App("Enseignants", "Équipe pédagogique", "fa-chalkboard-user", "#1F8F5A", "/dirigeant/enseignants", "Personnes", 0));
                apps.add(new App("Parents", "Comptes famille", "fa-people-roof", "#7C5CD6", "/dirigeant/parents", "Personnes", 0));
                apps.add(new App("Inscriptions", "Paiements à valider", "fa-file-signature", "#B42318", "/dirigeant/inscriptions", "Finances", inscriptions));
                apps.add(new App("Banque", "Salaires, bourses, virements", "fa-building-columns", "#0B1F5C", "/dirigeant/banque", "Finances", 0));
                apps.add(new App("Paramètres", "Établissement, année, banque", "fa-gear", "#5B6478", "/dirigeant/parametres", "Administration", 0));
                apps.add(new App("Mon profil", "Coordonnées et mot de passe", "fa-id-badge", "#5B6478", "/dirigeant/profil", "Administration", 0));
                if (inscriptions > 0) {
                    validations.add(new Attente(inscriptions + " paiement(s) d'inscription", "À vérifier puis confirmer", "/dirigeant/inscriptions", "fa-file-signature"));
                }
                if (sansClasse > 0) {
                    taches.add(new Attente(sansClasse + " " + eleves.toLowerCase() + " sans classe", "À affecter à une classe", "/dirigeant/eleves", "fa-user-graduate"));
                }
                configuration(model);
                long nbEleves = compter(eleveRepository::count);
                long nbEns = compter(enseignantRepository::count);
                long nbClasses = compter(classeRepository::count);
                sousTitre = pluriel(nbEleves, parametres.libelleEleve().toLowerCase()) + " · " + pluriel(nbEns, "enseignant")
                        + " · " + pluriel(nbClasses, "classe");
                List<Effectif> parClasse = new ArrayList<>(liste(() -> classeRepository.findAll().stream()
                        .map(c -> new Effectif(c.getNom(), c.getEleves() == null ? 0 : c.getEleves().size(), 0)).toList()));
                long maxi = parClasse.stream().mapToLong(Effectif::nombre).max().orElse(0);
                model.addAttribute("effectifs", parClasse.stream()
                        .sorted(Comparator.comparing(Effectif::nom, String.CASE_INSENSITIVE_ORDER))
                        .map(e -> new Effectif(e.nom(), e.nombre(), maxi == 0 ? 0 : (int) Math.round(100.0 * e.nombre() / maxi)))
                        .toList());
                List<Long> effectifs = liste(() -> classeRepository.findAll().stream()
                        .map(c -> (long) (c.getEleves() == null ? 0 : c.getEleves().size())).toList());
                long absentsJour = compter(() -> absenceService.getStatistiquesAbsences().getOrDefault("absencesAujourdhui", 0L));
                int presence = nbEleves == 0 ? 100 : (int) Math.max(0, Math.round(100.0 * (nbEleves - absentsJour) / nbEleves));
                long confirmees = compter(() -> (long) alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.CONFIRMED).size());
                kpis.add(new Kpi(eleves, String.valueOf(nbEleves), "Effectif par classe", "fa-user-graduate", "#0A6FC2", effectifs, null));
                kpis.add(new Kpi("Présence du jour", presence + " %", absentsJour + " absent(s) aujourd'hui", "fa-user-check", "#1F8F5A", null, presence));
                kpis.add(new Kpi("Enseignants", String.valueOf(nbEns),
                        nbEns == 0 ? "Aucun enseignant" : String.format(java.util.Locale.FRENCH, "%.1f %s par enseignant", (double) nbEleves / nbEns, parametres.libelleEleve().toLowerCase() + "s"),
                        "fa-chalkboard-user", "#7C5CD6", null, null));
                kpis.add(new Kpi("Inscriptions payées", String.valueOf(confirmees), inscriptions + " en attente de validation", "fa-file-signature", "#D9822B", null, null));
                actions.add(new Action("Inscrire un " + parametres.libelleEleve().toLowerCase(), "/dirigeant/eleves/nouveau", "fa-user-plus", true));
                actions.add(new Action("Tableau de bord", "/dirigeant/dashboard", "fa-chart-pie", false));
            }
            case "ROLE_TEACHER" -> {
                var ens = enseignantService.getEnseignantByEmail(auth.getName());
                long aSaisir = compter(() -> (long) evaluationService.getEvaluationsASaisirAvecFiltres(ens.getId(), null, null, null).size());
                List<CoursDTO> duJour = liste(() -> coursService.getCoursByEnseignant(ens.getId()).stream()
                        .filter(c -> c.getJour() == LocalDate.now().getDayOfWeek() && c.getHeureDebut() != null)
                        .sorted(Comparator.comparing(CoursDTO::getHeureDebut)).toList());
                apps.add(new App("Tableau de bord", "Ma journée en un coup d'œil", "fa-chart-pie", "#0B1F5C", "/enseignant/dashboard", "Pilotage", 0));
                apps.add(new App("Mes classes", "Listes et coordonnées", "fa-door-open", "#D9822B", "/enseignant/classes", "Enseignement", 0));
                apps.add(new App("Appel", "Présences, absences, retards", "fa-clipboard-check", "#0A6FC2", "/enseignant/appel", "Enseignement", duJour.size()));
                apps.add(new App("Notes", "Évaluations et saisie", "fa-pen-to-square", "#B42318", "/enseignant/notes", "Enseignement", aSaisir));
                apps.add(new App("Absences", "Suivi de mes classes", "fa-user-clock", "#7C5CD6", "/enseignant/absences", "Enseignement", 0));
                apps.add(new App("Emploi du temps", "Ma semaine de cours", "fa-calendar-week", "#0E7490", "/enseignant/emploi-du-temps", "Enseignement", 0));
                apps.add(new App("Banque", "Compte salaire", "fa-building-columns", "#1F8F5A", "/enseignant/banque", "Mon compte", 0));
                apps.add(new App("Mon profil", "Coordonnées et mot de passe", "fa-id-badge", "#5B6478", "/enseignant/profil", "Mon compte", 0));
                if (aSaisir > 0) {
                    validations.add(new Attente(aSaisir + " évaluation(s) à noter", "Saisir puis valider les notes", "/enseignant/notes", "fa-pen-to-square"));
                }
                model.addAttribute("hero", hero(duJour, true));
                sousTitre = duJour.isEmpty() ? "Pas de cours aujourd'hui" : duJour.size() + " cours aujourd'hui, le premier à "
                        + duJour.get(0).getHeureDebut().toString().substring(0, 5);
                var mesCours = liste(() -> coursService.getCoursByEnseignant(ens.getId()));
                List<Long> parJour = new ArrayList<>();
                for (var j : List.of(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.WEDNESDAY,
                        java.time.DayOfWeek.THURSDAY, java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY)) {
                    parJour.add(mesCours.stream().filter(c -> c.getJour() == j).mapToLong(c -> c.getDureeEnMinutes()).sum() / 60);
                }
                long minutes = mesCours.stream().mapToLong(CoursDTO::getDureeEnMinutes).sum();
                long suivis = compter(() -> ens.getClasses() == null ? 0L : ens.getClasses().stream()
                        .mapToLong(c -> eleveRepository.findAll().stream().filter(e -> e.getClasse() != null && e.getClasse().getId().equals(c.getId())).count()).sum());
                kpis.add(new Kpi("Cours aujourd'hui", String.valueOf(duJour.size()), mesCours.size() + " cours par semaine", "fa-calendar-day", "#0A6FC2", null, null));
                kpis.add(new Kpi("Heures par semaine", String.format(java.util.Locale.FRENCH, "%.1f h", minutes / 60.0), "Du lundi au samedi", "fa-clock", "#1F8F5A", parJour, null));
                kpis.add(new Kpi("Notes à saisir", String.valueOf(aSaisir), aSaisir == 0 ? "Rien en attente" : "Évaluations passées", "fa-pen-to-square", "#B42318", null, null));
                kpis.add(new Kpi(parametres.libelleEleve() + "s suivis", String.valueOf(suivis), (ens.getClasses() == null ? 0 : ens.getClasses().size()) + " classe(s)", "fa-users", "#7C5CD6", null, null));
                actions.add(new Action("Faire l'appel", "/enseignant/appel", "fa-clipboard-check", true));
                actions.add(new Action("Saisir des notes", "/enseignant/notes", "fa-pen-to-square", false));
                duJour.forEach(c -> taches.add(new Attente(
                        (c.getMatiere() != null ? c.getMatiere().getNom() : "Cours") + " · " + (c.getClasse() != null ? c.getClasse().getNom() : ""),
                        "Aujourd'hui à " + c.getHeureDebut().toString().substring(0, 5) + (c.getSalle() != null && !c.getSalle().isBlank() ? " · " + c.getSalle() : ""),
                        "/enseignant/appel", "fa-clock")));
            }
            case "ROLE_PARENT" -> {
                var parent = parentService.getParentByEmail(auth.getName());
                long aJustifier = compter(() -> parent.getEnfants() == null ? 0L : parent.getEnfants().stream()
                        .mapToLong(e -> absenceService.getAbsencesByEleve(e.getId()).stream()
                                .filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count()).sum());
                long rdvAttente = compter(() -> rendezVousService.getRendezVousByParent(parent.getId()).stream()
                        .filter(r -> r.getStatut() != null && r.getStatut().name().equals("PENDING")).count());
                apps.add(new App("Tableau de bord", "Vue d'ensemble", "fa-chart-pie", "#0B1F5C", "/parent/dashboard", "Suivi", 0));
                apps.add(new App("Mes enfants", "Notes, absences, emplois du temps", "fa-children", "#0A6FC2", "/parent/enfants", "Suivi", aJustifier));
                apps.add(new App("Cartes scolaires", "Cartes de mes enfants", "fa-id-card", "#C2410C", "/parent/cartes", "Suivi", 0));
                apps.add(new App("Rendez-vous", "Rencontrer un enseignant", "fa-calendar-check", "#1F8F5A", "/parent/rendez-vous", "Échanges", rdvAttente));
                apps.add(new App("Contacter", "Écrire aux enseignants", "fa-envelope", "#7C5CD6", "/parent/messages", "Échanges", 0));
                apps.add(new App("Banque", "Compte et frais d'inscription", "fa-building-columns", "#0E7490", "/parent/banque", "Paiements", 0));
                apps.add(new App("Mon profil", "Coordonnées et mot de passe", "fa-id-badge", "#5B6478", "/parent/profil", "Paiements", 0));
                int nbEnfants = parent.getEnfants() == null ? 0 : parent.getEnfants().size();
                sousTitre = nbEnfants == 0 ? "Aucun enfant rattaché pour l'instant" : nbEnfants + (nbEnfants > 1 ? " enfants suivis" : " enfant suivi");
                long evalsEnfants = compter(() -> parent.getEnfants() == null ? 0L : parent.getEnfants().stream()
                        .map(e -> eleveService.getEleveById(e.getId()))
                        .filter(e -> e.getClasse() != null)
                        .mapToLong(e -> evaluationService.getEvaluationsAVenirPourClasse(e.getClasse().getId()).size()).sum());
                kpis.add(new Kpi("Enfants", String.valueOf(nbEnfants), "Suivis dans l'établissement", "fa-children", "#0A6FC2", null, null));
                kpis.add(new Kpi("Absences à justifier", String.valueOf(aJustifier), aJustifier == 0 ? "Tout est en ordre" : "Motif à indiquer", "fa-user-clock", "#B42318", null, null));
                kpis.add(new Kpi("Évaluations à venir", String.valueOf(evalsEnfants), "Contrôles annoncés", "fa-clipboard-list", "#D9822B", null, null));
                kpis.add(new Kpi("Rendez-vous", String.valueOf(rdvAttente), "En attente de réponse", "fa-calendar-check", "#1F8F5A", null, null));
                actions.add(new Action("Mes enfants", "/parent/enfants", "fa-children", true));
                actions.add(new Action("Demander un rendez-vous", "/parent/rendez-vous", "fa-calendar-plus", false));
                if (aJustifier > 0) {
                    validations.add(new Attente(aJustifier + " absence(s) à justifier", "Indiquez le motif depuis la fiche de l'enfant", "/parent/enfants", "fa-user-clock"));
                }
                if (rdvAttente > 0) {
                    taches.add(new Attente(rdvAttente + " rendez-vous en attente", "Réponse de l'enseignant", "/parent/rendez-vous", "fa-calendar-check"));
                }
            }
            default -> {
                var eleve = eleveService.getEleveByEmail(auth.getName());
                var evals = liste(() -> eleve.getClasse() == null ? List.of() : evaluationService.getEvaluationsAVenirPourClasse(eleve.getClasse().getId()));
                long nonJustifiees = compter(() -> absenceService.getAbsencesByEleve(eleve.getId()).stream()
                        .filter(a -> a.getStatut() == AbsenceStatus.UNJUSTIFIED).count());
                apps.add(new App("Tableau de bord", "Ma semaine en un coup d'œil", "fa-chart-pie", "#0B1F5C", "/eleve/dashboard", "Scolarité", 0));
                apps.add(new App("Notes", "Bulletin par trimestre", "fa-star-half-stroke", "#1F8F5A", "/eleve/notes", "Scolarité", 0));
                apps.add(new App("Absences", "Absences et retards", "fa-user-clock", "#B42318", "/eleve/absences", "Scolarité", nonJustifiees));
                apps.add(new App("Emploi du temps", "Mes cours de la semaine", "fa-calendar-week", "#0E7490", "/eleve/emploi-du-temps", "Scolarité", evals.size()));
                apps.add(new App(parametres.libelleEleve().equals("Étudiant") ? "Ma carte d'étudiant" : "Ma carte scolaire", "À présenter à l'entrée", "fa-id-card", "#C2410C", "/eleve/carte", "Mon compte", 0));
                apps.add(new App("Banque", "Compte et bourses", "fa-building-columns", "#0A6FC2", "/eleve/banque", "Mon compte", 0));
                apps.add(new App("Mon profil", "Informations et mot de passe", "fa-id-badge", "#5B6478", "/eleve/profil", "Mon compte", 0));
                evals.stream().limit(5).forEach(ev -> taches.add(new Attente(
                        (ev.getMatiere() != null ? ev.getMatiere().getNom() + " · " : "") + ev.getTypeNote(),
                        ev.getDateEvaluation() != null ? "Le " + ev.getDateEvaluation().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.FRENCH)) : "",
                        "/eleve/dashboard", "fa-clipboard-list")));
                sousTitre = (eleve.getClasse() != null ? "Classe de " + eleve.getClasse().getNom() : "Classe non attribuée")
                        + (evals.isEmpty() ? "" : " · " + evals.size() + " évaluation(s) à venir");
                Double moyenne = null;
                try {
                    moyenne = noteService.calculerMoyenneTrimestrielle(eleve.getId(), mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.fromDate(LocalDate.now()));
                } catch (Exception ignore) {
                    // pas de note
                }
                long totalAbs = compter(() -> (long) absenceService.getAbsencesByEleve(eleve.getId()).size());
                var coursClasse = liste(() -> eleve.getClasse() == null ? List.<CoursDTO>of() : coursService.getCoursByClasse(eleve.getClasse().getId()));
                model.addAttribute("hero", hero(coursClasse.stream()
                        .filter(c -> c.getJour() == LocalDate.now().getDayOfWeek() && c.getHeureDebut() != null)
                        .sorted(Comparator.comparing(CoursDTO::getHeureDebut)).toList(), false));
                List<Long> parJour = new ArrayList<>();
                for (var j : List.of(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY, java.time.DayOfWeek.WEDNESDAY,
                        java.time.DayOfWeek.THURSDAY, java.time.DayOfWeek.FRIDAY, java.time.DayOfWeek.SATURDAY)) {
                    parJour.add(coursClasse.stream().filter(c -> c.getJour() == j).count());
                }
                boolean aDesNotes = moyenne != null && moyenne > 0;
                kpis.add(new Kpi("Moyenne du trimestre", aDesNotes ? String.format(java.util.Locale.FRENCH, "%.2f", moyenne) : "—",
                        aDesNotes ? "sur 20" : "Pas encore de note", "fa-star-half-stroke", "#1F8F5A", null,
                        aDesNotes ? (int) Math.round(moyenne * 5) : null));
                kpis.add(new Kpi("Évaluations à venir", String.valueOf(evals.size()), "Annoncées par vos enseignants", "fa-clipboard-list", "#D9822B", null, null));
                kpis.add(new Kpi("Cours par semaine", String.valueOf(coursClasse.size()), "Du lundi au samedi", "fa-calendar-week", "#0A6FC2", parJour, null));
                kpis.add(new Kpi("Absences", String.valueOf(totalAbs), nonJustifiees + " non justifiée(s)", "fa-user-clock", "#B42318", null, null));
                actions.add(new Action("Mes notes", "/eleve/notes", "fa-star-half-stroke", true));
                actions.add(new Action("Emploi du temps", "/eleve/emploi-du-temps", "fa-calendar-week", false));
                if (nonJustifiees > 0) {
                    validations.add(new Attente(nonJustifiees + " absence(s) non justifiée(s)", "À régulariser auprès de l'établissement", "/eleve/absences", "fa-user-clock"));
                }
            }
        }
        anneeScolaire(model);
        model.addAttribute("actions", actions);
        model.addAttribute("kpis", kpis);
        model.addAttribute("sousTitre", sousTitre);
        model.addAttribute("apps", apps);
        model.addAttribute("categories", apps.stream().map(App::categorie).distinct().toList());
        model.addAttribute("validations", validations);
        model.addAttribute("taches", taches);
        model.addAttribute("espace", switch (role) {
            case "ROLE_ADMIN" -> "dirigeant";
            case "ROLE_TEACHER" -> "enseignant";
            case "ROLE_PARENT" -> "parent";
            default -> "eleve";
        });
        return "accueil";
    }

    /** Repère dans l'année scolaire : trimestre en cours, semaine, jours restants, positions sur la frise. */
    public record Segment(String libelle, double debut, double largeur, boolean courant) {}

    private void anneeScolaire(Model model) {
        LocalDate auj = LocalDate.now();
        int rentree = mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.anneeScolaire(auj);
        LocalDate debut = LocalDate.of(rentree, 9, 1), fin = LocalDate.of(rentree + 1, 6, 30);
        double total = java.time.temporal.ChronoUnit.DAYS.between(debut, fin);
        var courant = mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.fromDate(auj);
        List<Segment> segments = new ArrayList<>();
        String[] noms = {"1er trimestre", "2e trimestre", "3e trimestre"};
        int i = 0;
        for (var t : mon_etab.ci.projet_mon_etab_v11.enums.Trimestre.values()) {
            var per = t.periode(rentree);
            double d = java.time.temporal.ChronoUnit.DAYS.between(debut, per[0]) * 100 / total;
            double l = (java.time.temporal.ChronoUnit.DAYS.between(per[0], per[1]) + 1) * 100 / total;
            segments.add(new Segment(noms[i++], d, l, t == courant));
        }
        double pos = Math.max(0, Math.min(100, java.time.temporal.ChronoUnit.DAYS.between(debut, auj) * 100 / total));
        LocalDate finTrimestre = courant.periode(rentree)[1];
        long semaine = Math.max(1, java.time.temporal.ChronoUnit.WEEKS.between(debut, auj) + 1);
        long semaines = java.time.temporal.ChronoUnit.WEEKS.between(debut, fin) + 1;
        model.addAttribute("frise", segments);
        model.addAttribute("frisePosition", pos);
        model.addAttribute("trimestreCourant", noms[courant.ordinal()]);
        model.addAttribute("semaine", Math.min(semaine, semaines));
        model.addAttribute("semaines", semaines);
        model.addAttribute("joursFinTrimestre", Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(auj, finTrimestre)));
        model.addAttribute("enVacances", auj.isAfter(fin) || auj.isBefore(debut));
        model.addAttribute("anneeLibelle", rentree + "-" + (rentree + 1));
    }

    /** Avancement de la mise en service (bandeau « Configuration de l'établissement »). */
    private void configuration(Model model) {
        List<String[]> etapes = new ArrayList<>();
        etapes.add(new String[]{"Établissement", parametres.identiteRenseignee() ? "1" : "0", "/dirigeant/parametres"});
        if (parametres.filieresObligatoires()) {
            etapes.add(new String[]{"Filières", filiereRepository.count() > 0 ? "1" : "0", "/dirigeant/filieres/nouvelle"});
        }
        etapes.add(new String[]{"Classes", classeRepository.count() > 0 ? "1" : "0", "/dirigeant/classes/nouvelle"});
        etapes.add(new String[]{"Matières", matiereRepository.count() > 0 ? "1" : "0", "/dirigeant/matieres/nouvelle"});
        etapes.add(new String[]{"Enseignants", enseignantRepository.count() > 0 ? "1" : "0", "/dirigeant/enseignants/nouveau"});
        etapes.add(new String[]{parametres.libelleEleve() + "s", eleveRepository.count() > 0 ? "1" : "0", "/dirigeant/eleves/nouveau"});
        etapes.add(new String[]{"Cours", coursRepository.count() > 0 ? "1" : "0", "/dirigeant/cours/nouveau"});
        long faites = etapes.stream().filter(e -> e[1].equals("1")).count();
        var suivante = etapes.stream().filter(e -> e[1].equals("0")).findFirst().orElse(null);
        model.addAttribute("configEtapes", etapes);
        model.addAttribute("configTotal", etapes.size());
        model.addAttribute("configFaites", faites);
        model.addAttribute("configSuivante", suivante == null ? null : suivante[0]);
        model.addAttribute("configLien", suivante == null ? null : suivante[2]);
    }

    /** Cours en cours, sinon prochain cours de la journée ; null s'il n'y en a plus. */
    static Hero hero(List<CoursDTO> duJour, boolean pourEnseignant) {
        java.time.LocalTime maintenant = java.time.LocalTime.now();
        for (CoursDTO c : duJour) {
            java.time.LocalTime fin = c.getHeureDebut().plusMinutes(c.getDureeEnMinutes());
            if (maintenant.isBefore(fin)) {
                boolean enCours = !maintenant.isBefore(c.getHeureDebut());
                String etat = enCours ? "En cours · se termine à " + hhmm(fin)
                        : "Prochain cours à " + hhmm(c.getHeureDebut());
                String titre = (c.getMatiere() != null ? c.getMatiere().getNom() : "Cours")
                        + (pourEnseignant && c.getClasse() != null ? " · " + c.getClasse().getNom() : "");
                List<String> det = new ArrayList<>();
                det.add(hhmm(c.getHeureDebut()) + "–" + hhmm(fin));
                if (c.getSalle() != null && !c.getSalle().isBlank()) det.add("Salle " + c.getSalle());
                if (!pourEnseignant && c.getEnseignant() != null) det.add(c.getEnseignant().getPrenom() + " " + c.getEnseignant().getNom());
                return new Hero(etat, titre, String.join(" · ", det), c.getId(), enCours);
            }
        }
        return null;
    }

    private static String hhmm(java.time.LocalTime t) {
        return t.toString().substring(0, 5);
    }

    private static String pluriel(long n, String mot) {
        return n + " " + mot + (n > 1 ? "s" : "");
    }

    private static long compter(Supplier<Long> s) {
        try {
            return s.get();
        } catch (Exception e) {
            return 0;
        }
    }

    private static <T> List<T> liste(Supplier<List<T>> s) {
        try {
            return s.get();
        } catch (Exception e) {
            return List.of();
        }
    }
}
