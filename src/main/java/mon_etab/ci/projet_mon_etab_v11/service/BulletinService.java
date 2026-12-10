package mon_etab.ci.projet_mon_etab_v11.service;

import mon_etab.ci.projet_mon_etab_v11.enums.Distinction;
import mon_etab.ci.projet_mon_etab_v11.entity.AvisConseil;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.*;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.enums.DecisionFinAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Bulletins de notes : moyennes par matière (ramenées sur 20), coefficients de la classe,
 * moyenne générale pondérée, rangs, statistiques de classe, absences, mention et appréciation.
 */
@Service
@RequiredArgsConstructor
public class BulletinService {

    private final mon_etab.ci.projet_mon_etab_v11.repository.AvisConseilRepository avisConseilRepository;

    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final MatiereClasseRepository matiereClasseRepository;
    private final NoteEvaluationRepository noteEvaluationRepository;
    private final AbsenceRepository absenceRepository;
    private final CoursRepository coursRepository;
    private final ScolariteRepository scolariteRepository;
    private final AnneeScolaireRepository anneeRepository;
    private final CalendrierScolaire calendrier;
    private final BaremeService baremeService;

    public record LigneMatiere(String matiere, String enseignant, double coefficient, Double moyenne, Double points,
                               Integer rang, Double moyenneClasse, Double min, Double max, String appreciation, int nbNotes, String ue) {}

    /** Unité d'enseignement (LMD) : moyenne, crédits et résultat (Acquise, Compensée, Non acquise). */
    public record LigneUE(String code, String intitule, int credits, Double moyenne, String resultat) {}

    public record Bulletin(Long eleveId, String nom, String prenom, String matricule, LocalDate dateNaissance, String lieuNaissance,
                           String sexe, String photoPath, boolean redoublant,
                           Long classeId, String classe, int effectif, Trimestre periode, String libellePeriode, String annee,
                           List<LigneMatiere> lignes, double totalCoefficients, Double totalPoints,
                           Double moyenne, Integer rang, Double moyenneClasse, Double minClasse, Double maxClasse,
                           long absencesJustifiees, long absencesNonJustifiees, long retards,
                           String mention, String appreciation,
                           Map<String, Double> moyennesPeriodes, Double moyenneAnnuelle, Integer rangAnnuel, String decision,
                           int echelle, boolean afficherRang, boolean lmd, List<LigneUE> ues, Integer creditsAcquis, Integer creditsTotal,
                           String resultatPeriode) {
        public boolean derniere() {
            return moyenneAnnuelle != null;
        }
    }

