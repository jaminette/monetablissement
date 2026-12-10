package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.AnneeScolaire;
import mon_etab.ci.projet_mon_etab_v11.entity.AvisConseil;
import mon_etab.ci.projet_mon_etab_v11.entity.Incident;
import mon_etab.ci.projet_mon_etab_v11.enums.Distinction;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.AvisConseilRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.IncidentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** Conseil de classe : synthèse de la période, propositions de distinctions, décisions reportées sur les bulletins. */
@Service
@RequiredArgsConstructor
public class ConseilClasseService {

    private final BulletinService bulletinService;
    private final AvisConseilRepository avisRepository;
    private final IncidentRepository incidentRepository;
    private final EleveRepository eleveRepository;
    private final AnneeScolaireService anneeService;
    private final CalendrierScolaire calendrier;
    private final BaremeService baremeService;

    public record Ligne(Long eleveId, String prenom, String nom, String photoPath, Double moyenne, Integer rang,
                        long absencesNonJustifiees, long retards, int incidents, String sanctions,
                        Distinction proposee, Distinction distinction, String appreciation, boolean enregistree) {}

    public record Synthese(int effectif, Double moyenneClasse, Double min, Double max, int moyenneSuperieure10, Map<Distinction, Long> repartition,
                           double seuil, int echelle) {
        public int taux() {
            return effectif == 0 ? 0 : Math.round(moyenneSuperieure10 * 100f / effectif);
        }

        public long distinctions() {
            return compte(Distinction.FELICITATIONS, Distinction.ENCOURAGEMENTS, Distinction.TABLEAU_HONNEUR);
        }

        public long avertissements() {
            return compte(Distinction.AVERTISSEMENT_TRAVAIL, Distinction.AVERTISSEMENT_CONDUITE, Distinction.BLAME_TRAVAIL, Distinction.BLAME_CONDUITE);
        }

        private long compte(Distinction... ds) {
            long n = 0;
            for (Distinction d : ds) n += repartition.getOrDefault(d, 0L);
            return n;
        }
    }

    public record Conseil(List<Ligne> lignes, Synthese synthese, boolean tenu) {}

    @Transactional(readOnly = true)
    public Conseil conseil(Long classeId, Trimestre periode) {
        var bulletins = bulletinService.bulletinsClasse(classeId, periode);
        AnneeScolaire annee = anneeService.courante().orElse(null);
        Map<Long, AvisConseil> avis = annee == null ? Map.of()
                : avisRepository.findByAnneeAndPeriodeAndEleveIdIn(annee, periode.ordinal() + 1, bulletins.stream().map(BulletinService.Bulletin::eleveId).toList())
                .stream().collect(Collectors.toMap(a -> a.getEleve().getId(), a -> a));
        var bornes = calendrier.bornes(periode);
        BaremeService.Regles r = baremeService.regles();
        List<Ligne> lignes = new ArrayList<>();
        for (var b : bulletins) {
            List<Incident> inc = incidentRepository.findByEleveIdOrderByDateDescIdDesc(b.eleveId()).stream()
                    .filter(i -> !i.getDate().isBefore(bornes[0]) && !i.getDate().isAfter(bornes[1])).toList();
            Distinction proposee = proposer(b.moyenne(), inc, r);
            AvisConseil a = avis.get(b.eleveId());
            String sanctions = inc.stream().filter(Incident::isTraite).filter(i -> i.getSanction() != Sanction.SANS_SUITE)
                    .map(i -> i.getSanction().getLibelle()).distinct().collect(Collectors.joining(", "));
            lignes.add(new Ligne(b.eleveId(), b.prenom(), b.nom(), b.photoPath(), b.moyenne(), b.rang(),
                    b.absencesNonJustifiees(), b.retards(), inc.size(), sanctions.isEmpty() ? null : sanctions, proposee,
                    a != null ? a.getDistinction() : proposee,
                    a != null && a.getAppreciation() != null ? a.getAppreciation() : b.appreciation(), a != null));
        }
        lignes.sort(Comparator.comparing((Ligne l) -> l.rang() == null ? Integer.MAX_VALUE : l.rang()).thenComparing(Ligne::nom, String.CASE_INSENSITIVE_ORDER));
        var moyennes = lignes.stream().map(Ligne::moyenne).filter(Objects::nonNull).toList();
        Map<Distinction, Long> rep = new EnumMap<>(Distinction.class);
        lignes.forEach(l -> rep.merge(l.distinction(), 1L, Long::sum));
        Synthese s = new Synthese(lignes.size(),
                moyennes.isEmpty() ? null : BulletinService.arrondi(moyennes.stream().mapToDouble(Double::doubleValue).average().orElse(0)),
                moyennes.stream().min(Double::compare).orElse(null), moyennes.stream().max(Double::compare).orElse(null),
                (int) moyennes.stream().filter(r::admis).count(), rep, r.seuilAdmission(), r.echelle());
        return new Conseil(lignes, s, !avis.isEmpty());
    }

