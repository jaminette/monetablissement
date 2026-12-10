package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Bareme;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.entity.MatiereClasse;
import mon_etab.ci.projet_mon_etab_v11.entity.UniteEnseignement;
import mon_etab.ci.projet_mon_etab_v11.enums.StyleMention;
import mon_etab.ci.projet_mon_etab_v11.enums.SystemeNotation;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UniteEnseignementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.BaremeService;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

/** Direction : barème de notation et unités d'enseignement (LMD). */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
public class DirigeantBaremeController {

    private final BaremeService baremeService;
    private final ParametresService parametres;
    private final ClasseRepository classeRepository;
    private final MatiereClasseRepository matiereClasseRepository;
    private final UniteEnseignementRepository ueRepository;

    @GetMapping("/bareme")
    public String bareme(Model model) {
        TypeEtablissement type = parametres.type();
        model.addAttribute("b", baremeService.formulaire());
        model.addAttribute("type", type);
        model.addAttribute("recommande", BaremeService.recommande(type));
        model.addAttribute("personnalise", baremeService.personnalise());
        model.addAttribute("systemes", SystemeNotation.values());
        model.addAttribute("styles", StyleMention.values());
        model.addAttribute("classes", classeRepository.findAll().stream().sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList());
        return "dirigeant/bareme";
    }

    @PostMapping("/bareme")
    public String enregistrer(@ModelAttribute Bareme saisie, @RequestParam(required = false) String eliminatoire) {
        try {
            saisie.setNoteEliminatoire(eliminatoire == null || eliminatoire.isBlank() ? null : Double.valueOf(eliminatoire.replace(',', '.')));
            baremeService.enregistrer(saisie);
            return Redirections.message("/dirigeant/bareme", "success", "Barème enregistré : il s'applique aux bulletins, conseils de classe et passages.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/bareme", "error", e.getMessage());
        }
    }

    @PostMapping("/bareme/retablir")
    public String retablir() {
        baremeService.retablir();
        return Redirections.message("/dirigeant/bareme", "success", "Barème recommandé rétabli.");
    }

    // ── Unités d'enseignement d'une classe ───────────────────────────────────────────────────

    @GetMapping("/classes/{id}/ues")
    @Transactional(readOnly = true)
    public String ues(@PathVariable Long id, Model model) {
        Classe c = classe(id);
        model.addAttribute("classe", c);
        model.addAttribute("ues", ueRepository.findByClasseIdOrderByPeriodeAscCodeAsc(id));
        model.addAttribute("matieres", matiereClasseRepository.findByClasse(c).stream()
                .sorted(Comparator.comparing(mc -> mc.getMatiere().getNom(), String.CASE_INSENSITIVE_ORDER)).toList());
        return "dirigeant/ues";
    }

    @PostMapping("/classes/{id}/ues")
    public String creerUe(@PathVariable Long id, @RequestParam String code, @RequestParam String intitule,
                          @RequestParam int credits, @RequestParam(required = false) Integer periode) {
        String retour = "/dirigeant/classes/" + id + "/ues";
        try {
            Classe c = classe(id);
            String cd = code == null ? "" : code.trim().toUpperCase(Locale.FRENCH);
            if (cd.isEmpty() || intitule == null || intitule.isBlank()) {
                throw new IllegalArgumentException("Le code et l'intitulé sont obligatoires.");
            }
            if (credits < 1 || credits > 60) {
                throw new IllegalArgumentException("Une UE vaut entre 1 et 60 crédits.");
            }
            if (ueRepository.existsByClasseIdAndCodeIgnoreCase(id, cd)) {
                throw new IllegalArgumentException("Le code " + cd + " existe déjà dans cette classe.");
            }
            ueRepository.save(UniteEnseignement.builder().classe(c).code(cd).intitule(intitule.trim()).credits(credits).periode(periode).build());
            return Redirections.message(retour, "success", "UE " + cd + " créée : rattachez-lui ses matières.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    @PostMapping("/classes/{id}/ues/affecter")
    @Transactional
    public String affecter(@PathVariable Long id, @RequestParam Map<String, String> champs) {
        Classe c = classe(id);
        Map<Long, UniteEnseignement> ues = new HashMap<>();
        ueRepository.findByClasseIdOrderByPeriodeAscCodeAsc(id).forEach(u -> ues.put(u.getId(), u));
        for (MatiereClasse mc : matiereClasseRepository.findByClasse(c)) {
            String v = champs.get("ue_" + mc.getId());
            if (v != null) {
                mc.setUe(v.isBlank() ? null : ues.get(Long.valueOf(v)));
                matiereClasseRepository.save(mc);
            }
        }
        return Redirections.message("/dirigeant/classes/" + id + "/ues", "success", "Matières rattachées aux UE.");
    }

    @PostMapping("/ues/{ueId}/supprimer")
    @Transactional
    public String supprimerUe(@PathVariable Long ueId) {
        UniteEnseignement u = ueRepository.findById(ueId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Long classeId = u.getClasse().getId();
        matiereClasseRepository.findByClasse(u.getClasse()).stream().filter(mc -> mc.getUe() != null && mc.getUe().getId().equals(ueId))
                .forEach(mc -> { mc.setUe(null); matiereClasseRepository.save(mc); });
        ueRepository.delete(u);
        return Redirections.message("/dirigeant/classes/" + classeId + "/ues", "success", "UE supprimée ; ses matières sont détachées.");
    }

    private Classe classe(Long id) {
        return classeRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
