package mon_etab.ci.projet_mon_etab_v11.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import mon_etab.ci.projet_mon_etab_v11.entity.JournalAction;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.AdministrateurPlateformeRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Pilotage du back-office : tableau de bord (revenus, échéances, activité), journal de la plateforme et
 * administrateurs de la plateforme. Le journal ne montre que les actions de la plateforme (établissement 0) :
 * celui de chaque établissement, qui peut nommer des élèves, reste réservé à sa direction.
 */
@Service
@RequiredArgsConstructor
public class PilotagePlateformeService {

    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_LIGNES = 500;

    private final ExecutionEtablissement execution;
    private final FacturationService facturation;
    private final AdministrateurPlateformeRepository administrateurs;
    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder passwordEncoder;
    private final JournalService journal;

    @PersistenceContext
    private EntityManager em;

    public record Mois(String mois, long facture, long encaisse) {}

    public record Echeance(Long id, String numero, Long etablissementId, String etablissement, long reste, LocalDate echeance,
                           long jours, String statut) {}

    public record Evenement(LocalDateTime quand, String auteur, String action, String detail, String icone) {}

    public record Tableau(long revenuMensuel, long factureMois, long encaisseMois, long encaisseMoisPrecedent,
                          long recouvrement, List<Mois> revenus, List<Echeance> echeances, List<Evenement> activite) {}

    public record LigneJournal(LocalDateTime quand, String auteur, String nomAuteur, String domaine, String icone,
                               String action, String detail, String ip) {}

    public record Journal(long total, List<LigneJournal> lignes, Map<String, Long> echecs24h) {}

    public record Administrateur(Long id, String nom, String email, boolean moi, LocalDateTime derniereConnexion) {}

    // ── Tableau de bord ───────────────────────────────────────────────────────────────────────

    public Tableau tableau() {
        List<FacturationService.FactureVue> toutes = facturation.factures(null);
        LocalDate aujourdhui = LocalDate.now();
        YearMonth courant = YearMonth.from(aujourdhui);
        YearMonth premier = courant.minusMonths(11);

        // Revenus des 12 derniers mois : facturé (émission) et encaissé (date du paiement)
        Map<YearMonth, long[]> parMois = new LinkedHashMap<>();
        for (int i = 0; i < 12; i++) {
            parMois.put(premier.plusMonths(i), new long[2]);
        }
        long facture = 0, paye = 0;
        for (FacturationService.FactureVue f : toutes) {
            if ("ANNULEE".equals(f.statut())) {
                continue;
            }
            facture += f.montant();
            paye += Math.min(f.paye(), f.montant());
            long[] m = parMois.get(YearMonth.from(f.emiseLe()));
            if (m != null) {
                m[0] += f.montant();
            }
            for (FacturationService.PaiementVue p : f.paiements()) {
                long[] mp = parMois.get(YearMonth.from(p.date()));
                if (mp != null) {
                    mp[1] += p.montant();
                }
            }
        }
        List<Mois> revenus = parMois.entrySet().stream()
                .map(e -> new Mois(e.getKey().toString(), e.getValue()[0], e.getValue()[1])).toList();

        // Prochaines échéances et retards, les plus urgents d'abord
        List<Echeance> echeances = toutes.stream().filter(f -> f.reste() > 0)
                .sorted(Comparator.comparing(FacturationService.FactureVue::echeance))
                .limit(8)
                .map(f -> new Echeance(f.id(), f.numero(), f.etablissementId(), f.etablissement(), f.reste(), f.echeance(),
                        ChronoUnit.DAYS.between(aujourdhui, f.echeance()), f.statut()))
                .toList();

        long recouvrement = facture == 0 ? 100 : Math.round(paye * 100.0 / facture);

        return execution.enPlateforme(() -> {
            Number mrr = (Number) em.createQuery("select coalesce(sum(a.formule.prixMensuel), 0) from Abonnement a where a.actif = true")
                    .getSingleResult();
            // Les connexions encombreraient le fil : elles restent dans le journal
            List<Evenement> activite = em.createQuery("select j from JournalAction j where j.etablissementId = :p and j.domaine <> :connexion "
                            + "order by j.quand desc, j.id desc", JournalAction.class)
                    .setParameter("p", EtablissementCourant.RACINE).setParameter("connexion", DomaineJournal.CONNEXION)
                    .setMaxResults(8).getResultList().stream()
                    .map(j -> new Evenement(j.getQuand(), StringUtils.hasText(j.getNomAuteur()) ? j.getNomAuteur() : j.getAuteur(),
                            j.getAction(), j.getDetail(), j.getDomaine().getIcone()))
                    .toList();
            long[] ce = parMois.get(courant);
            long[] prec = parMois.get(courant.minusMonths(1));
            return new Tableau(mrr.longValue(), ce[0], ce[1], prec[1], recouvrement, revenus, echeances, activite);
        });
    }