    /** Distinction proposée : selon la moyenne, mais la conduite prime (pas de félicitations avec un avertissement). */
    static Distinction proposer(Double moyenne, List<Incident> incidents, BaremeService.Regles r) {
        Set<Sanction> s = incidents.stream().map(Incident::getSanction).filter(Objects::nonNull).collect(Collectors.toSet());
        if (s.contains(Sanction.BLAME) || s.contains(Sanction.EXCLUSION_TEMPORAIRE) || s.contains(Sanction.CONSEIL_DISCIPLINE)) {
            return Distinction.BLAME_CONDUITE;
        }
        if (s.contains(Sanction.AVERTISSEMENT)) {
            return Distinction.AVERTISSEMENT_CONDUITE;
        }
        // Seuils du barème (échelle de l'établissement) ; blâme travail à 3/4 du seuil d'avertissement
        if (moyenne == null) return Distinction.AUCUNE;
        if (moyenne >= r.seuilMention3()) return Distinction.FELICITATIONS;
        if (moyenne >= r.seuilMention2()) return Distinction.ENCOURAGEMENTS;
        if (moyenne >= r.seuilMention1()) return Distinction.TABLEAU_HONNEUR;
        if (moyenne < r.seuilAvertissement() * 0.75) return Distinction.BLAME_TRAVAIL;
        if (moyenne < r.seuilAvertissement()) return Distinction.AVERTISSEMENT_TRAVAIL;
        return Distinction.AUCUNE;
    }

    @Transactional
    public int enregistrer(Long classeId, Trimestre periode, Map<Long, Distinction> distinctions, Map<Long, String> appreciations) {
        AnneeScolaire annee = anneeService.courante().orElseThrow(() -> new IllegalStateException("Aucune année en cours."));
        int ordre = periode.ordinal() + 1;
        var existants = avisRepository.findByAnneeAndPeriodeAndEleveIdIn(annee, ordre, distinctions.keySet()).stream()
                .collect(Collectors.toMap(a -> a.getEleve().getId(), a -> a));
        int n = 0;
        for (var e : distinctions.entrySet()) {
            var eleve = eleveRepository.findById(e.getKey()).orElse(null);
            if (eleve == null || eleve.getClasse() == null || !eleve.getClasse().getId().equals(classeId) || e.getValue() == null) {
                continue;
            }
            AvisConseil a = existants.getOrDefault(e.getKey(), AvisConseil.builder().eleve(eleve).annee(annee).periode(ordre).build());
            a.setDistinction(e.getValue());
            String app = appreciations.get(e.getKey());
            a.setAppreciation(app == null || app.isBlank() ? null : (app.length() > 400 ? app.substring(0, 400) : app.trim()));
            a.setDecideLe(LocalDateTime.now());
            avisRepository.save(a);
            n++;
        }
        return n;
    }
}
