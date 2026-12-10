package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Paiement;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.DocumentPdfService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.*;

/** Parent : frais, échéancier, paiements et reçus de chacun de ses enfants. */
@Controller
@RequiredArgsConstructor
public class ParentScolariteController {

    private final ScolariteService scolarite;
    private final DocumentPdfService pdf;
    private final ParentRepository parentRepository;

    public record Compte(ScolariteService.Situation situation, List<Paiement> paiements) {}

    @GetMapping("/parent/scolarite")
    @Transactional(readOnly = true)
    public String index(Model model, Principal principal) {
        List<Compte> comptes = new ArrayList<>();
        for (Eleve e : enfants(principal)) {
            comptes.add(new Compte(scolarite.situation(e.getId()), scolarite.paiements(e.getId())));
        }
        model.addAttribute("comptes", comptes);
        model.addAttribute("annee", scolarite.annee().getLibelle());
        return "parent/scolarite";
    }

    @GetMapping("/parent/scolarite/paiements/{id}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable Long id, Principal principal) {
        Paiement p = scolarite.paiementParId(id);
        boolean sien = enfants(principal).stream().anyMatch(e -> e.getId().equals(p.getEleve().getId()));
        if (!sien) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return DirigeantScolariteController.pdf(pdf.recu(p, scolarite.situation(p.getEleve().getId())), "recu-" + p.getNumero());
    }

    private List<Eleve> enfants(Principal principal) {
        return parentRepository.findByEmail(principal.getName()).map(p -> p.getEnfants().stream()
                .sorted(Comparator.comparing(Eleve::getPrenom, String.CASE_INSENSITIVE_ORDER)).toList()).orElse(List.of());
    }
}