    // ── Journal de la plateforme ──────────────────────────────────────────────────────────────

    public Journal journal(LocalDate du, LocalDate au, String q) {
        List<JournalAction> lignes = lignesJournal(du, au, q);
        return execution.enPlateforme(() -> {
            Map<String, Long> echecs = em.createQuery("select j from JournalAction j where j.etablissementId = :p and j.action = 'Échec de connexion' "
                            + "and j.quand >= :depuis", JournalAction.class)
                    .setParameter("p", EtablissementCourant.RACINE).setParameter("depuis", LocalDateTime.now().minusHours(24))
                    .getResultList().stream()
                    .collect(Collectors.groupingBy(JournalAction::getAuteur, TreeMap::new, Collectors.counting()));
            return new Journal(lignes.size(), lignes.stream().limit(MAX_LIGNES).map(PilotagePlateformeService::ligne).toList(), echecs);
        });
    }

    /** Toutes les lignes du journal de la plateforme sur la période (export). */
    public List<LigneJournal> exportJournal(LocalDate du, LocalDate au, String q) {
        return lignesJournal(du, au, q).stream().map(PilotagePlateformeService::ligne).toList();
    }

    private List<JournalAction> lignesJournal(LocalDate du, LocalDate au, String q) {
        if (du == null || au == null || au.isBefore(du)) {
            throw new IllegalArgumentException("La période n'est pas valide.");
        }
        String t = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return execution.enPlateforme(() -> em.createQuery("select j from JournalAction j where j.etablissementId = :p "
                        + "and j.quand >= :du and j.quand < :au order by j.quand desc, j.id desc", JournalAction.class)
                .setParameter("p", EtablissementCourant.RACINE)
                .setParameter("du", du.atStartOfDay()).setParameter("au", au.plusDays(1).atStartOfDay())
                .getResultList().stream()
                .filter(j -> t.isEmpty() || contient(j.getAuteur(), t) || contient(j.getNomAuteur(), t) || contient(j.getAction(), t)
                        || contient(j.getDetail(), t) || contient(j.getIp(), t))
                .toList());
    }

    private static LigneJournal ligne(JournalAction j) {
        return new LigneJournal(j.getQuand(), j.getAuteur(), j.getNomAuteur(), j.getDomaine().getLibelle(), j.getDomaine().getIcone(),
                j.getAction(), j.getDetail(), j.getIp());
    }

    // ── Administrateurs de la plateforme ──────────────────────────────────────────────────────

    public List<Administrateur> administrateurs() {
        String moi = moi();
        return execution.enPlateforme(() -> {
            Map<String, LocalDateTime> connexions = new HashMap<>();
            for (Object[] r : em.createQuery("select j.auteur, max(j.quand) from JournalAction j where j.etablissementId = :p "
                    + "and j.action = 'Connexion' group by j.auteur", Object[].class).setParameter("p", EtablissementCourant.RACINE).getResultList()) {
                connexions.put((String) r[0], (LocalDateTime) r[1]);
            }
            return administrateurs.findAll().stream().sorted(Comparator.comparing(AdministrateurPlateforme::getId))
                    .map(a -> new Administrateur(a.getId(), nom(a), a.getEmail(), a.getEmail().equalsIgnoreCase(moi),
                            connexions.get(a.getEmail().toLowerCase(Locale.ROOT))))
                    .toList();
        });
    }