    /** Bulletins de toute une classe pour une période (rangs calculés sur la classe). */
    @Transactional(readOnly = true)
    public List<Bulletin> bulletinsClasse(Long classeId, Trimestre periode) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable."));
        List<Eleve> eleves = eleveRepository.findByClasse(classe).stream()
                .sorted(Comparator.comparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (calendrier.periode(periode) == null) {
            throw new IllegalArgumentException("Cette période n'existe pas cette année.");
        }
        BaremeService.Regles r = baremeService.regles();
        Calcul calc = calculer(classe, eleves, periode);

        // Récapitulatif des périodes et moyenne annuelle sur la dernière période
        boolean derniere = periode.ordinal() == calendrier.getNombrePeriodes() - 1;
        Map<Trimestre, Calcul> parPeriode = new EnumMap<>(Trimestre.class);
        for (var p : calendrier.getPeriodes()) {
            if (p.ordre() <= periode.ordinal() + 1) {
                parPeriode.put(p.trimestre(), p.trimestre() == periode ? calc : calculer(classe, eleves, p.trimestre()));
            }
        }
        Map<Long, Double> annuelles = derniere ? moyennesAnnuelles(eleves, parPeriode.values()) : Map.of();
        Map<Long, Integer> rangsAnnuels = rangs(annuelles);
        var annee = anneeRepository.findById(Optional.ofNullable(calendrier.getAnnee().id()).orElse(-1L)).orElse(null);

        // Décisions du conseil de classe (distinction et appréciation), si le conseil s'est tenu
        Map<Long, AvisConseil> avis = new HashMap<>();
        if (annee != null && !eleves.isEmpty()) {
            avisConseilRepository.findByAnneeAndPeriodeAndEleveIdIn(annee, periode.ordinal() + 1, eleves.stream().map(Eleve::getId).toList())
                    .forEach(x -> avis.put(x.getEleve().getId(), x));
        }

        List<Bulletin> resultat = new ArrayList<>();
        for (Eleve e : eleves) {
            AvisConseil conseil = avis.get(e.getId());
            Map<String, Double> recap = new LinkedHashMap<>();
            parPeriode.forEach((t, c) -> recap.put(calendrier.libelle(t), c.generales.get(e.getId())));
            Double m = calc.generales.get(e.getId());
            String decision = null;
            if (derniere && annee != null) {
                decision = scolariteRepository.findByEleveAndAnnee(e, annee)
                        .map(Scolarite::getDecision).map(DecisionFinAnnee::getLibelle).orElse(null);
            }
            var bornes = calendrier.bornes(periode);
            var abs = absenceRepository.findByEleve(e).stream()
                    .filter(a -> a.getDate() != null && !a.getDate().isBefore(bornes[0]) && !a.getDate().isAfter(bornes[1])).toList();
            List<LigneMatiere> lignes = calc.lignes.get(e.getId()).stream().map(l -> new LigneMatiere(l.matiere(), l.enseignant(), l.coefficient(),
                    r.versEchelle(l.moyenne()), r.versEchelle(l.points()), l.rang(), r.versEchelle(l.moyenneClasse()), r.versEchelle(l.min()),
                    r.versEchelle(l.max()), l.appreciation(), l.nbNotes(), l.ue())).toList();
            Map<String, Double> recapEchelle = new LinkedHashMap<>();
            recap.forEach((k, v) -> recapEchelle.put(k, r.versEchelle(v)));
            List<LigneUE> ues = calc.ues.getOrDefault(e.getId(), List.of()).stream()
                    .map(u -> new LigneUE(u.code(), u.intitule(), u.credits(), r.versEchelle(u.moyenne()), u.resultat())).toList();
            int[] cr = calc.credits.get(e.getId());
            resultat.add(new Bulletin(e.getId(), e.getNom(), e.getPrenom(), e.getMatricule() != null ? e.getMatricule() : e.getEleveCode(),
                    e.getDateNaissance(), e.getLieuNaissance(), e.getSexe(), e.getPhotoPath(), redoublant(e),
                    classe.getId(), classe.getNom(), eleves.size(), periode, calendrier.libelle(periode), calendrier.getLibelleAnnee(),
                    lignes, calc.totalCoef.get(e.getId()), r.versEchelle(calc.points.get(e.getId())),
                    r.versEchelle(m), calc.rangs.get(e.getId()), r.versEchelle(calc.moyenneClasse), r.versEchelle(calc.min), r.versEchelle(calc.max),
                    abs.stream().filter(a -> a.getType() == AbsenceType.ABSENCE && a.getStatut() == AbsenceStatus.JUSTIFIED).count(),
                    abs.stream().filter(a -> a.getType() == AbsenceType.ABSENCE && a.getStatut() != AbsenceStatus.JUSTIFIED).count(),
                    abs.stream().filter(a -> a.getType() == AbsenceType.LATE).count(),
                    conseil != null ? (conseil.getDistinction() == Distinction.AUCUNE ? null : conseil.getDistinction().getLibelle()) : r.mention(r.versEchelle(m)),
                    conseil != null && conseil.getAppreciation() != null && !conseil.getAppreciation().isBlank()
                            ? conseil.getAppreciation() : appreciationGenerale(m, calendrier.getNomPeriode()),
                    recapEchelle, r.versEchelle(annuelles.get(e.getId())), rangsAnnuels.get(e.getId()), decision,
                    r.echelle(), r.afficherRang(), r.lmd(), ues, cr != null ? cr[0] : null, cr != null ? cr[1] : null, calc.resultats.get(e.getId())));
        }
        return resultat;
    }

    @Transactional(readOnly = true)
    public Bulletin bulletin(Long eleveId, Trimestre periode) {
        Eleve e = eleveRepository.findById(eleveId).orElseThrow(() -> new IllegalArgumentException("Élève introuvable."));
        if (e.getClasse() == null) {
            throw new IllegalStateException("L'élève n'est inscrit dans aucune classe.");
        }
        return bulletinsClasse(e.getClasse().getId(), periode).stream()
                .filter(b -> b.eleveId().equals(eleveId)).findFirst().orElseThrow();
    }

    /** Moyennes annuelles pondérées de la classe (moyenne des moyennes générales de chaque période notée). */
    @Transactional(readOnly = true)
    public Map<Long, Double> moyennesAnnuelles(Long classeId) {
        Classe classe = classeRepository.findById(classeId).orElseThrow(() -> new IllegalArgumentException("Classe introuvable."));
        List<Eleve> eleves = eleveRepository.findByClasse(classe);
        List<Calcul> calculs = calendrier.getPeriodes().stream().map(p -> calculer(classe, eleves, p.trimestre())).toList();
        BaremeService.Regles r = baremeService.regles();
        Map<Long, Double> res = new HashMap<>();
        moyennesAnnuelles(eleves, calculs).forEach((id, v) -> res.put(id, r.versEchelle(v)));
        return res;
    }

