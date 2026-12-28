package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.FacturationService;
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
    private final mon_etab.ci.projet_mon_etab_v11.service.SauvegardeService sauvegardes;
    private final mon_etab.ci.projet_mon_etab_v11.service.JournalService journal;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;
    private final mon_etab.ci.projet_mon_etab_v11.service.ComptesPaydunyaService comptesPaydunya;
    private final mon_etab.ci.projet_mon_etab_v11.service.FacturationService facturation;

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

    // ── Abonnements et facturation ───────────────────────────────────────────────────────────

    @GetMapping("/formules")
    public List<FacturationService.FormuleVue> formules() {
        return facturation.formules();
    }

    @PostMapping("/formules")
    @ResponseStatus(HttpStatus.CREATED)
    public FacturationService.FormuleVue creerFormule(@RequestBody FacturationService.SaisieFormule s) {
        return facturation.enregistrerFormule(null, s);
    }

    @PutMapping("/formules/{id}")
    public FacturationService.FormuleVue modifierFormule(@PathVariable Long id, @RequestBody FacturationService.SaisieFormule s) {
        return facturation.enregistrerFormule(id, s);
    }

    @GetMapping("/periodicites")
    public List<FacturationService.Choix> periodicites() {
        return facturation.periodicites();
    }

    @GetMapping("/modes-paiement")
    public List<FacturationService.Choix> modesPaiement() {
        return Arrays.stream(mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement.values())
                .filter(m -> m != mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement.BANQUE_EN_LIGNE)
                .map(m -> new FacturationService.Choix(m.name(), m.getLibelle())).toList();
    }

    /** Abonnement de l'établissement (corps vide s'il n'en a pas). */
    @GetMapping("/etablissements/{id}/abonnement")
    public FacturationService.AbonnementVue abonnement(@PathVariable Long id) {
        return facturation.abonnement(id);
    }

    @PutMapping("/etablissements/{id}/abonnement")
    public FacturationService.AbonnementVue definirAbonnement(@PathVariable Long id, @RequestBody FacturationService.SaisieAbonnement s) {
        return facturation.definirAbonnement(id, s);
    }

    @PostMapping("/etablissements/{id}/abonnement/resilier")
    public FacturationService.AbonnementVue resilier(@PathVariable Long id) {
        return facturation.resilier(id);
    }

    /** Factures (toutes, ou d'un établissement) ; les périodes qui commencent bientôt sont facturées d'abord. */
    @GetMapping("/factures")
    public List<FacturationService.FactureVue> factures(@RequestParam(required = false) Long etablissement) {
        facturation.generer();
        return facturation.factures(etablissement);
    }

    @GetMapping("/factures/{id}")
    public FacturationService.FactureVue facture(@PathVariable Long id) {
        return facturation.facture(id);
    }

    @PostMapping("/factures/{id}/paiements")
    public FacturationService.FactureVue payer(@PathVariable Long id, @RequestBody FacturationService.SaisiePaiement s) {
        return facturation.payer(id, s);
    }

    @GetMapping("/factures/{id}/pdf")
    public org.springframework.http.ResponseEntity<byte[]> facturePdf(@PathVariable Long id) {
        return AbonnementWebController.pdf(facturation.pdfFacture(id, null), facturation.numero(id, null));
    }

    @GetMapping("/factures/{id}/paiements/{paiement}/recu")
    public org.springframework.http.ResponseEntity<byte[]> recuPdf(@PathVariable Long id, @PathVariable Long paiement) {
        return AbonnementWebController.pdf(facturation.pdfRecu(id, paiement, null), facturation.numero(id, paiement));
    }

    @PostMapping("/factures/{id}/annuler")
    public FacturationService.FactureVue annuler(@PathVariable Long id, @RequestBody(required = false) Map<String, String> corps) {
        return facturation.annuler(id, corps == null ? null : corps.get("motif"));
    }

    // ── Sauvegardes de la base (toute la plateforme) ────────────────────────────────────────

    @GetMapping("/sauvegardes")
    public ReglagesWebController.Sauvegardes sauvegardes() {
        return ReglagesWebController.page(sauvegardes);
    }

    @PostMapping("/sauvegardes")
    public Map<String, Object> sauvegarder() {
        return ReglagesWebController.creer(sauvegardes);
    }

    @GetMapping("/sauvegardes/{nom:.+}")
    public org.springframework.http.ResponseEntity<org.springframework.core.io.Resource> telechargerSauvegarde(@PathVariable String nom) {
        java.nio.file.Path chemin;
        try {
            chemin = sauvegardes.chemin(nom);
        } catch (IllegalArgumentException e) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage());
        }
        execution.enPlateforme(() -> {
            journal.noter(mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal.PLATEFORME, "Téléchargement d'une sauvegarde", nom);
            return null;
        });
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment().filename(nom).build().toString())
                .contentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM)
                .body(new org.springframework.core.io.FileSystemResource(chemin));
    }

    // ── Paiement en ligne (PayDunya) de l'établissement ─────────────────────────────────────

    @GetMapping("/etablissements/{id}/paydunya")
    public mon_etab.ci.projet_mon_etab_v11.service.ComptesPaydunyaService.Etat paydunya(@PathVariable Long id) {
        return comptesPaydunya.etat(id);
    }

    @PutMapping("/etablissements/{id}/paydunya")
    public mon_etab.ci.projet_mon_etab_v11.service.ComptesPaydunyaService.Etat paydunya(@PathVariable Long id,
            @RequestBody mon_etab.ci.projet_mon_etab_v11.service.ComptesPaydunyaService.Saisie s) {
        return comptesPaydunya.enregistrer(id, s);
    }

    @DeleteMapping("/etablissements/{id}/paydunya")
    public mon_etab.ci.projet_mon_etab_v11.service.ComptesPaydunyaService.Etat retirerPaydunya(@PathVariable Long id) {
        return comptesPaydunya.retirer(id);
    }

    @PostMapping("/etablissements/{id}/direction/{compte}/mot-de-passe")
    public PlateformeService.MotDePasse motDePasse(@PathVariable Long id, @PathVariable Long compte) {
        return plateforme.motDePasseDirection(id, compte);
    }
}
