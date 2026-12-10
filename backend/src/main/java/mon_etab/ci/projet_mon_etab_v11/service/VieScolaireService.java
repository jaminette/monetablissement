package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.*;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Cahier de textes (séances et travail à faire) et discipline (incidents, sanctions). */
@Service
@Slf4j
@RequiredArgsConstructor
public class VieScolaireService {

    private static final DateTimeFormatter JJ_MM = DateTimeFormatter.ofPattern("dd/MM");

    private final SeanceCahierRepository cahierRepository;
    private final IncidentRepository incidentRepository;
    private final CoursRepository coursRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final EleveRepository eleveRepository;
    private final EnseignantRepository enseignantRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final NotificationService notifications;

    /** Une matière enseignée dans une classe. */
    public record Enseignement(Long classeId, String classe, Long matiereId, String matiere) {
        public String cle() {
            return classeId + ":" + matiereId;
        }
    }

    // ── Cahier de textes ─────────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Enseignement> enseignements(Enseignant ens) {
        Map<String, Enseignement> r = new LinkedHashMap<>();
        for (Cours c : coursRepository.findByEnseignantOrderByJourAscHeureDebutAsc(ens)) {
            if (c.getClasse() != null && c.getMatiere() != null) {
                Enseignement e = new Enseignement(c.getClasse().getId(), c.getClasse().getNom(), c.getMatiere().getId(), c.getMatiere().getNom());
                r.putIfAbsent(e.cle(), e);
            }
        }
        return r.values().stream().sorted(Comparator.comparing(Enseignement::classe, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Enseignement::matiere, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Transactional
    public SeanceCahier enregistrerSeance(Enseignant ens, Long id, Long classeId, Long matiereId, LocalDate date,
                                         String contenu, String travail, LocalDate pourLe) {
        if (ens == null) {
            throw new IllegalStateException("Seul un enseignant peut remplir le cahier de textes.");
        }
        boolean enseigne = enseignements(ens).stream().anyMatch(e -> e.classeId().equals(classeId) && e.matiereId().equals(matiereId));
        if (!enseigne) {
            throw new IllegalArgumentException("Vous n'enseignez pas cette matière dans cette classe.");
        }
        String c = propre(contenu), t = propre(travail);
        if (c == null && t == null) {
            throw new IllegalArgumentException("Indiquez le contenu de la séance ou le travail à faire.");
        }
        if (date == null) {
            date = LocalDate.now();
        }
        if (t != null && pourLe == null) {
            throw new IllegalArgumentException("Indiquez pour quand le travail est à faire.");
        }
        if (t != null && pourLe.isBefore(date)) {
            throw new IllegalArgumentException("Le travail ne peut pas être attendu avant la séance.");
        }
        SeanceCahier s;
        String ancienTravail = null;
        if (id != null) {
            s = cahierRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Séance introuvable."));
            if (!s.getEnseignant().getId().equals(ens.getId())) {
                throw new IllegalStateException("Vous ne pouvez modifier que vos propres séances.");
            }
            ancienTravail = s.getTravail();
        } else {
            s = SeanceCahier.builder().enseignant(ens).creeLe(LocalDateTime.now()).build();
        }
        s.setClasse(classeRepository.findById(classeId).orElseThrow());
        s.setMatiere(matiereRepository.findById(matiereId).orElseThrow());
        s.setDate(date);
        s.setContenu(c);
        s.setTravail(t);
        s.setPourLe(t != null ? pourLe : null);
        SeanceCahier enregistree = cahierRepository.save(s);
        if (t != null && !t.equals(ancienTravail) && !pourLe.isBefore(LocalDate.now())) {
            String titre = "Devoir de " + enregistree.getMatiere().getNom() + " pour le " + pourLe.format(JJ_MM);
            for (Eleve e : eleveRepository.findByClasse(enregistree.getClasse())) {
                notifications.notifier(e, TypeNotification.DEVOIR, titre, t, "/eleve/vie-scolaire", false);
            }
        }
        return enregistree;
    }

    @Transactional
    public void supprimerSeance(Enseignant ens, Long id) {
        SeanceCahier s = cahierRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Séance introuvable."));
        if (ens == null || !s.getEnseignant().getId().equals(ens.getId())) {
            throw new IllegalStateException("Vous ne pouvez supprimer que vos propres séances.");
        }
        cahierRepository.delete(s);
    }

    @Transactional(readOnly = true)
    public List<SeanceCahier> seancesEnseignant(Enseignant ens) {
        return ens == null ? List.of() : cahierRepository.findTop40ByEnseignantIdOrderByDateDescIdDesc(ens.getId());
    }

    @Transactional(readOnly = true)
    public List<SeanceCahier> cahierClasse(Long classeId, LocalDate du, LocalDate au) {
        return cahierRepository.findByClasseIdAndDateBetweenOrderByDateDescIdDesc(classeId, du, au);
    }

    /** Travail à faire à partir d'aujourd'hui, par date d'échéance. */
    @Transactional(readOnly = true)
    public List<SeanceCahier> aFaire(Long classeId) {
        return cahierRepository.findByClasseIdAndPourLeGreaterThanEqualOrderByPourLeAsc(classeId, LocalDate.now()).stream()
                .filter(s -> s.getTravail() != null).toList();
    }

    // ── Discipline ───────────────────────────────────────────────────────────────────────────

    @Transactional
    public Incident signaler(Long eleveId, LocalDate date, NatureIncident nature, String description, Utilisateur par, Set<Long> elevesAutorises) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new IllegalArgumentException("Élève introuvable."));
        if (elevesAutorises != null && !elevesAutorises.contains(eleveId)) {
            throw new IllegalArgumentException("Cet élève n'est pas dans l'une de vos classes.");
        }
        if (nature == null) {
            throw new IllegalArgumentException("Précisez la nature de l'incident.");
        }
        String d = propre(description);
        if (d == null) {
            throw new IllegalArgumentException("Décrivez brièvement les faits.");
        }
        LocalDate jour = date != null ? date : LocalDate.now();
        if (jour.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La date de l'incident ne peut pas être dans le futur.");
        }
        Incident i = incidentRepository.save(Incident.builder().eleve(e).date(jour).nature(nature).description(d)
                .signalePar(par).signaleLe(LocalDateTime.now()).build());
        if (par == null || par.getRole() != UserRole.ADMIN) {
            for (Utilisateur admin : utilisateurRepository.findByRole(UserRole.ADMIN)) {
                notifications.notifier(admin, TypeNotification.DISCIPLINE, "Incident signalé : " + e.getPrenom() + " " + e.getNom(),
                        nature.getLibelle() + (e.getClasse() != null ? " (" + e.getClasse().getNom() + ")" : "") + " – " + d,
                        "/dirigeant/discipline", false);
            }
        }
        return i;
    }