    // ── Calcul ───────────────────────────────────────────────────────────────────────────────

    private record Calcul(Map<Long, List<LigneMatiere>> lignes, Map<Long, Double> generales, Map<Long, Integer> rangs,
                          Map<Long, Double> totalCoef, Map<Long, Double> points,
                          Double moyenneClasse, Double min, Double max,
                          Map<Long, List<LigneUE>> ues, Map<Long, int[]> credits, Map<Long, String> resultats) {}

    private Calcul calculer(Classe classe, List<Eleve> eleves, Trimestre periode) {
        LocalDate[] bornes = calendrier.bornes(periode);
        // Coefficients de la classe (1 par défaut pour une matière notée sans coefficient)
        Map<Long, MatiereClasse> coefs = matiereClasseRepository.findByClasse(classe).stream()
                .collect(Collectors.toMap(mc -> mc.getMatiere().getId(), mc -> mc, (a, b) -> a));
        Map<Long, String> enseignants = new HashMap<>();
        coursRepository.findByClasseOrderByJourAscHeureDebutAsc(classe).forEach(c -> {
            if (c.getMatiere() != null && c.getEnseignant() != null) {
                enseignants.putIfAbsent(c.getMatiere().getId(), c.getEnseignant().getPrenom().charAt(0) + ". " + c.getEnseignant().getNom());
            }
        });

        // Moyenne de chaque élève dans chaque matière
        Map<Long, Map<Long, double[]>> parEleve = new HashMap<>(); // [somme, nombre]
        Set<Matiere> matieres = new TreeSet<>(Comparator.comparing((Matiere m) -> ordre(coefs.get(m.getId()))).thenComparing(Matiere::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Matiere::getId));
        coefs.values().forEach(mc -> matieres.add(mc.getMatiere()));
        for (Eleve e : eleves) {
            Map<Long, double[]> m = new HashMap<>();
            if (bornes[0].isAfter(bornes[1])) {
                parEleve.put(e.getId(), m);
                continue;
            }
            for (NoteEvaluation n : noteEvaluationRepository.findByEleveAndPeriode(e, bornes[0], bornes[1])) {
                if (n.getStatut() != NoteEvaluation.StatutNote.NOTEE || n.getNoteObtenue() == null || n.getEvaluation().getMatiere() == null) {
                    continue;
                }
                double max = n.getNoteMax() != null && n.getNoteMax().doubleValue() > 0 ? n.getNoteMax().doubleValue() : 20;
                Matiere mat = n.getEvaluation().getMatiere();
                matieres.add(mat);
                double[] acc = m.computeIfAbsent(mat.getId(), k -> new double[2]);
                acc[0] += n.getNoteObtenue().doubleValue() * 20 / max;
                acc[1]++;
            }
            parEleve.put(e.getId(), m);
        }

        // Statistiques de classe par matière
        Map<Long, Map<Long, Double>> moyMatiere = new HashMap<>(); // matière → élève → moyenne
        for (Matiere mat : matieres) {
            Map<Long, Double> mm = new HashMap<>();
            parEleve.forEach((id, m) -> {
                double[] acc = m.get(mat.getId());
                if (acc != null && acc[1] > 0) {
                    mm.put(id, arrondi(acc[0] / acc[1]));
                }
            });
            moyMatiere.put(mat.getId(), mm);
        }

        Map<Long, List<LigneMatiere>> lignes = new HashMap<>();
        Map<Long, Double> generales = new HashMap<>(), totalCoef = new HashMap<>(), points = new HashMap<>();
        for (Eleve e : eleves) {
            List<LigneMatiere> ls = new ArrayList<>();
            double sCoef = 0, sPoints = 0, sCoefNotes = 0;
            for (Matiere mat : matieres) {
                double coef = Optional.ofNullable(coefs.get(mat.getId())).map(MatiereClasse::getCoefficient).filter(c -> c > 0).orElse(1.0);
                Map<Long, Double> mm = moyMatiere.get(mat.getId());
                Double moy = mm.get(e.getId());
                Collection<Double> toutes = mm.values();
                int nb = (int) Optional.ofNullable(parEleve.get(e.getId()).get(mat.getId())).map(a -> a[1]).orElse(0.0).doubleValue();
                ls.add(new LigneMatiere(mat.getNom(), enseignants.get(mat.getId()), coef, moy,
                        moy != null ? arrondi(moy * coef) : null, moy != null ? rangs(mm).get(e.getId()) : null,
                        toutes.isEmpty() ? null : arrondi(toutes.stream().mapToDouble(Double::doubleValue).average().orElse(0)),
                        toutes.isEmpty() ? null : Collections.min(toutes), toutes.isEmpty() ? null : Collections.max(toutes),
                        appreciation(moy), nb, ueDe(coefs.get(mat.getId()), mat)));
                sCoef += coef;
                if (moy != null) {
                    sPoints += moy * coef;
                    sCoefNotes += coef;
                }
            }
            lignes.put(e.getId(), ls);
            totalCoef.put(e.getId(), sCoef);
            points.put(e.getId(), sCoefNotes > 0 ? arrondi(sPoints) : null);
            generales.put(e.getId(), sCoefNotes > 0 ? arrondi(sPoints / sCoefNotes) : null);
        }

        // Système LMD : moyenne par UE, pondérée par les crédits ; validation et compensation
        Map<Long, List<LigneUE>> ues = new HashMap<>();
        Map<Long, int[]> credits = new HashMap<>();
        Map<Long, String> resultats = new HashMap<>();
        BaremeService.Regles r = baremeService.regles();
        if (r.lmd()) {
            int ordre = periode.ordinal() + 1;
            Map<String, UniteEnseignement> unites = new LinkedHashMap<>();
            coefs.values().stream().map(MatiereClasse::getUe).filter(Objects::nonNull)
                    .sorted(Comparator.comparing((UniteEnseignement u) -> u.getPeriode() == null ? 0 : u.getPeriode()).thenComparing(UniteEnseignement::getCode))
                    .forEach(u -> unites.putIfAbsent(u.getCode(), u));
            for (Eleve e : eleves) {
                List<LigneMatiere> ls = new ArrayList<>(lignes.get(e.getId()));
                // Matières d'une UE d'un autre semestre : hors de ce relevé
                ls.removeIf(l -> { UniteEnseignement u = unites.get(l.ue()); return u != null && u.getPeriode() != null && u.getPeriode() != ordre; });
                List<String> ordreUe = new ArrayList<>(unites.keySet());
                ls.sort(Comparator.comparing((LigneMatiere l) -> ordreUe.contains(l.ue()) ? ordreUe.indexOf(l.ue()) : Integer.MAX_VALUE));
                lignes.put(e.getId(), ls);
                Map<String, List<LigneMatiere>> parUe = new LinkedHashMap<>();
                ls.forEach(l -> parUe.computeIfAbsent(l.ue(), k -> new ArrayList<>()).add(l));
                double seuil = r.sur20(r.seuilAdmission());
                Double elim = r.sur20(r.noteEliminatoire());
                List<Object[]> calc = new ArrayList<>(); // code, intitulé, crédits, moyenne
                double sCred = 0, sPts = 0;
                int total = 0;
                for (var en : parUe.entrySet()) {
                    UniteEnseignement u = unites.get(en.getKey());
                    double sc = 0, sp = 0;
                    for (LigneMatiere l : en.getValue()) {
                        if (l.moyenne() != null) { sp += l.moyenne() * l.coefficient(); sc += l.coefficient(); }
                    }
                    int cred = u != null ? u.getCredits() : (int) Math.max(1, Math.round(en.getValue().get(0).coefficient()));
                    Double moy = sc > 0 ? arrondi(sp / sc) : null;
                    calc.add(new Object[]{en.getKey(), u != null ? u.getIntitule() : en.getValue().get(0).matiere(), cred, moy});
                    total += cred;
                    if (moy != null) { sPts += moy * cred; sCred += cred; }
                }
                Double gen = sCred > 0 ? arrondi(sPts / sCred) : null;
                boolean toutesNotees = calc.stream().allMatch(c -> c[3] != null);
                boolean toutesAcquises = calc.stream().allMatch(c -> c[3] != null && (Double) c[3] >= seuil - 1e-9);
                boolean aucuneEliminatoire = elim == null || calc.stream().noneMatch(c -> c[3] != null && (Double) c[3] < elim);
                boolean valide = gen != null && toutesNotees && gen >= seuil - 1e-9 && (toutesAcquises || (r.compensation() && aucuneEliminatoire));
                int acquis = 0;
                List<LigneUE> lu = new ArrayList<>();
                for (Object[] c : calc) {
                    Double moy = (Double) c[3];
                    int cred = (Integer) c[2];
                    String res = moy == null ? "Non évaluée" : moy >= seuil - 1e-9 ? "Acquise" : valide ? "Compensée" : "Non acquise";
                    if (moy != null && (moy >= seuil - 1e-9 || valide)) acquis += cred;
                    lu.add(new LigneUE((String) c[0], (String) c[1], cred, moy, res));
                }
                ues.put(e.getId(), lu);
                credits.put(e.getId(), new int[]{acquis, total});
                String nom = calendrier.getNomPeriode();
                resultats.put(e.getId(), gen == null ? null : (valide ? nom.substring(0, 1).toUpperCase() + nom.substring(1) + " validé"
                        : nom.substring(0, 1).toUpperCase() + nom.substring(1) + " non validé"));
                generales.put(e.getId(), gen);
                totalCoef.put(e.getId(), (double) total);
                points.put(e.getId(), sCred > 0 ? arrondi(sPts) : null);
            }
        }
        List<Double> connues = generales.values().stream().filter(Objects::nonNull).toList();
        return new Calcul(lignes, generales, rangs(generales), totalCoef, points,
                connues.isEmpty() ? null : arrondi(connues.stream().mapToDouble(Double::doubleValue).average().orElse(0)),
                connues.isEmpty() ? null : Collections.min(connues), connues.isEmpty() ? null : Collections.max(connues),
                ues, credits, resultats);
    }

