package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.enums.Distinction;
import mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire;
import mon_etab.ci.projet_mon_etab_v11.service.ConseilClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;

/** Direction : discipline, cahiers de textes des classes, conseils de classe. */
@Controller
@RequestMapping("/dirigeant")
@RequiredArgsConstructor
public class DirigeantVieScolaireController {

    private final VieScolaireService vie;
    private final ConseilClasseService conseils;
    private final ClasseRepository classeRepository;
    private final EleveRepository eleveRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final CalendrierScolaire calendrier;

    // ── Discipline ───────────────────────────────────────────────────────────────────────────

    @GetMapping("/discipline")
    public String discipline(Model model) {
        LocalDate auj = LocalDate.now();
        model.addAttribute("aTraiter", vie.aTraiter());
        model.addAttribute("recents", vie.recents(auj.minusDays(60), auj).stream().filter(i -> i.isTraite()).toList());
        model.addAttribute("sanctions", Sanction.values());
        model.addAttribute("natures", NatureIncident.values());
        model.addAttribute("eleves", eleveRepository.findAll().stream().filter(e -> e.getClasse() != null)
                .sorted(Comparator.comparing((mon_etab.ci.projet_mon_etab_v11.entity.Eleve e) -> e.getNom(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(e -> e.getPrenom(), String.CASE_INSENSITIVE_ORDER)).toList());
        model.addAttribute("aujourdhui", auj);
        return "dirigeant/discipline";
    }

    @PostMapping("/discipline")
    public String signaler(@RequestParam Long eleveId, @RequestParam NatureIncident nature, @RequestParam String description,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Principal principal) {
        try {
            vie.signaler(eleveId, date, nature, description, utilisateurRepository.findByEmail(principal.getName()).orElse(null), null);
            return Redirections.message("/dirigeant/discipline", "success", "Incident enregistré : décidez de la suite à lui donner.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/discipline", "error", e.getMessage());
        }
    }

    @PostMapping("/discipline/{id}/traiter")
    public String traiter(@PathVariable Long id, @RequestParam Sanction sanction, @RequestParam(required = false) String detail, Principal principal) {
        try {
            vie.traiter(id, sanction, detail, principal.getName());
            return Redirections.message("/dirigeant/discipline", "success",
                    sanction == Sanction.SANS_SUITE ? "Incident classé sans suite." : "Décision enregistrée ; la famille est prévenue.");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/discipline", "error", e.getMessage());
        }
    }

    // ── Cahiers de textes ────────────────────────────────────────────────────────────────────

    @GetMapping("/cahier")
    public String cahier(@RequestParam(name = "classe", required = false) Long classeId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate semaine, Model model) {
        List<Classe> classes = classesTriees();
        Long id = classeId != null ? classeId : (classes.isEmpty() ? null : classes.get(0).getId());
        LocalDate lundi = (semaine != null ? semaine : LocalDate.now()).with(DayOfWeek.MONDAY);
        model.addAttribute("classes", classes);
        model.addAttribute("classeId", id);
        model.addAttribute("lundi", lundi);
        model.addAttribute("seances", id == null ? List.of() : vie.cahierClasse(id, lundi, lundi.plusDays(6)));
        model.addAttribute("aFaire", id == null ? List.of() : vie.aFaire(id));
        return "dirigeant/cahier";
    }

    // ── Conseil de classe ────────────────────────────────────────────────────────────────────

    @GetMapping("/conseil")
    public String conseil(@RequestParam(name = "classe", required = false) Long classeId,
                          @RequestParam(name = "periode", required = false) Integer periode, Model model) {
        List<Classe> classes = classesTriees();
        Long id = classeId != null ? classeId : (classes.isEmpty() ? null : classes.get(0).getId());
        int p = periode != null ? periode : calendrier.getPeriodeCourante().ordre();
        p = Math.max(1, Math.min(p, calendrier.getNombrePeriodes()));
        model.addAttribute("classes", classes);
        model.addAttribute("classeId", id);
        model.addAttribute("periode", p);
        model.addAttribute("distinctions", Distinction.values());
        model.addAttribute("conseil", id == null ? null : conseils.conseil(id, Trimestre.values()[p - 1]));
        return "dirigeant/conseil";
    }

    @PostMapping("/conseil")
    public String enregistrerConseil(@RequestParam(name = "classe") Long classeId, @RequestParam int periode,
                                     @RequestParam Map<String, String> champs) {
        Map<Long, Distinction> distinctions = new HashMap<>();
        Map<Long, String> appreciations = new HashMap<>();
        champs.forEach((k, v) -> {
            try {
                if (k.startsWith("distinction_")) distinctions.put(Long.valueOf(k.substring(12)), Distinction.valueOf(v));
                else if (k.startsWith("appreciation_")) appreciations.put(Long.valueOf(k.substring(13)), v);
            } catch (IllegalArgumentException ignore) {
                // champ invalide ignoré
            }
        });
        String retour = "/dirigeant/conseil?classe=" + classeId + "&periode=" + periode;
        try {
            int n = conseils.enregistrer(classeId, Trimestre.values()[periode - 1], distinctions, appreciations);
            return Redirections.message(retour, "success", "Décisions du conseil enregistrées pour " + n + " élève(s) ; elles figurent sur les bulletins.");
        } catch (RuntimeException e) {
            return Redirections.message(retour, "error", e.getMessage());
        }
    }

    private List<Classe> classesTriees() {
        return classeRepository.findAll().stream().sorted(Comparator.comparing(c -> c.getNom().toLowerCase())).toList();
    }
}