    /** Décision de la direction ; la famille est prévenue sauf « sans suite ». */
    @Transactional
    public void traiter(Long incidentId, Sanction sanction, String detail, String par) {
        Incident i = incidentRepository.findById(incidentId).orElseThrow(() -> new IllegalArgumentException("Incident introuvable."));
        if (sanction == null) {
            throw new IllegalArgumentException("Choisissez la suite donnée.");
        }
        i.setSanction(sanction);
        i.setDetailSanction(propre(detail));
        i.setTraitePar(par);
        i.setTraiteLe(LocalDateTime.now());
        incidentRepository.save(i);
        if (sanction != Sanction.SANS_SUITE) {
            Eleve e = i.getEleve();
            notifications.notifierFamille(e, TypeNotification.DISCIPLINE, "Vie scolaire : " + sanction.getLibelle() + " pour " + e.getPrenom(),
                    "Suite à l'incident du " + i.getDate().format(JJ_MM) + " (" + i.getNature().getLibelle().toLowerCase(Locale.FRENCH) + ") : "
                            + sanction.getLibelle().toLowerCase(Locale.FRENCH) + (i.getDetailSanction() != null ? ", " + i.getDetailSanction() : "") + ".",
                    "/parent/vie-scolaire", "/eleve/vie-scolaire", true);
        }
    }

    @Transactional(readOnly = true)
    public List<Incident> aTraiter() {
        return incidentRepository.findBySanctionIsNullOrderByDateDesc();
    }

    @Transactional(readOnly = true)
    public List<Incident> recents(LocalDate du, LocalDate au) {
        return incidentRepository.findByDateBetweenOrderByDateDescIdDesc(du, au);
    }

    @Transactional(readOnly = true)
    public List<Incident> incidentsEleve(Long eleveId) {
        return incidentRepository.findByEleveIdOrderByDateDescIdDesc(eleveId);
    }

    @Transactional(readOnly = true)
    public List<Incident> signalesPar(Long utilisateurId) {
        return incidentRepository.findTop50BySignaleParIdOrderByDateDescIdDesc(utilisateurId);
    }

    @Transactional(readOnly = true)
    public long nombreATraiter() {
        return incidentRepository.countBySanctionIsNull();
    }

    private static String propre(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
