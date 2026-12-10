package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.CoursDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.HeureVacation;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/**
 * Éléments en attente (validations, tâches) et applications de chaque rôle, avec le nombre de tâches par module.
 * Sert la page d'accueil connectée et les pastilles du menu latéral (mises en cache une minute par utilisateur).
 */
@Service
@RequiredArgsConstructor
public class EspaceService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ParametresService parametres;
    private final AlertRepository alertRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EnseignantRepository enseignantRepository;
    private final EleveRepository eleveRepository;
    private final CoursRepository coursRepository;
    private final FiliereRepository filiereRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final HeureVacationRepository vacationRepository;
    private final EnseignantService enseignantService;
    private final CoursService coursService;
    private final EvaluationService evaluationService;
    private final ParentService parentService;
    private final AbsenceService absenceService;
    private final RendezVousService rendezVousService;
    private final EleveService eleveService;
    private final VieScolaireService vieScolaire;
    private final ScolariteService scolarite;
    private final NotificationService notifications;
    private final Montants montants;

    /** Une application de la grille ; badge = nombre de tâches qui la concernent. */
    public record App(String titre, String description, String icone, String categorie, String couleur, String lien, long badge) {}

    /** Filtre de catégorie. */
    public record Categorie(String nom, String couleur, long nombre) {}

    /** Élément en attente ; « valider »/« rejeter » : actions directes (POST), sinon simple lien. */
    public record Tache(String titre, String detail, String lien, LocalDate echeance, String valider, String rejeter) {
        public boolean enRetard() {
            return echeance != null && echeance.isBefore(LocalDate.now());
        }

        public String etiquette() {
            if (echeance == null) return null;
            if (enRetard()) return "En retard";
            if (echeance.equals(LocalDate.now())) return "Aujourd'hui";
            if (echeance.equals(LocalDate.now().plusDays(1))) return "Demain";
            return echeance.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH));
        }
    }

    /** Applications et éléments en attente en cours de construction. */
    private static final class Accueil {
        final List<App> apps = new ArrayList<>();
        final List<Tache> validations = new ArrayList<>();
        final List<Tache> taches = new ArrayList<>();
        final Map<String, String> couleurs = new LinkedHashMap<>();

        void categorie(String nom, String couleur) {
            couleurs.put(nom, couleur);
        }

        void app(String categorie, String titre, String description, String icone, String lien, long badge) {
            apps.add(new App(titre, description, icone, categorie, couleurs.getOrDefault(categorie, "#5B6478"), lien, badge));
        }
    }

    /** Résultat pour un utilisateur. */
    public record Espace(List<App> apps, List<Tache> validations, List<Tache> taches, String titreValidations, String titreTaches,
                         String espace, boolean admin) {
        /** Nombre de tâches par lien de module (pastilles du menu). */
        public Map<String, Long> badges() {
            Map<String, Long> m = new HashMap<>();
            apps.forEach(x -> { if (x.badge() > 0) m.merge(x.lien(), x.badge(), Long::sum); });
            return m;
        }
    }

    private final Map<String, Object[]> cache = new java.util.concurrent.ConcurrentHashMap<>();

    /** Pastilles du menu, recalculées au plus une fois par minute et par utilisateur. */
    public Map<String, Long> badges(Authentication auth) {
        Object[] c = cache.get(auth.getName());
        if (c != null && System.currentTimeMillis() - (long) c[0] < 60_000) {
            @SuppressWarnings("unchecked") Map<String, Long> m = (Map<String, Long>) c[1];
            return m;
        }
        return construire(auth).badges();
    }

    public Espace construire(Authentication auth) {
        String role = auth.getAuthorities().stream().map(a -> a.getAuthority()).filter(a -> a.startsWith("ROLE_")).findFirst().orElse("");
        Set<String> droits = new HashSet<>();
        auth.getAuthorities().forEach(a -> droits.add(a.getAuthority()));
        Long moiId = utilisateurRepository.findByEmail(auth.getName()).map(u -> u.getId()).orElse(null);
        long nonLues = moiId == null ? 0 : compter(() -> notifications.nonLues(moiId));

        Accueil a = new Accueil();
        String titreValidations = "Validations en attente", titreTaches = "Tâches en attente";
        try {
            switch (role) {
                case "ROLE_ADMIN", "ROLE_STAFF" -> direction(a, role.equals("ROLE_ADMIN"), droits, nonLues);
                case "ROLE_TEACHER" -> enseignant(a, auth.getName(), nonLues);
                case "ROLE_PARENT" -> {
                    parent(a, auth.getName(), nonLues);
                    titreValidations = "À régulariser";
                    titreTaches = "À venir";
                }
                default -> {
                    eleve(a, auth.getName(), nonLues);
                    titreValidations = "À régulariser";
                    titreTaches = "À faire";
                }
            }
        } catch (RuntimeException e) {
            // compte sans fiche liée : rien en attente
        }
        Comparator<Tache> parEcheance = Comparator.comparing(Tache::echeance, Comparator.nullsLast(Comparator.naturalOrder()));
        a.validations.sort(parEcheance);
        a.taches.sort(parEcheance);
        Espace r = new Espace(a.apps, a.validations, a.taches, titreValidations, titreTaches, switch (role) {
            case "ROLE_ADMIN", "ROLE_STAFF" -> "dirigeant";
            case "ROLE_TEACHER" -> "enseignant";
            case "ROLE_PARENT" -> "parent";
            default -> "eleve";
        }, role.equals("ROLE_ADMIN"));
        cache.put(auth.getName(), new Object[]{System.currentTimeMillis(), r.badges()});
        return r;
    }

    // ── Direction et personnel administratif ──────────────────────────────────────────────────

    private void direction(Accueil a, boolean admin, Set<String> droits, long nonLues) {
        java.util.function.Predicate<ModuleAcces> ouvert = m -> admin || droits.contains(m.autorite());
        String eleves = parametres.libelleEleve() + "s";
        a.categorie("Pilotage", "#0B1F5C");
        a.categorie("Scolarité", "#0A6FC2");
        a.categorie("Évaluation", "#7C5CD6");
        a.categorie("Vie scolaire", "#C2410C");
        a.categorie("Finances", "#0B7A5C");
        a.categorie("Personnel", "#0E7490");
        a.categorie("Administration", "#5B6478");

        long sansClasse = 0, inscriptions = 0, incidents = 0, vacations = 0, retards = 0;

        if (ouvert.test(ModuleAcces.ELEVES)) {
            var alertes = liste(() -> alertRepository.findByTypeAndStatus(AlertType.TUITION_PAYMENT, AlertStatus.PENDING));
            inscriptions = alertes.size();
            for (var al : alertes) {
                String nom = al.getStudentId() == null ? "" : eleveRepository.findById(al.getStudentId())
                        .map(e -> e.getPrenom() + " " + e.getNom()).orElse("");
                LocalDate le = al.getCreatedAt() != null ? al.getCreatedAt().toLocalDate() : null;
                a.validations.add(new Tache("Paiement d'inscription" + (nom.isEmpty() ? "" : " · " + nom),
                        (al.getAmount() != null ? montants.f(Math.round(al.getAmount())) : "Montant inconnu")
                                + (al.getTransactionId() != null ? " · transaction " + al.getTransactionId() : "")
                                + (le != null ? " · reçu le " + le.format(JOUR) : ""),
                        "/dirigeant/inscriptions", null,
                        "/dirigeant/inscriptions/" + al.getId() + "/confirmer", "/dirigeant/inscriptions/" + al.getId() + "/rejeter"));
            }
            sansClasse = compter(() -> eleveRepository.findAll().stream().filter(e -> e.getClasse() == null).count());
            if (sansClasse > 0) {
                a.taches.add(new Tache(sansClasse + " " + eleves.toLowerCase() + " sans classe", "À affecter à une classe", "/dirigeant/eleves", null, null, null));
            }
        }
        if (ouvert.test(ModuleAcces.VIE_SCOLAIRE)) {
            var aTraiter = liste(vieScolaire::aTraiter);
            incidents = aTraiter.size();
            for (var i : aTraiter) {
                a.validations.add(new Tache("Incident · " + i.getNature().getLibelle() + " · " + i.getEleve().getPrenom() + " " + i.getEleve().getNom(),
                        "Signalé le " + i.getDate().format(JOUR) + (i.getSignalePar() != null ? " par " + i.getSignalePar().getPrenom() + " " + i.getSignalePar().getNom() : "")
                                + " · sanction à décider",
                        "/dirigeant/discipline", i.getDate().plusDays(7), null, null));
            }
        }
        if (ouvert.test(ModuleAcces.PERSONNEL)) {
            Map<Long, List<HeureVacation>> parEns = new LinkedHashMap<>();
            liste(() -> vacationRepository.findByStatutOrderByDateAsc(StatutVacation.A_VALIDER))
                    .forEach(h -> parEns.computeIfAbsent(h.getEnseignant().getId(), k -> new ArrayList<>()).add(h));
            for (var hs : parEns.values()) {
                var e = hs.get(0).getEnseignant();
                int minutes = hs.stream().mapToInt(HeureVacation::getMinutes).sum();
                YearMonth mois = YearMonth.from(hs.get(0).getDate());
                a.validations.add(new Tache("Vacations · " + e.getPrenom() + " " + e.getNom(),
                        hs.size() + " séance(s), " + (minutes / 60) + " h" + (minutes % 60 > 0 ? " " + minutes % 60 : "") + " à valider depuis " + VacationService.libelleMois(mois),
                        "/dirigeant/vacations/" + e.getId() + "?mois=" + mois, mois.atEndOfMonth().plusDays(5), null, null));
                vacations += hs.size();
            }
        }
        if (ouvert.test(ModuleAcces.FINANCES)) {
            var enRetard = liste(() -> scolarite.situationsInscrits(null).stream().filter(s -> s.enRetard() > 0).toList());
            retards = enRetard.size();
            for (var s : enRetard) {
                var ech = s.echeances().stream().filter(ScolariteService.Echeance::enRetard)
                        .min(Comparator.comparing(ScolariteService.Echeance::dateLimite)).orElse(null);
                a.taches.add(new Tache("Relancer la famille de " + s.prenom() + " " + s.nom(),
                        s.classe() + " · " + montants.f(s.enRetard()) + " en retard" + (ech != null ? " · " + ech.frais() + ", " + ech.tranche() : ""),
                        "/dirigeant/scolarite/eleves/" + s.eleveId(), ech != null ? ech.dateLimite() : null, null, null));
            }
        }

        if (ouvert.test(ModuleAcces.PILOTAGE)) {
            a.app("Pilotage", "Tableau de bord", "Les chiffres clés en un coup d'œil", "fa-chart-pie", "/dirigeant/dashboard", 0);
            a.app("Pilotage", "Statistiques", "Effectifs, cours, absences", "fa-chart-column", "/dirigeant/statistiques", 0);
        }
        if (ouvert.test(ModuleAcces.ELEVES)) {
            a.app("Scolarité", eleves, "Inscriptions et fiches", "fa-user-graduate", "/dirigeant/eleves", sansClasse);
            a.app("Scolarité", "Parents", "Comptes famille", "fa-people-roof", "/dirigeant/parents", 0);
        }
        if (ouvert.test(ModuleAcces.PEDAGOGIE)) {
            if (parametres.filieresObligatoires() || compter(filiereRepository::count) > 0) {
                a.app("Scolarité", "Filières", "Formations, facultés et cycles", "fa-sitemap", "/dirigeant/filieres", 0);
            }
            a.app("Scolarité", "Classes", "Niveaux, divisions et effectifs", "fa-door-open", "/dirigeant/classes", 0);
            a.app("Scolarité", "Matières", "Disciplines et coefficients", "fa-layer-group", "/dirigeant/matieres", 0);
            a.app("Scolarité", "Cours", "Planification hebdomadaire", "fa-book-open", "/dirigeant/cours", 0);
            a.app("Scolarité", "Emplois du temps", "Calendrier par classe", "fa-calendar-week", "/dirigeant/cours/emploi-du-temps", 0);
            a.app("Scolarité", "Années scolaires", "Périodes, verrouillage, passage", "fa-calendar-days", "/dirigeant/annees", 0);
            a.app("Évaluation", "Bulletins", "Bulletins et relevés en PDF", "fa-file-lines", "/dirigeant/bulletins", 0);
            a.app("Évaluation", "Conseils de classe", "Distinctions et appréciations", "fa-users-rectangle", "/dirigeant/conseil", 0);
            a.app("Évaluation", "Barème et notation", "Échelle, mentions, crédits", "fa-ruler", "/dirigeant/bareme", 0);
        }
        if (ouvert.test(ModuleAcces.ELEVES)) {
            a.app("Scolarité", "Cartes scolaires", "Impression par classe ou par fiche", "fa-id-card", "/dirigeant/classes", 0);
        }
        if (ouvert.test(ModuleAcces.VIE_SCOLAIRE)) {
            a.app("Vie scolaire", "Discipline", "Incidents et sanctions", "fa-scale-balanced", "/dirigeant/discipline", incidents);
            a.app("Vie scolaire", "Cahiers de textes", "Séances et devoirs par classe", "fa-book", "/dirigeant/cahier", 0);
        }
        if (ouvert.test(ModuleAcces.ELEVES)) {
            a.app("Finances", "Inscriptions", "Paiements en ligne à valider", "fa-file-signature", "/dirigeant/inscriptions", inscriptions);
        }
        if (ouvert.test(ModuleAcces.FINANCES)) {
            a.app("Finances", "Scolarité et caisse", "Frais, encaissements, relances", "fa-coins", "/dirigeant/scolarite", retards);
            a.app("Finances", "Banque", "Salaires, bourses, virements", "fa-building-columns", "/dirigeant/banque", 0);
        }
        if (ouvert.test(ModuleAcces.PERSONNEL)) {
            a.app("Personnel", "Enseignants", "Équipe pédagogique", "fa-chalkboard-user", "/dirigeant/enseignants", 0);
            a.app("Personnel", "Vacations", "Heures des vacataires et paie", "fa-business-time", "/dirigeant/vacations", vacations);
        }
        if (admin) {
            a.app("Personnel", "Personnel et accès", "Comptes et droits de l'administration", "fa-id-badge", "/dirigeant/personnel", 0);
            a.app("Administration", "Paramètres", "Établissement, année, banque", "fa-gear", "/dirigeant/parametres", 0);
        }
        a.app("Administration", "Mon profil", "Coordonnées et mot de passe", "fa-user-gear", "/dirigeant/profil", 0);
    }

    // ── Enseignant ───────────────────────────────────────────────────────────────────────────

    private void enseignant(Accueil a, String email, long nonLues) {
        var ens = enseignantService.getEnseignantByEmail(email);
        a.categorie("Pilotage", "#0B1F5C");
        a.categorie("Enseignement", "#0A6FC2");
        a.categorie("Vie scolaire", "#C2410C");
        a.categorie("Mon compte", "#0B7A5C");

        var aSaisir = liste(() -> evaluationService.getEvaluationsASaisirAvecFiltres(ens.getId(), null, null, null));
        for (var ev : aSaisir) {
            a.validations.add(new Tache("Notes à saisir · " + (ev.getMatiere() != null ? ev.getMatiere().getNom() : ev.getTypeNote())
                    + (ev.getClasse() != null ? " · " + ev.getClasse().getNom() : ""),
                    ev.getTypeNote() + (ev.getDateEvaluation() != null ? " du " + ev.getDateEvaluation().format(JOUR) : "")
                            + (ev.getNbNotesASaisir() > 0 ? " · " + ev.getNbNotesASaisir() + " note(s) manquante(s)" : ""),
                    "/enseignant/notes", ev.getDateEvaluation() != null ? ev.getDateEvaluation().plusDays(7) : null, null, null));
        }
        List<CoursDTO> duJour = liste(() -> coursService.getCoursByEnseignant(ens.getId()).stream()
                .filter(c -> c.getJour() == LocalDate.now().getDayOfWeek() && c.getHeureDebut() != null)
                .sorted(Comparator.comparing(CoursDTO::getHeureDebut)).toList());
        duJour.forEach(c -> a.taches.add(new Tache("Appel · " + (c.getMatiere() != null ? c.getMatiere().getNom() : "Cours")
                + (c.getClasse() != null ? " · " + c.getClasse().getNom() : ""),
                "Aujourd'hui à " + c.getHeureDebut().toString().substring(0, 5) + (c.getSalle() != null && !c.getSalle().isBlank() ? " · salle " + c.getSalle() : ""),
                "/enseignant/appel", LocalDate.now(), null, null)));
        boolean vacataire = enseignantRepository.findById(ens.getId()).map(e -> e.isVacataireActif()).orElse(false);

        a.app("Pilotage", "Tableau de bord", "Ma journée en un coup d'œil", "fa-chart-pie", "/enseignant/dashboard", 0);
        a.app("Enseignement", "Faire l'appel", "Présences, absences, retards", "fa-clipboard-check", "/enseignant/appel", duJour.size());
        a.app("Enseignement", "Notes et évaluations", "Évaluations et saisie des notes", "fa-pen-to-square", "/enseignant/notes", aSaisir.size());
        a.app("Enseignement", "Absences", "Suivi de mes classes", "fa-user-clock", "/enseignant/absences", 0);
        a.app("Enseignement", "Cahier de textes", "Séances et devoirs donnés", "fa-book", "/enseignant/cahier", 0);
        a.app("Enseignement", "Emploi du temps", "Ma semaine de cours", "fa-calendar-week", "/enseignant/emploi-du-temps", 0);
        a.app("Enseignement", "Mes classes", "Listes et coordonnées", "fa-door-open", "/enseignant/classes", 0);
        a.app("Vie scolaire", "Discipline", "Signaler un incident", "fa-scale-balanced", "/enseignant/discipline", 0);
        if (vacataire) {
            a.app("Mon compte", "Mes vacations", "Heures effectuées et paiements", "fa-business-time", "/enseignant/vacations", 0);
        }
        a.app("Mon compte", "Banque", "Compte salaire", "fa-building-columns", "/enseignant/banque", 0);
        a.app("Mon compte", "Mon profil", "Coordonnées et mot de passe", "fa-user-gear", "/enseignant/profil", 0);
    }

    // ── Parent ───────────────────────────────────────────────────────────────────────────────

    private void parent(Accueil a, String email, long nonLues) {
        var parent = parentService.getParentByEmail(email);
        a.categorie("Suivi", "#0A6FC2");
        a.categorie("Échanges", "#7C5CD6");
        a.categorie("Paiements", "#0B7A5C");
        a.categorie("Mon compte", "#5B6478");
        var enfants = parent.getEnfants() == null ? List.<mon_etab.ci.projet_mon_etab_v11.dto.EleveDTO>of() : parent.getEnfants();

        long absences = 0, devoirs = 0, frais = 0;
        for (var enf : enfants) {
            String prenom = enf.getPrenom();
            var abs = liste(() -> absenceService.getAbsencesByEleve(enf.getId()).stream().filter(x -> x.getStatut() == AbsenceStatus.UNJUSTIFIED).toList());
            absences += abs.size();
            for (var x : abs) {
                a.validations.add(new Tache("Absence à justifier · " + prenom, (x.getDate() != null ? "Le " + x.getDate().format(JOUR) : "")
                        + (x.getCours() != null && x.getCours().getMatiere() != null ? " · " + x.getCours().getMatiere().getNom() : ""),
                        "/parent/enfants", x.getDate() != null ? x.getDate().plusDays(3) : null, null, null));
            }
            var sit = nul(() -> scolarite.situation(enf.getId()));
            if (sit != null) {
                for (var e : sit.echeances()) {
                    if (e.reste() <= 0) continue;
                    if (e.enRetard()) {
                        frais++;
                        a.validations.add(new Tache("Frais en retard · " + prenom, e.frais() + ", " + e.tranche() + " · reste " + montants.f(e.reste()),
                                "/parent/scolarite", e.dateLimite(), null, null));
                    } else if (e.dateLimite() != null && !e.dateLimite().isAfter(LocalDate.now().plusDays(30))) {
                        a.taches.add(new Tache("Échéance · " + prenom, e.frais() + ", " + e.tranche() + " · " + montants.f(e.reste()),
                                "/parent/scolarite", e.dateLimite(), null, null));
                    }
                }
            }
            var classeId = nul(() -> eleveService.getEleveById(enf.getId()).getClasse().getId());
            if (classeId != null) {
                var aFaire = liste(() -> vieScolaire.aFaire(classeId));
                devoirs += aFaire.size();
                aFaire.forEach(s -> a.taches.add(new Tache("Devoir · " + s.getMatiere().getNom() + " · " + prenom, court(s.getTravail()),
                        "/parent/vie-scolaire", s.getPourLe(), null, null)));
                liste(() -> evaluationService.getEvaluationsAVenirPourClasse(classeId)).forEach(ev -> a.taches.add(new Tache(
                        "Évaluation · " + (ev.getMatiere() != null ? ev.getMatiere().getNom() : ev.getTypeNote()) + " · " + prenom,
                        ev.getTypeNote() + (ev.getDescription() != null && !ev.getDescription().isBlank() ? " · " + court(ev.getDescription()) : ""),
                        "/parent/enfants", ev.getDateEvaluation(), null, null)));
            }
        }
        var rdv = liste(() -> rendezVousService.getRendezVousByParent(parent.getId()).stream()
                .filter(r -> r.getStatut() != null && r.getStatut().name().equals("PENDING")).toList());
        rdv.forEach(r -> a.taches.add(new Tache("Rendez-vous en attente" + (r.getEnseignant() != null ? " · " + r.getEnseignant().getPrenom() + " " + r.getEnseignant().getNom() : ""),
                "Réponse de l'enseignant attendue" + (r.getMotif() != null ? " · " + court(r.getMotif()) : ""),
                "/parent/rendez-vous", r.getDateHeure() != null ? r.getDateHeure().toLocalDate() : null, null, null)));

        a.app("Suivi", "Tableau de bord", "Vue d'ensemble", "fa-chart-pie", "/parent/dashboard", 0);
        a.app("Suivi", "Mes enfants", "Notes, absences, emplois du temps", "fa-children", "/parent/enfants", absences);
        a.app("Suivi", "Devoirs et vie scolaire", "Cahier de textes et discipline", "fa-book", "/parent/vie-scolaire", devoirs);
        a.app("Suivi", "Cartes scolaires", "Cartes de mes enfants", "fa-id-card", "/parent/cartes", 0);
        a.app("Échanges", "Rendez-vous", "Rencontrer un enseignant", "fa-calendar-check", "/parent/rendez-vous", rdv.size());
        a.app("Échanges", "Contacter", "Écrire aux enseignants", "fa-envelope", "/parent/messages", 0);
        a.app("Paiements", "Frais de scolarité", "Échéances, paiements et reçus", "fa-coins", "/parent/scolarite", frais);
        a.app("Paiements", "Banque", "Compte et frais d'inscription", "fa-building-columns", "/parent/banque", 0);
        a.app("Mon compte", "Mon profil", "Coordonnées et mot de passe", "fa-user-gear", "/parent/profil", 0);
    }

    // ── Élève ────────────────────────────────────────────────────────────────────────────────

    private void eleve(Accueil a, String email, long nonLues) {
        var eleve = eleveService.getEleveByEmail(email);
        a.categorie("Scolarité", "#0A6FC2");
        a.categorie("Vie scolaire", "#C2410C");
        a.categorie("Mon compte", "#5B6478");
        Long classeId = eleve.getClasse() != null ? eleve.getClasse().getId() : null;

        var abs = liste(() -> absenceService.getAbsencesByEleve(eleve.getId()).stream().filter(x -> x.getStatut() == AbsenceStatus.UNJUSTIFIED).toList());
        abs.forEach(x -> a.validations.add(new Tache("Absence non justifiée", (x.getDate() != null ? "Le " + x.getDate().format(JOUR) : "")
                + (x.getCours() != null && x.getCours().getMatiere() != null ? " · " + x.getCours().getMatiere().getNom() : "") + " · à régulariser",
                "/eleve/absences", x.getDate() != null ? x.getDate().plusDays(3) : null, null, null)));
        var evals = classeId == null ? List.<mon_etab.ci.projet_mon_etab_v11.dto.EvaluationDTO>of() : liste(() -> evaluationService.getEvaluationsAVenirPourClasse(classeId));
        evals.forEach(ev -> a.taches.add(new Tache("Évaluation · " + (ev.getMatiere() != null ? ev.getMatiere().getNom() : ev.getTypeNote()),
                ev.getTypeNote() + (ev.getDescription() != null && !ev.getDescription().isBlank() ? " · " + court(ev.getDescription()) : ""),
                "/eleve/emploi-du-temps", ev.getDateEvaluation(), null, null)));
        var devoirs = classeId == null ? List.<mon_etab.ci.projet_mon_etab_v11.entity.SeanceCahier>of() : liste(() -> vieScolaire.aFaire(classeId));
        devoirs.forEach(s -> a.taches.add(new Tache("Devoir · " + s.getMatiere().getNom(), court(s.getTravail()), "/eleve/vie-scolaire", s.getPourLe(), null, null)));

        a.app("Scolarité", "Tableau de bord", "Ma semaine en un coup d'œil", "fa-chart-pie", "/eleve/dashboard", 0);
        a.app("Scolarité", "Mes notes", "Bulletin par période", "fa-star-half-stroke", "/eleve/notes", 0);
        a.app("Scolarité", "Emploi du temps", "Cours et évaluations de la semaine", "fa-calendar-week", "/eleve/emploi-du-temps", evals.size());
        a.app("Vie scolaire", "Devoirs et vie scolaire", "Travail à faire et discipline", "fa-book", "/eleve/vie-scolaire", devoirs.size());
        a.app("Vie scolaire", "Absences", "Absences et retards", "fa-user-clock", "/eleve/absences", abs.size());
        a.app("Mon compte", parametres.libelleEleve().equals("Étudiant") ? "Ma carte d'étudiant" : "Ma carte scolaire", "À présenter à l'entrée", "fa-id-card", "/eleve/carte", 0);
        a.app("Mon compte", "Banque", "Compte et bourses", "fa-building-columns", "/eleve/banque", 0);
        a.app("Mon compte", "Mon profil", "Informations et mot de passe", "fa-user-gear", "/eleve/profil", 0);
    }

    /** Bandeau « cours en cours / prochain cours » (tableaux de bord enseignant et élève). */
    public record Hero(String etat, String titre, String detail, Long coursId, boolean enCours) {}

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

    // ── Outils ───────────────────────────────────────────────────────────────────────────────

    private static String court(String s) {
        if (s == null) return "";
        String t = s.strip().replaceAll("\\s+", " ");
        return t.length() > 90 ? t.substring(0, 89) + "…" : t;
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
            List<T> r = s.get();
            return r == null ? List.of() : r;
        } catch (Exception e) {
            return List.of();
        }
    }

    private static <T> T nul(Supplier<T> s) {
        try {
            return s.get();
        } catch (Exception e) {
            return null;
        }
    }
}