    public PlateformeService.MotDePasse ajouterAdministrateur(String prenom, String nom, String email) {
        String p = obligatoire(prenom, "Le prénom est obligatoire.");
        String n = obligatoire(nom, "Le nom est obligatoire.");
        String mail = obligatoire(email, "L'e-mail est obligatoire.").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(mail).matches()) {
            throw new IllegalArgumentException("L'e-mail n'est pas valide.");
        }
        String mdp = PersonnelService.motDePasseProvisoire();
        return execution.enPlateforme(() -> {
            if (utilisateurs.findByEmail(mail).isPresent()) {
                throw new IllegalArgumentException("L'e-mail " + mail + " est déjà utilisé par un compte de la plateforme.");
            }
            administrateurs.save(AdministrateurPlateforme.builder().prenom(p).nom(n).email(mail)
                    .motDePasse(passwordEncoder.encode(mdp)).role(UserRole.SUPER_ADMIN).build());
            journal.noter(DomaineJournal.PLATEFORME, "Administrateur de la plateforme ajouté", p + " " + n + " (" + mail + ")");
            return new PlateformeService.MotDePasse(p + " " + n, mail, mdp);
        });
    }

    public PlateformeService.MotDePasse motDePasseAdministrateur(Long id) {
        String moi = moi();
        return execution.enPlateforme(() -> {
            AdministrateurPlateforme a = administrateur(id);
            if (a.getEmail().equalsIgnoreCase(moi)) {
                throw new IllegalArgumentException("Changez votre propre mot de passe depuis « Mon profil ».");
            }
            String mdp = PersonnelService.motDePasseProvisoire();
            a.setMotDePasse(passwordEncoder.encode(mdp));
            administrateurs.save(a);
            journal.noter(DomaineJournal.PLATEFORME, "Mot de passe provisoire d'un administrateur", nom(a) + " (" + a.getEmail() + ")");
            return new PlateformeService.MotDePasse(nom(a), a.getEmail(), mdp);
        });
    }

    public void retirerAdministrateur(Long id) {
        String moi = moi();
        execution.enPlateforme(() -> {
            AdministrateurPlateforme a = administrateur(id);
            if (a.getEmail().equalsIgnoreCase(moi)) {
                throw new IllegalArgumentException("Vous ne pouvez pas retirer votre propre compte.");
            }
            if (administrateurs.count() <= 1) {
                throw new IllegalArgumentException("La plateforme doit garder au moins un administrateur.");
            }
            administrateurs.delete(a);
            administrateurs.flush();
            journal.noter(DomaineJournal.PLATEFORME, "Administrateur de la plateforme retiré", nom(a) + " (" + a.getEmail() + ")");
            return null;
        });
    }

    // ── Outils ────────────────────────────────────────────────────────────────────────────────

    private AdministrateurPlateforme administrateur(Long id) {
        return administrateurs.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Administrateur introuvable."));
    }

    private static String moi() {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a == null ? "" : a.getName();
    }

    private static String nom(AdministrateurPlateforme a) {
        return ((a.getPrenom() == null ? "" : a.getPrenom()) + " " + (a.getNom() == null ? "" : a.getNom())).trim();
    }

    private static String obligatoire(String v, String message) {
        if (!StringUtils.hasText(v)) {
            throw new IllegalArgumentException(message);
        }
        return v.trim();
    }

    private static boolean contient(String s, String t) {
        return s != null && s.toLowerCase(Locale.ROOT).contains(t);
    }
}
