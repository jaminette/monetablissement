package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.StatutVacation;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeNotification;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

/**
 * Vacations : séances des enseignants vacataires, relevées depuis l'emploi du temps ou saisies,
 * validées par la direction (montant figé au taux horaire) puis payées.
 */
@Service
@RequiredArgsConstructor
public class VacationService {

    private final HeureVacationRepository repository;
    private final EnseignantRepository enseignantRepository;
    private final CoursRepository coursRepository;
    private final ClasseRepository classeRepository;
    private final MatiereRepository matiereRepository;
    private final CalendrierScolaire calendrier;
    private final NotificationService notifications;
    private final Montants montants;

    public record Etat(Enseignant enseignant, long taux, int minutesAValider, int minutesValidees, int minutesPayees,
                       long montantAValider, long montantValide, long montantPaye) {
        public double heures() {
            return (minutesAValider + minutesValidees + minutesPayees) / 60.0;
        }

        public long total() {
            return montantAValider + montantValide + montantPaye;
        }
    }

    @Transactional(readOnly = true)
    public List<Enseignant> vacataires() {
        return enseignantRepository.findAll().stream().filter(Enseignant::isVacataireActif)
                .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Transactional(readOnly = true)
    public List<Enseignant> enseignants() {
        return enseignantRepository.findAll().stream()
                .sorted(Comparator.comparing(Enseignant::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Enseignant::getPrenom, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Transactional
    public void definirStatut(Long enseignantId, boolean vacataire, Long taux) {
        Enseignant e = enseignant(enseignantId);
        if (vacataire && (taux == null || taux <= 0)) {
            throw new IllegalArgumentException("Indiquez le taux horaire du vacataire.");
        }
        e.setVacataire(vacataire);
        e.setTauxHoraire(vacataire ? taux : e.getTauxHoraire());
        enseignantRepository.save(e);
    }

    /** Relève les séances de l'emploi du temps du mois (jusqu'à aujourd'hui), sans doublon. */
    @Transactional
    public int generer(YearMonth mois) {
        LocalDate debut = mois.atDay(1), fin = mois.atEndOfMonth().isAfter(LocalDate.now()) ? LocalDate.now() : mois.atEndOfMonth();
        int n = 0;
        for (Enseignant e : vacataires()) {
            for (Cours c : coursRepository.findByEnseignantOrderByJourAscHeureDebutAsc(e)) {
                for (LocalDate d = debut; !d.isAfter(fin); d = d.plusDays(1)) {
                    boolean prevu = c.getDateExceptionnelle() != null ? c.getDateExceptionnelle().equals(d)
                            : c.getJour() != null && c.getJour() == d.getDayOfWeek();
                    if (!prevu || !calendrier.dansAnnee(d) || repository.existsByCoursIdAndDate(c.getId(), d)) {
                        continue;
                    }
                    repository.save(HeureVacation.builder().enseignant(e).date(d).cours(c).classe(c.getClasse()).matiere(c.getMatiere())
                            .minutes(c.getDureeEnMinutes() > 0 ? c.getDureeEnMinutes() : 60)
                            .libelle("Emploi du temps" + (c.getHeureDebut() != null ? " (" + c.getHeureDebut() + ")" : ""))
                            .statut(StatutVacation.A_VALIDER).creeLe(LocalDateTime.now()).build());
                    n++;
                }
            }
        }
        return n;
    }

    @Transactional
    public HeureVacation ajouter(Long enseignantId, LocalDate date, Long classeId, Long matiereId, int minutes, String libelle) {
        Enseignant e = enseignant(enseignantId);
        if (date == null || date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("La date doit être passée ou aujourd'hui.");
        }
        if (minutes < 15 || minutes > 600) {
            throw new IllegalArgumentException("La durée doit être comprise entre 15 minutes et 10 heures.");
        }
        return repository.save(HeureVacation.builder().enseignant(e).date(date)
                .classe(classeId != null ? classeRepository.findById(classeId).orElse(null) : null)
                .matiere(matiereId != null ? matiereRepository.findById(matiereId).orElse(null) : null)
                .minutes(minutes).libelle(libelle == null || libelle.isBlank() ? "Saisie" : libelle.trim())
                .statut(StatutVacation.A_VALIDER).creeLe(LocalDateTime.now()).build());
    }

    @Transactional
    public void supprimer(Long id) {
        HeureVacation h = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Séance introuvable."));
        if (h.getStatut() != StatutVacation.A_VALIDER) {
            throw new IllegalStateException("Seule une séance à valider peut être retirée.");
        }
        repository.delete(h);
    }

    /** Valide les séances à valider du mois et fige leur montant au taux horaire actuel. */
    @Transactional
    public int valider(Long enseignantId, YearMonth mois, String par) {
        Enseignant e = enseignant(enseignantId);
        long taux = e.getTauxHoraire() != null ? e.getTauxHoraire() : 0;
        if (taux <= 0) {
            throw new IllegalStateException("Définissez d'abord le taux horaire de " + e.getPrenom() + " " + e.getNom() + ".");
        }
        int n = 0;
        for (HeureVacation h : lignes(enseignantId, mois)) {
            if (h.getStatut() == StatutVacation.A_VALIDER) {
                h.setStatut(StatutVacation.VALIDEE);
                h.setTauxApplique(taux);
                h.setMontant(Math.round(h.getMinutes() * taux / 60.0));
                h.setValidePar(par);
                h.setValideLe(LocalDateTime.now());
                repository.save(h);
                n++;
            }
        }
        return n;
    }

    /** Marque payées les séances validées du mois ; l'enseignant est prévenu. */
    @Transactional
    public long payer(Long enseignantId, YearMonth mois, String reference) {
        Enseignant e = enseignant(enseignantId);
        long total = 0;
        for (HeureVacation h : lignes(enseignantId, mois)) {
            if (h.getStatut() == StatutVacation.VALIDEE) {
                h.setStatut(StatutVacation.PAYEE);
                h.setPayeLe(LocalDateTime.now());
                h.setReferencePaiement(reference == null || reference.isBlank() ? null : reference.trim());
                repository.save(h);
                total += h.getMontant() != null ? h.getMontant() : 0;
            }
        }
        if (total == 0) {
            throw new IllegalStateException("Aucune séance validée à payer pour ce mois.");
        }
        notifications.notifier(e, TypeNotification.PAIEMENT, "Vacations payées : " + montants.f(total),
                "Vos vacations de " + libelleMois(mois) + " ont été payées" + (reference != null && !reference.isBlank() ? " (réf. " + reference.trim() + ")" : "") + ".",
                "/enseignant/vacations", false);
        return total;
    }

    @Transactional(readOnly = true)
    public List<HeureVacation> lignes(Long enseignantId, YearMonth mois) {
        return repository.findByEnseignantIdAndDateBetweenOrderByDateAscIdAsc(enseignantId, mois.atDay(1), mois.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public List<Etat> etats(YearMonth mois) {
        Map<Long, List<HeureVacation>> parEns = new HashMap<>();
        repository.findByDateBetweenOrderByDateAscIdAsc(mois.atDay(1), mois.atEndOfMonth())
                .forEach(h -> parEns.computeIfAbsent(h.getEnseignant().getId(), k -> new ArrayList<>()).add(h));
        Set<Long> vus = new LinkedHashSet<>();
        vacataires().forEach(e -> vus.add(e.getId()));
        vus.addAll(parEns.keySet());
        List<Etat> r = new ArrayList<>();
        for (Long id : vus) {
            Enseignant e = enseignant(id);
            r.add(etat(e, parEns.getOrDefault(id, List.of())));
        }
        return r;
    }

    @Transactional(readOnly = true)
    public Etat etat(Long enseignantId, YearMonth mois) {
        return etat(enseignant(enseignantId), lignes(enseignantId, mois));
    }

    static Etat etat(Enseignant e, List<HeureVacation> hs) {
        long taux = e.getTauxHoraire() != null ? e.getTauxHoraire() : 0;
        int[] min = new int[3];
        long[] mt = new long[3];
        for (HeureVacation h : hs) {
            int i = h.getStatut().ordinal();
            min[i] += h.getMinutes();
            mt[i] += h.getStatut() == StatutVacation.A_VALIDER ? Math.round(h.getMinutes() * taux / 60.0) : (h.getMontant() != null ? h.getMontant() : 0);
        }
        return new Etat(e, taux, min[0], min[1], min[2], mt[0], mt[1], mt[2]);
    }

    /** Mois où l'enseignant a des vacations, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public List<YearMonth> moisDe(Long enseignantId) {
        return repository.findByEnseignantIdOrderByDateDesc(enseignantId).stream().map(h -> YearMonth.from(h.getDate())).distinct().toList();
    }

    public static String libelleMois(YearMonth m) {
        String s = m.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.FRENCH);
        return s + " " + m.getYear();
    }

    private Enseignant enseignant(Long id) {
        return enseignantRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Enseignant introuvable."));
    }
}
