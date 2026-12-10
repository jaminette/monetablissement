package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.ClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereClasseDTO;
import mon_etab.ci.projet_mon_etab_v11.dto.MatiereDTO;
import mon_etab.ci.projet_mon_etab_v11.entity.Filiere;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.FiliereRepository;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

/** Espace Direction (Angular) : classes, matières et coefficients, filières. */
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class PedagogieWebController {

    private final ClasseService classeService;
    private final ClasseRepository classeRepository;
    private final MatiereService matiereService;
    private final MatiereClasseService matiereClasseService;
    private final FiliereRepository filiereRepository;
    private final ParametresService parametres;
    private final JournalService journal;

    // ---------- Classes ----------

    public record EleveCourt(Long id, String prenom, String nom) {}

    public record Classe(Long id, String nom, Long filiereId, String filiereNom, String filiereCode, String niveau, List<EleveCourt> eleves) {}

    public record SaisieClasse(String nom, Long filiereId, String niveau) {}

    public record ContexteClasses(boolean filieresObligatoires, List<Filiere_> filieres, List<Classe> classes) {}

    public record Filiere_(Long id, String nom, String code) {}

    private static Classe classe(ClasseDTO c) {
        var eleves = c.getEleves() == null ? List.<EleveCourt>of() : c.getEleves().stream()
                .map(e -> new EleveCourt(e.getId(), e.getPrenom(), e.getNom()))
                .sorted(Comparator.comparing((EleveCourt e) -> Objects.toString(e.nom(), ""), String.CASE_INSENSITIVE_ORDER)).toList();
        return new Classe(c.getId(), c.getNom(), c.getFiliereId(), c.getFiliereNom(), c.getFiliereCode(), c.getNiveau(), eleves);
    }

    @GetMapping("/classes/detail")
    public ContexteClasses classes() {
        var classes = classeService.getAllClasses().stream().map(PedagogieWebController::classe)
                .sorted(Comparator.comparing(Classe::nom, String.CASE_INSENSITIVE_ORDER)).toList();
        return new ContexteClasses(parametres.filieresObligatoires(), filieresCourtes(), classes);
    }

    @GetMapping("/classes/{id}")
    public Classe classe(@PathVariable Long id) {
        return classe(classeService.getClasseById(id));
    }

    @PostMapping("/classes")
    public Classe creerClasse(@RequestBody SaisieClasse s) {
        var dto = ClasseDTO.builder().build();
        remplir(dto, s);
        var cree = classeService.addClasse(dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Classe « " + dto.getNom() + " » créée");
        return cree == null ? null : classe(cree);
    }

    @PutMapping("/classes/{id}")
    public Classe modifierClasse(@PathVariable Long id, @RequestBody SaisieClasse s) {
        var dto = classeService.getClasseById(id);
        remplir(dto, s);
        classeService.updateClasse(id, dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Classe « " + dto.getNom() + " » modifiée");
        return classe(classeService.getClasseById(id));
    }

    @DeleteMapping("/classes/{id}")
    @Transactional
    public void supprimerClasse(@PathVariable Long id) {
        var c = classeRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
        int n = c.getEleves() == null ? 0 : c.getEleves().size();
        if (n > 0) {
            throw new IllegalStateException("Impossible de supprimer « " + c.getNom() + " » : " + n + " " + parametres.libelleEleve().toLowerCase(Locale.FRENCH)
                    + "(s) y sont inscrits. Changez-les de classe d'abord.");
        }
        classeRepository.delete(c);
        classeRepository.flush();
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Classe « " + c.getNom() + " » supprimée");
    }

    private void remplir(ClasseDTO dto, SaisieClasse s) {
        if (s == null || !StringUtils.hasText(s.nom())) throw new IllegalArgumentException("Le nom de la classe est obligatoire.");
        if (parametres.filieresObligatoires() && s.filiereId() == null) throw new IllegalArgumentException("Choisissez la filière de la classe.");
        dto.setNom(s.nom().trim());
        dto.setFiliereId(s.filiereId());
        dto.setNiveau(StringUtils.hasText(s.niveau()) ? s.niveau().trim() : null);
    }

    // ---------- Matières et coefficients ----------

    public record Matiere(Long id, String nom) {}

    public record Matieres(List<Matiere> matieres, List<Filiere_> classes, Map<String, Double> coefficients) {}

    public record SaisieMatiere(String nom) {}

    public record Coefficient(Double coefficient) {}

    @GetMapping("/matieres")
    public Matieres matieres() {
        var matieres = matiereService.getAllMatieres().stream().map(m -> new Matiere(m.getId(), m.getNom()))
                .sorted(Comparator.comparing(Matiere::nom, String.CASE_INSENSITIVE_ORDER)).toList();
        var classes = classeService.getAllClasses().stream().map(c -> new Filiere_(c.getId(), c.getNom(), null))
                .sorted(Comparator.comparing(Filiere_::nom, String.CASE_INSENSITIVE_ORDER)).toList();
        Map<String, Double> coef = new HashMap<>();
        for (MatiereClasseDTO mc : matiereClasseService.getAllMatiereClasses()) {
            if (mc.getMatiere() != null && mc.getClasse() != null && mc.getCoefficient() != null) {
                coef.put(mc.getMatiere().getId() + "-" + mc.getClasse().getId(), mc.getCoefficient());
            }
        }
        return new Matieres(matieres, classes, coef);
    }

    @PostMapping("/matieres")
    public Matiere creerMatiere(@RequestBody SaisieMatiere s) {
        String nom = nomMatiere(s);
        var m = matiereService.addMatiere(MatiereDTO.builder().nom(nom).build());
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Matière « " + nom + " » créée");
        return m == null ? null : new Matiere(m.getId(), m.getNom());
    }

    @PutMapping("/matieres/{id}")
    public Matiere modifierMatiere(@PathVariable Long id, @RequestBody SaisieMatiere s) {
        var dto = matiereService.getMatiereById(id);
        String ancien = dto.getNom();
        dto.setNom(nomMatiere(s));
        matiereService.updateMatiere(id, dto);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Matière « " + ancien + " » renommée en « " + dto.getNom() + " »");
        return new Matiere(id, dto.getNom());
    }

    @DeleteMapping("/matieres/{id}")
    public void supprimerMatiere(@PathVariable Long id) {
        var dto = matiereService.getMatiereById(id);
        matiereService.deleteMatiere(id);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Matière « " + dto.getNom() + " » supprimée");
    }

    @PutMapping("/matieres/{matiereId}/classes/{classeId}/coefficient")
    public Coefficient coefficient(@PathVariable Long matiereId, @PathVariable Long classeId, @RequestBody Coefficient c) {
        if (c == null || c.coefficient() == null || c.coefficient() < 0 || c.coefficient() > 20) {
            throw new IllegalArgumentException("Le coefficient doit être compris entre 0 et 20.");
        }
        matiereClasseService.definirCoefficient(matiereId, classeId, c.coefficient());
        journal.noter(DomaineJournal.NOTES, "Changement de coefficient", "matière " + matiereId + ", classe " + classeId + " · coefficient=" + c.coefficient());
        return c;
    }

    private static String nomMatiere(SaisieMatiere s) {
        if (s == null || !StringUtils.hasText(s.nom())) throw new IllegalArgumentException("Le nom de la matière est obligatoire.");
        return s.nom().trim();
    }

    // ---------- Filières ----------

    public record LigneFiliere(Long id, String nom, String code, String departement, String cycle, Integer dureeAnnees, String description,
                               List<String> classes) {}

    private List<Filiere_> filieresCourtes() {
        return filiereRepository.findAllByOrderByNomAsc().stream().map(f -> new Filiere_(f.getId(), f.getNom(), f.getCode())).toList();
    }

    private static LigneFiliere ligne(Filiere f) {
        return new LigneFiliere(f.getId(), f.getNom(), f.getCode(), f.getDepartement(), f.getCycle(), f.getDureeAnnees(), f.getDescription(),
                f.getClasses() == null ? List.of() : f.getClasses().stream().map(c -> c.getNom()).sorted(String.CASE_INSENSITIVE_ORDER).toList());
    }

    @GetMapping("/filieres")
    @Transactional(readOnly = true)
    public List<LigneFiliere> filieres() {
        return filiereRepository.findAllByOrderByNomAsc().stream().map(PedagogieWebController::ligne).toList();
    }

    @GetMapping("/filieres/{id}")
    @Transactional(readOnly = true)
    public LigneFiliere filiere(@PathVariable Long id) {
        return ligne(filiereRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Filière introuvable.")));
    }

    @PostMapping("/filieres")
    @Transactional
    public LigneFiliere creerFiliere(@RequestBody LigneFiliere s) {
        return enregistrer(new Filiere(), s, true);
    }

    @PutMapping("/filieres/{id}")
    @Transactional
    public LigneFiliere modifierFiliere(@PathVariable Long id, @RequestBody LigneFiliere s) {
        var f = filiereRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Filière introuvable."));
        return enregistrer(f, s, false);
    }

    @DeleteMapping("/filieres/{id}")
    @Transactional
    public void supprimerFiliere(@PathVariable Long id) {
        var f = filiereRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Filière introuvable."));
        if (!f.getClasses().isEmpty()) {
            throw new IllegalStateException("Impossible de supprimer « " + f.getNom() + " » : " + f.getClasses().size()
                    + " classe(s) y sont rattachées. Déplacez-les ou supprimez-les d'abord.");
        }
        filiereRepository.delete(f);
        journal.noter(DomaineJournal.SCOLARITE, "Suppression", "Filière « " + f.getNom() + " » supprimée");
    }

    private LigneFiliere enregistrer(Filiere f, LigneFiliere s, boolean creation) {
        if (s == null || !StringUtils.hasText(s.nom())) throw new IllegalArgumentException("Le nom de la filière est obligatoire.");
        if (s.dureeAnnees() != null && (s.dureeAnnees() < 1 || s.dureeAnnees() > 10)) throw new IllegalArgumentException("La durée doit être comprise entre 1 et 10 ans.");
        f.setNom(s.nom().trim());
        f.setCode(StringUtils.hasText(s.code()) ? s.code().trim().toUpperCase(Locale.ROOT) : null);
        f.setDepartement(StringUtils.hasText(s.departement()) ? s.departement().trim() : null);
        f.setCycle(StringUtils.hasText(s.cycle()) ? s.cycle().trim() : null);
        f.setDureeAnnees(s.dureeAnnees());
        f.setDescription(StringUtils.hasText(s.description()) ? s.description().trim() : null);
        var e = filiereRepository.save(f);
        journal.noter(DomaineJournal.SCOLARITE, "Création ou modification", "Filière « " + e.getNom() + " » " + (creation ? "créée" : "modifiée"));
        return ligne(e);
    }
}
