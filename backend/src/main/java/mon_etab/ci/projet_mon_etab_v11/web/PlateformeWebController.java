package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.PlateformeService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Back-office de la plateforme (rôle SUPER_ADMIN, voir SecurityConfig) : établissements clients. */
@RestController
@RequestMapping("/web-api/plateforme")
@RequiredArgsConstructor
public class PlateformeWebController {

    private final PlateformeService plateforme;

    public record Choix(String valeur, String libelle) {}

    @GetMapping("/synthese")
    public PlateformeService.Synthese synthese() {
        return plateforme.synthese();
    }

    /** Types d'établissement proposés à la création. */
    @GetMapping("/types")
    public List<Choix> types() {
        return Arrays.stream(TypeEtablissement.values()).map(t -> new Choix(t.name(), t.getLibelle())).toList();
    }

    @GetMapping("/etablissements/{id}")
    public PlateformeService.Detail detail(@PathVariable Long id) {
        return plateforme.detail(id);
    }

    @PostMapping("/etablissements")
    @ResponseStatus(HttpStatus.CREATED)
    public PlateformeService.Creation creer(@RequestBody PlateformeService.Saisie saisie) {
        return plateforme.creer(saisie);
    }

    @PutMapping("/etablissements/{id}")
    public PlateformeService.Ligne modifier(@PathVariable Long id, @RequestBody PlateformeService.Saisie saisie) {
        return plateforme.modifier(id, saisie);
    }

    @PostMapping("/etablissements/{id}/suspendre")
    public PlateformeService.Ligne suspendre(@PathVariable Long id, @RequestBody(required = false) Map<String, String> corps) {
        return plateforme.suspendre(id, corps == null ? null : corps.get("motif"));
    }

    @PostMapping("/etablissements/{id}/reactiver")
    public PlateformeService.Ligne reactiver(@PathVariable Long id) {
        return plateforme.reactiver(id);
    }

    @PostMapping("/etablissements/{id}/direction/{compte}/mot-de-passe")
    public PlateformeService.MotDePasse motDePasse(@PathVariable Long id, @PathVariable Long compte) {
        return plateforme.motDePasseDirection(id, compte);
    }
}
