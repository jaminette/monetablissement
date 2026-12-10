package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.enums.NatureIncident;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.UtilisateurRepository;
import mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Enseignant : cahier de textes de ses classes et signalement d'incidents. */
@Controller
@RequestMapping("/enseignant")
@RequiredArgsConstructor
public class EnseignantVieScolaireController {

    private final VieScolaireService vie;
    private final EnseignantRepository enseignantRepository;
    private final EleveRepository eleveRepository;
    private final ClasseRepository classeRepository;
    private final UtilisateurRepository utilisateurRepository;

    @GetMapping("/cahier")
    public String cahier(@RequestParam(required = false) Long modifier, Model model, Principal principal) {
        Enseignant ens = moi(principal);
        var enseignements = ens != null ? vie.enseignements(ens) : List.<VieScolaireService.Enseignement>of();
        var seances = vie.seancesEnseignant(ens);
        model.addAttribute("enseignements", enseignements);
        model.addAttribute("seances", seances);
        model.addAttribute("edition", modifier == null ? null : seances.stream().filter(s -> s.getId().equals(modifier)).findFirst().orElse(null));
        model.addAttribute("aujourdhui", LocalDate.now());
        return "enseignant/cahier";
    }

    @PostMapping("/cahier")
    public String enregistrer(@RequestParam(required = false) Long id, @RequestParam String enseignement,
                              @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              @RequestParam(required = false) String contenu, @RequestParam(required = false) String travail,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate pourLe, Principal principal) {
        try {
            String[] cm = enseignement.split(":");
            vie.enregistrerSeance(moi(principal), id, Long.valueOf(cm[0]), Long.valueOf(cm[1]), date, contenu, travail, pourLe);
            return Redirections.message("/enseignant/cahier", "success", "Cahier de textes mis à jour.");
        } catch (RuntimeException e) {
            return Redirections.message("/enseignant/cahier" + (id != null ? "?modifier=" + id : ""), "error", e.getMessage());
        }
    }

    @PostMapping("/cahier/{id}/supprimer")
    public String supprimer(@PathVariable Long id, Principal principal) {
        try {
            vie.supprimerSeance(moi(principal), id);
            return Redirections.message("/enseignant/cahier", "success", "Séance supprimée.");
        } catch (RuntimeException e) {
            return Redirections.message("/enseignant/cahier", "error", e.getMessage());
        }
    }

    @GetMapping("/discipline")
    public String discipline(Model model, Principal principal) {
        Enseignant ens = moi(principal);
        model.addAttribute("eleves", mesEleves(ens));
        model.addAttribute("natures", NatureIncident.values());
        model.addAttribute("incidents", utilisateurRepository.findByEmail(principal.getName()).map(u -> vie.signalesPar(u.getId())).orElse(List.of()));
        model.addAttribute("aujourdhui", LocalDate.now());
        return "enseignant/discipline";
    }

    @PostMapping("/discipline")
    public String signaler(@RequestParam Long eleveId, @RequestParam NatureIncident nature, @RequestParam String description,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Principal principal) {
        try {
            Set<Long> autorises = mesEleves(moi(principal)).stream().map(Eleve::getId).collect(Collectors.toSet());
            vie.signaler(eleveId, date, nature, description, utilisateurRepository.findByEmail(principal.getName()).orElse(null), autorises);
            return Redirections.message("/enseignant/discipline", "success", "Incident transmis à la direction.");
        } catch (RuntimeException e) {
            return Redirections.message("/enseignant/discipline", "error", e.getMessage());
        }
    }

    private Enseignant moi(Principal principal) {
        return enseignantRepository.findByEmail(principal.getName()).orElse(null);
    }

    private List<Eleve> mesEleves(Enseignant ens) {
        if (ens == null) {
            return List.of();
        }
        return vie.enseignements(ens).stream().map(VieScolaireService.Enseignement::classeId).distinct()
                .flatMap(id -> classeRepository.findById(id).stream()).flatMap(c -> eleveRepository.findByClasse(c).stream())
                .sorted(Comparator.comparing((Eleve e) -> e.getClasse().getNom(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Eleve::getNom, String.CASE_INSENSITIVE_ORDER).thenComparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }
}
