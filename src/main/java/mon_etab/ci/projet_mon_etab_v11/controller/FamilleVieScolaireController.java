package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Incident;
import mon_etab.ci.projet_mon_etab_v11.entity.SeanceCahier;
import mon_etab.ci.projet_mon_etab_v11.enums.Sanction;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.VieScolaireService;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;
import java.time.LocalDate;
import java.util.*;

/** Élève et parent : travail à faire, cahier de textes récent, vie scolaire (décisions de la direction). */
@Controller
@RequiredArgsConstructor
public class FamilleVieScolaireController {

    private final VieScolaireService vie;
    private final EleveRepository eleveRepository;
    private final ParentRepository parentRepository;

    public record Fiche(Eleve eleve, List<SeanceCahier> aFaire, List<SeanceCahier> recentes, List<Incident> incidents) {}

    @GetMapping("/eleve/vie-scolaire")
    public String eleve(Model model, Principal principal) {
        model.addAttribute("fiches", eleveRepository.findByEmail(principal.getName()).map(e -> List.of(fiche(e))).orElse(List.of()));
        model.addAttribute("espace", "eleve");
        return "vie-scolaire";
    }

    @GetMapping("/parent/vie-scolaire")
    @Transactional(readOnly = true)
    public String parent(Model model, Principal principal) {
        model.addAttribute("fiches", parentRepository.findByEmail(principal.getName()).map(p -> p.getEnfants().stream()
                .sorted(Comparator.comparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER)).map(this::fiche).toList()).orElse(List.of()));
        model.addAttribute("espace", "parent");
        return "vie-scolaire";
    }

    private Fiche fiche(Eleve e) {
        if (e.getClasse() == null) {
            return new Fiche(e, List.of(), List.of(), List.of());
        }
        LocalDate auj = LocalDate.now();
        return new Fiche(e, vie.aFaire(e.getClasse().getId()), vie.cahierClasse(e.getClasse().getId(), auj.minusDays(14), auj),
                vie.incidentsEleve(e.getId()).stream().filter(Incident::isTraite).filter(i -> i.getSanction() != Sanction.SANS_SUITE).toList());
    }
}
