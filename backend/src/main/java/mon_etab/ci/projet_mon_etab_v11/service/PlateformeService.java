package mon_etab.ci.projet_mon_etab_v11.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.Dirigeant;
import mon_etab.ci.projet_mon_etab_v11.entity.Etablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.Utilisateur;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.DirigeantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EtablissementRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Back-office de la plateforme : établissements clients, leurs comptes de direction et les chiffres globaux.
 * Tout se fait au nom de la plateforme (aucun filtre d'établissement), sauf la création des données propres
 * à un nouvel établissement, faite dans cet établissement. Les méthodes ne sont pas transactionnelles : chacune
 * ouvre sa propre session par {@link ExecutionEtablissement}.
 */
@Service
@RequiredArgsConstructor
public class PlateformeService {

    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final java.util.regex.Pattern CODE = java.util.regex.Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    private final ExecutionEtablissement execution;
    private final EtablissementRepository etablissements;
    private final UtilisateurRepository utilisateurs;
    private final DirigeantRepository dirigeants;
    private final ParametresService parametres;
    private final PasswordEncoder passwordEncoder;
    private final JournalService journal;
    private final FacturationService facturation;
    private final mon_etab.ci.projet_mon_etab_v11.repository.FormuleRepository formules;

    @PersistenceContext
    private EntityManager em;

    public record Ligne(Long id, String nom, String code, String ville, String pays, String telephone, String email,
                        String statut, String statutLibelle, String motifSuspension, LocalDateTime suspenduLe, LocalDateTime creeLe,
                        long eleves, long enseignants, long parents, long personnel, long encaisse, LocalDateTime derniereActivite,
                        String dirigeant, String dirigeantEmail,
                        String formule, String periodicite, long du, long enRetard, long joursRetard) {}

    public record Synthese(long etablissements, long actifs, long suspendus, long eleves, long enseignants, long parents,
                           long encaisse, long encaisse30j, long du, long enRetard, long etablissementsEnRetard,
                           long sansAbonnement, List<Ligne> liste) {}

    public record Compte(Long id, String nom, String email) {}

    public record Detail(Ligne etablissement, List<Compte> direction, String notes) {}

    public record Saisie(String nom, String code, String ville, String pays, String telephone, String email,
                         TypeEtablissement type, String dirigeantPrenom, String dirigeantNom, String dirigeantEmail,
                         Long formuleId, mon_etab.ci.projet_mon_etab_v11.enums.Periodicite periodicite) {}

    public record MotDePasse(String nom, String email, String motDePasse) {}

    public record Creation(Ligne etablissement, MotDePasse dirigeant) {}

    // ── Lecture ───────────────────────────────────────────────────────────────────────────────

    public Synthese synthese() {
        facturation.generer(); // factures des périodes qui commencent bientôt
        return execution.enPlateforme(() -> {
            List<Ligne> lignes = lignes();
            LocalDateTime il30j = LocalDateTime.now().minusDays(30);
            long encaisse30j = (Long) em.createQuery("select coalesce(sum(p.montant), 0) from Paiement p where p.annule = false "
                    + "and p.datePaiement >= :depuis and p.etablissementId > 0").setParameter("depuis", il30j).getSingleResult();
            long actifs = lignes.stream().filter(l -> l.statut().equals(StatutEtablissement.ACTIF.name())).count();
            return new Synthese(lignes.size(), actifs, lignes.size() - actifs,
                    lignes.stream().mapToLong(Ligne::eleves).sum(), lignes.stream().mapToLong(Ligne::enseignants).sum(),
                    lignes.stream().mapToLong(Ligne::parents).sum(), lignes.stream().mapToLong(Ligne::encaisse).sum(),
                    encaisse30j, lignes.stream().mapToLong(Ligne::du).sum(), lignes.stream().mapToLong(Ligne::enRetard).sum(),
                    lignes.stream().filter(l -> l.enRetard() > 0).count(), lignes.stream().filter(l -> l.formule() == null).count(), lignes);
        });
    }

    public Detail detail(Long id) {
        return execution.enPlateforme(() -> {
            Ligne ligne = lignes().stream().filter(l -> l.id().equals(id)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Établissement introuvable."));
            return new Detail(ligne, direction(id).stream()
                    .map(u -> new Compte(u.getId(), nomComplet(u), u.getEmail())).toList(), trouver(id).getNotesInternes());
        });
    }

    /** Une ligne par établissement, avec ses effectifs et ses encaissements (requêtes groupées, sans filtre). */
    private List<Ligne> lignes() {
        Map<Long, Long> eleves = compter("select e.etablissementId, count(e) from Eleve e group by e.etablissementId");
        Map<Long, Long> enseignants = compter("select e.etablissementId, count(e) from Enseignant e group by e.etablissementId");
        Map<Long, Long> parents = compter("select e.etablissementId, count(e) from Parent e group by e.etablissementId");
        Map<Long, Long> personnel = compter("select e.etablissementId, count(e) from Personnel e group by e.etablissementId");
        Map<Long, Long> encaisse = compter("select p.etablissementId, sum(p.montant) from Paiement p where p.annule = false group by p.etablissementId");
        Map<Long, LocalDateTime> activite = new HashMap<>();
        for (Object[] r : em.createQuery("select j.etablissementId, max(j.quand) from JournalAction j group by j.etablissementId", Object[].class).getResultList()) {
            activite.put((Long) r[0], (LocalDateTime) r[1]);
        }
        Map<Long, FacturationService.Situation> situations = facturation.situations();
        Map<Long, Dirigeant> premierDirigeant = new HashMap<>();
        for (Dirigeant d : em.createQuery("select d from Dirigeant d order by d.id", Dirigeant.class).getResultList()) {
            premierDirigeant.putIfAbsent(d.getEtablissementId(), d);
        }
        return etablissements.findAll().stream()
                .sorted(Comparator.comparing(Etablissement::getId))
                .map(e -> {
                    Dirigeant d = premierDirigeant.get(e.getId());
                    FacturationService.Situation f = situations.getOrDefault(e.getId(), new FacturationService.Situation(null, null, 0, 0, 0));
                    StatutEtablissement s = e.getStatut() == null ? StatutEtablissement.ACTIF : e.getStatut();
                    return new Ligne(e.getId(), e.getNom(), e.getCode(), e.getVille(), e.getPays(), e.getTelephone(), e.getEmail(),
                            s.name(), s.getLibelle(), e.getMotifSuspension(), e.getSuspenduLe(), e.getCreeLe(),
                            eleves.getOrDefault(e.getId(), 0L), enseignants.getOrDefault(e.getId(), 0L),
                            parents.getOrDefault(e.getId(), 0L), personnel.getOrDefault(e.getId(), 0L),
                            encaisse.getOrDefault(e.getId(), 0L), activite.get(e.getId()),
                            d == null ? null : nomComplet(d), d == null ? null : d.getEmail(),
                            f.formule(), f.periodicite(), f.du(), f.enRetard(), f.joursRetard());
                }).toList();
    }

    private Map<Long, Long> compter(String jpql) {
        Map<Long, Long> m = new HashMap<>();
        for (Object[] r : em.createQuery(jpql, Object[].class).getResultList()) {
            if (r[0] != null) {
                m.put((Long) r[0], r[1] == null ? 0L : ((Number) r[1]).longValue());
            }
        }
        return m;
    }

    private List<Dirigeant> direction(Long etablissement) {
        return em.createQuery("select d from Dirigeant d where d.etablissementId = :e order by d.id", Dirigeant.class)
                .setParameter("e", etablissement).getResultList();
    }

    // ── Création et modification ──────────────────────────────────────────────────────────────

    public Creation creer(Saisie s) {
        String nom = obligatoire(s.nom(), "Le nom de l'établissement est obligatoire.");
        String prenomDir = obligatoire(s.dirigeantPrenom(), "Le prénom du chef d'établissement est obligatoire.");
        String nomDir = obligatoire(s.dirigeantNom(), "Le nom du chef d'établissement est obligatoire.");
        String mail = obligatoire(s.dirigeantEmail(), "L'e-mail du chef d'établissement est obligatoire.").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(mail).matches()) {
            throw new IllegalArgumentException("L'e-mail du chef d'établissement n'est pas valide.");
        }
        String mdp = PersonnelService.motDePasseProvisoire();
        Etablissement e = execution.enPlateforme(() -> {
            // L'e-mail sert d'identifiant de connexion : unique sur toute la plateforme
            if (utilisateurs.findByEmail(mail).isPresent()) {
                throw new IllegalArgumentException("L'e-mail " + mail + " est déjà utilisé par un compte de la plateforme.");
            }
            if (s.formuleId() != null && formules.findById(s.formuleId()).filter(mon_etab.ci.projet_mon_etab_v11.entity.Formule::isActive).isEmpty()) {
                throw new IllegalArgumentException("Cette formule n'est pas proposée.");
            }
            String code = StringUtils.hasText(s.code()) ? verifierCode(s.code().trim().toLowerCase(Locale.ROOT), null) : codeLibre(nom);
            Etablissement nouveau = etablissements.save(Etablissement.builder().nom(nom).code(code)
                    .ville(texte(s.ville())).pays(StringUtils.hasText(s.pays()) ? s.pays().trim() : "Côte d'Ivoire")
                    .telephone(texte(s.telephone())).email(texte(s.email())).statut(StatutEtablissement.ACTIF).build());
            journal.noter(DomaineJournal.PLATEFORME, "Établissement créé", nom + " (" + code + ")");
            return nouveau;
        });
        try {
            // Données propres au nouvel établissement : créées dans cet établissement
            execution.executer(e.getId(), () -> {
                dirigeants.save(Dirigeant.builder().prenom(prenomDir).nom(nomDir).email(mail)
                        .motDePasse(passwordEncoder.encode(mdp)).role(UserRole.ADMIN).build());
                var p = parametres.get();
                p.setNom(nom);
                p.setVille(e.getVille());
                p.setPays(e.getPays());
                p.setTelephone(e.getTelephone());
                p.setEmail(e.getEmail());
                p.setTypeEtablissement(s.type() != null ? s.type() : TypeEtablissement.SECONDAIRE);
                parametres.enregistrer(p);
                journal.noter(DomaineJournal.COMPTES, "Compte du chef d'établissement créé par la plateforme",
                        prenomDir + " " + nomDir + " (" + mail + ")");
            });
        } catch (RuntimeException ex) {
            // Rien à moitié : l'établissement sans direction est retiré
            execution.enPlateforme(() -> {
                etablissements.deleteById(e.getId());
                return null;
            });
            throw ex;
        } finally {
            mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.oublierUnique();
        }
        if (s.formuleId() != null) {
            facturation.definirAbonnement(e.getId(), new FacturationService.SaisieAbonnement(s.formuleId(),
                    s.periodicite() != null ? s.periodicite() : mon_etab.ci.projet_mon_etab_v11.enums.Periodicite.MENSUEL, null));
        }
        Ligne ligne = detail(e.getId()).etablissement();
        return new Creation(ligne, new MotDePasse(prenomDir + " " + nomDir, mail, mdp));
    }

    public Ligne modifier(Long id, Saisie s) {
        execution.enPlateforme(() -> {
            Etablissement e = trouver(id);
            e.setNom(obligatoire(s.nom(), "Le nom de l'établissement est obligatoire."));
            if (StringUtils.hasText(s.code())) {
                e.setCode(verifierCode(s.code().trim().toLowerCase(Locale.ROOT), id));
            }
            e.setVille(texte(s.ville()));
            e.setPays(texte(s.pays()));
            e.setTelephone(texte(s.telephone()));
            e.setEmail(texte(s.email()));
            etablissements.save(e);
            journal.noter(DomaineJournal.PLATEFORME, "Établissement modifié", e.getNom() + " (" + e.getCode() + ")");
            return null;
        });
        return detail(id).etablissement();
    }

    public Ligne suspendre(Long id, String motif) {
        execution.enPlateforme(() -> {
            Etablissement e = trouver(id);
            e.setStatut(StatutEtablissement.SUSPENDU);
            e.setMotifSuspension(texte(motif));
            e.setSuspenduLe(LocalDateTime.now());
            etablissements.save(e);
            mon_etab.ci.projet_mon_etab_v11.config.etablissement.CloisonPlateforme.oublierEtats();
            journal.noter(DomaineJournal.PLATEFORME, "Établissement suspendu", e.getNom() + (StringUtils.hasText(motif) ? " · " + motif.trim() : ""));
            return null;
        });
        return detail(id).etablissement();
    }

    public Ligne reactiver(Long id) {
        execution.enPlateforme(() -> {
            Etablissement e = trouver(id);
            e.setStatut(StatutEtablissement.ACTIF);
            e.setMotifSuspension(null);
            e.setSuspenduLe(null);
            etablissements.save(e);
            mon_etab.ci.projet_mon_etab_v11.config.etablissement.CloisonPlateforme.oublierEtats();
            journal.noter(DomaineJournal.PLATEFORME, "Établissement réactivé", e.getNom());
            return null;
        });
        return detail(id).etablissement();
    }

    /** Nouveau mot de passe provisoire pour un compte de direction de l'établissement (assistance). */
    public MotDePasse motDePasseDirection(Long etablissement, Long compte) {
        return execution.enPlateforme(() -> {
            Dirigeant d = direction(etablissement).stream().filter(x -> x.getId().equals(compte)).findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compte de direction introuvable."));
            String mdp = PersonnelService.motDePasseProvisoire();
            d.setMotDePasse(passwordEncoder.encode(mdp));
            dirigeants.save(d);
            journal.noter(DomaineJournal.PLATEFORME, "Mot de passe provisoire d'un chef d'établissement",
                    nomComplet(d) + " (" + d.getEmail() + ") · " + trouver(etablissement).getNom());
            return new MotDePasse(nomComplet(d), d.getEmail(), mdp);
        });
    }

    /** Compte de direction supplémentaire (adjoint, intendant…), avec un mot de passe provisoire. */
    public MotDePasse ajouterDirection(Long etablissement, String prenom, String nom, String email) {
        String p = obligatoire(prenom, "Le prénom est obligatoire.");
        String n = obligatoire(nom, "Le nom est obligatoire.");
        String mail = obligatoire(email, "L'e-mail est obligatoire.").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(mail).matches()) {
            throw new IllegalArgumentException("L'e-mail n'est pas valide.");
        }
        String nomEtab = execution.enPlateforme(() -> {
            if (utilisateurs.findByEmail(mail).isPresent()) {
                throw new IllegalArgumentException("L'e-mail " + mail + " est déjà utilisé par un compte de la plateforme.");
            }
            return trouver(etablissement).getNom();
        });
        String mdp = PersonnelService.motDePasseProvisoire();
        execution.executer(etablissement, () -> {
            dirigeants.save(Dirigeant.builder().prenom(p).nom(n).email(mail)
                    .motDePasse(passwordEncoder.encode(mdp)).role(UserRole.ADMIN).build());
            journal.noter(DomaineJournal.COMPTES, "Compte de direction créé par la plateforme", p + " " + n + " (" + mail + ")");
        });
        execution.enPlateforme(() -> {
            journal.noter(DomaineJournal.PLATEFORME, "Compte de direction ajouté", p + " " + n + " (" + mail + ") · " + nomEtab);
            return null;
        });
        return new MotDePasse(p + " " + n, mail, mdp);
    }

    public String enregistrerNotes(Long id, String notes) {
        String t = texte(notes);
        if (t != null && t.length() > 4000) {
            throw new IllegalArgumentException("Les notes comptent 4 000 caractères au plus.");
        }
        return execution.enPlateforme(() -> {
            Etablissement e = trouver(id);
            e.setNotesInternes(t);
            etablissements.save(e);
            return t;
        });
    }

    // ── Outils ────────────────────────────────────────────────────────────────────────────────

    private Etablissement trouver(Long id) {
        return etablissements.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Établissement introuvable."));
    }

    private String verifierCode(String code, Long id) {
        if (code.length() > 60 || !CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Le code ne contient que des lettres minuscules, des chiffres et des tirets (60 caractères au plus).");
        }
        etablissements.findByCode(code).filter(x -> !x.getId().equals(id)).ifPresent(x -> {
            throw new IllegalArgumentException("Le code « " + code + " » est déjà pris par " + x.getNom() + ".");
        });
        return code;
    }

    /** Code tiré du nom (« Lycée moderne de Cocody » → lycee-moderne-de-cocody), rendu unique au besoin. */
    static String code(String nom) {
        String s = Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.length() > 50) {
            s = s.substring(0, 50).replaceAll("-+$", "");
        }
        return s.isEmpty() ? "etablissement" : s;
    }

    private String codeLibre(String nom) {
        String base = code(nom);
        String c = base;
        for (int i = 2; etablissements.existsByCode(c); i++) {
            c = base + "-" + i;
        }
        return c;
    }

    private static String obligatoire(String v, String message) {
        if (!StringUtils.hasText(v)) {
            throw new IllegalArgumentException(message);
        }
        return v.trim();
    }

    private static String texte(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private static String nomComplet(Utilisateur u) {
        return ((u.getPrenom() == null ? "" : u.getPrenom()) + " " + (u.getNom() == null ? "" : u.getNom())).trim();
    }
}