    /** Code de l'UE d'une matière ; à défaut, la matière forme sa propre unité. */
    private static String ueDe(MatiereClasse mc, Matiere mat) {
        return mc != null && mc.getUe() != null ? mc.getUe().getCode() : mat.getNom();
    }

    private static Map<Long, Double> moyennesAnnuelles(List<Eleve> eleves, Collection<Calcul> calculs) {
        Map<Long, Double> res = new HashMap<>();
        for (Eleve e : eleves) {
            List<Double> ms = calculs.stream().map(c -> c.generales.get(e.getId())).filter(Objects::nonNull).toList();
            res.put(e.getId(), ms.isEmpty() ? null : arrondi(ms.stream().mapToDouble(Double::doubleValue).average().orElse(0)));
        }
        return res;
    }

    private boolean redoublant(Eleve e) {
        return scolariteRepository.findByEleveIdOrderByAnneeDateDebutDesc(e.getId()).stream()
                .filter(s -> s.getAnnee().getId() != null && !s.getAnnee().getId().equals(calendrier.getAnnee().id()))
                .findFirst().map(s -> s.getDecision() == DecisionFinAnnee.REDOUBLE).orElse(false);
    }

    private static int ordre(MatiereClasse mc) {
        if (mc == null || mc.getImportance() == null) {
            return 1;
        }
        return switch (mc.getImportance()) {
            case "PRINCIPALE" -> 0;
            case "OPTIONNELLE" -> 2;
            default -> 1;
        };
    }

