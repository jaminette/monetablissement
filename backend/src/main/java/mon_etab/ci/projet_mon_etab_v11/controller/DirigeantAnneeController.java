package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.DecisionFinAnnee;
import mon_etab.ci.projet_mon_etab_v11.enums.DecoupageAnnee;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.service.AnneeScolaireService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

/** Direction : années scolaires, périodes, décisions de fin d'année et clôture. */
@Controller
@RequestMapping("/dirigeant/annees")
@RequiredArgsConstructor
public class DirigeantAnneeController {

    private final AnneeScolaireService anneeService;
    private final mon_etab.ci.projet_mon_etab_v11.service.BaremeService baremeService;
    private final ClasseRepository classeRepository;

    @GetMapping
    public String liste(Model model) {
        var courante = anneeService.courante().orElse(null);
        var suivante = anneeService.suivante().orElse(null);
        model.addAttribute("courante", courante);
        model.addAttribute("suivante", suivante);
        model.addAttribute("annees", anneeService.toutes());
        model.addAttribute("decoupages", DecoupageAnnee.values());
        var etat = anneeService.etatPassage();
        model.addAttribute("etatPassage", etat);
        model.addAttribute("classesCompletes", etat.stream().filter(AnneeScolaireService.EtatClasse::complete).count());
        if (suivante == null && courante != null) {
            int r = courante.getDateDebut().getYear() + 1;
            model.addAttribute("proposition", new String[]{r + "-" + (r + 1),
                    courante.getDateDebut().plusYears(1).toString(), courante.getDateFin().plusYears(1).toString()});
        }
        return "dirigeant/annees";
    }

    @PostMapping("/preparer")
    public String preparer(@RequestParam String libelle,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                           @RequestParam DecoupageAnnee decoupage) {
        try {
            anneeService.preparer(libelle.trim(), dateDebut, dateFin, decoupage);
            return Redirections.message("/dirigeant/annees", "success", "Année " + libelle.trim() + " préparée.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees", "error", e.getMessage());
        }
    }

    @PostMapping("/{id}/modifier")
    public String modifier(@PathVariable Long id,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
                           @RequestParam DecoupageAnnee decoupage,
                           @RequestParam(name = "periodeDebut", required = false) List<LocalDate> debuts,
                           @RequestParam(name = "periodeFin", required = false) List<LocalDate> fins) {
        try {
            anneeService.modifier(id, dateDebut, dateFin, decoupage, debuts, fins);
            return Redirections.message("/dirigeant/annees", "success", "Calendrier enregistré.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees", "error", e.getMessage());
        }
    }

    @PostMapping("/periodes/{id}/verrou")
    public String verrou(@PathVariable Long id, @RequestParam boolean verrou) {
        try {
            anneeService.verrouiller(id, verrou);
            return Redirections.message("/dirigeant/annees", "success",
                    verrou ? "Période verrouillée : les notes ne sont plus modifiables." : "Période rouverte à la saisie.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees", "error", e.getMessage());
        }
    }

    @PostMapping("/{id}/supprimer")
    public String supprimer(@PathVariable Long id) {
        try {
            anneeService.supprimerPreparation(id);
            return Redirections.message("/dirigeant/annees", "success", "Année en préparation supprimée.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees", "error", e.getMessage());
        }
    }

    /** Décisions de fin d'année d'une classe. */
    @GetMapping("/passage/{classeId}")
    public String passage(@PathVariable Long classeId,
                          @RequestParam(required = false) Double seuil,
                          @RequestParam(name = "vers", required = false) Long classeAdmis,
                          Model model) {
        var classe = classeRepository.findById(classeId).orElse(null);
        if (classe == null) {
            return Redirections.message("/dirigeant/annees", "error", "Classe introuvable.");
        }
        if (seuil == null) {
            seuil = baremeService.regles().seuilAdmission();
        }
        var lignes = anneeService.propositions(classeId, seuil, classeAdmis);
        model.addAttribute("classe", classe);
        model.addAttribute("lignes", lignes);
        model.addAttribute("seuil", seuil);
        model.addAttribute("vers", classeAdmis);
        model.addAttribute("classes", classeRepository.findAll().stream()
                .sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList());
        model.addAttribute("decisions", DecisionFinAnnee.values());
        model.addAttribute("courante", anneeService.courante().orElse(null));
        model.addAttribute("suivante", anneeService.suivante().orElse(null));
        long admis = lignes.stream().filter(l -> l.decision() == DecisionFinAnnee.ADMIS).count();
        model.addAttribute("nbAdmis", admis);
        model.addAttribute("dejaEnregistre", lignes.stream().anyMatch(AnneeScolaireService.LignePassage::enregistree));
        return "dirigeant/passage";
    }

    @PostMapping("/passage/{classeId}")
    public String enregistrerPassage(@PathVariable Long classeId, @RequestParam Map<String, String> champs) {
        Map<Long, DecisionFinAnnee> decisions = new HashMap<>();
        Map<Long, Long> suivantes = new HashMap<>();
        champs.forEach((cle, valeur) -> {
            if (valeur == null || valeur.isBlank()) {
                return;
            }
            try {
                if (cle.startsWith("decision_")) {
                    decisions.put(Long.valueOf(cle.substring(9)), DecisionFinAnnee.valueOf(valeur));
                } else if (cle.startsWith("classe_")) {
                    suivantes.put(Long.valueOf(cle.substring(7)), Long.valueOf(valeur));
                }
            } catch (IllegalArgumentException ignore) {
                // champ invalide ignoré : la décision manquante sera signalée
            }
        });
        try {
            anneeService.enregistrerDecisions(classeId, decisions, suivantes);
            return Redirections.message("/dirigeant/annees", "success", "Décisions de fin d'année enregistrées.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees/passage/" + classeId, "error", e.getMessage());
        }
    }

    @PostMapping("/cloturer")
    public String cloturer() {
        try {
            int n = anneeService.cloturer();
            return Redirections.message("/dirigeant/annees", "success",
                    "Année clôturée. " + n + " élève(s) basculé(s) dans l'année " + anneeService.courante().map(a -> a.getLibelle()).orElse("") + ".");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/annees", "error", e.getMessage());
        }
    }
}