    /** Rang avec ex aequo (1, 2, 2, 4…) ; les valeurs nulles ne sont pas classées. */
    public static Map<Long, Integer> rangs(Map<Long, Double> valeurs) {
        List<Double> triees = valeurs.values().stream().filter(Objects::nonNull).sorted(Comparator.reverseOrder()).toList();
        Map<Long, Integer> r = new HashMap<>();
        valeurs.forEach((id, v) -> {
            if (v != null) {
                r.put(id, triees.indexOf(v) + 1);
            }
        });
        return r;
    }

    static double arrondi(double v) {
        return Math.round(v * 100) / 100.0;
    }

    public static String appreciation(Double m) {
        if (m == null) return "Non évalué";
        if (m >= 18) return "Excellent";
        if (m >= 16) return "Très bien";
        if (m >= 14) return "Bien";
        if (m >= 12) return "Assez bien";
        if (m >= 10) return "Passable";
        if (m >= 8) return "Insuffisant";
        return "Très insuffisant";
    }

    public static String mention(Double m) {
        if (m == null) return null;
        if (m >= 16) return "Félicitations";
        if (m >= 14) return "Encouragements";
        if (m >= 12) return "Tableau d'honneur";
        if (m < 8) return "Avertissement travail";
        return null;
    }

    static String appreciationGenerale(Double m, String periode) {
        if (m == null) return "Pas de note sur ce " + periode + ".";
        if (m >= 16) return "Excellent " + periode + ". Continuez ainsi.";
        if (m >= 14) return "Très bon " + periode + ". Bon travail.";
        if (m >= 12) return "Bon " + periode + ". Des efforts récompensés.";
        if (m >= 10) return "Résultats justes. Doit fournir plus d'efforts.";
        if (m >= 8) return "Résultats insuffisants. Travail sérieux exigé.";
        return "Résultats très insuffisants. Ressaisissement indispensable.";
    }
}
