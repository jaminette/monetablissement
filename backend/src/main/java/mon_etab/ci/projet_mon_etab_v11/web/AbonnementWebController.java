package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant;
import mon_etab.ci.projet_mon_etab_v11.service.FacturationService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Espace Direction : l'abonnement de l'établissement à Smart Academy et ses factures (lecture seule). */
@RestController
@RequestMapping("/web-api/direction/abonnement")
@RequiredArgsConstructor
public class AbonnementWebController {

    private final FacturationService facturation;

    public record Page(FacturationService.AbonnementVue abonnement, List<FacturationService.FactureVue> factures, long du, long enRetard) {}

    @GetMapping
    public Page page() {
        Long etab = etablissement();
        var factures = facturation.factures(etab);
        return new Page(facturation.abonnement(etab), factures,
                factures.stream().mapToLong(FacturationService.FactureVue::reste).sum(),
                factures.stream().filter(f -> "EN_RETARD".equals(f.statut())).mapToLong(FacturationService.FactureVue::reste).sum());
    }

    @GetMapping("/factures/{id}/pdf")
    public ResponseEntity<byte[]> facture(@PathVariable Long id) {
        return pdf(facturation.pdfFacture(id, etablissement()), facturation.numero(id, null));
    }

    @GetMapping("/factures/{id}/paiements/{paiement}/recu")
    public ResponseEntity<byte[]> recu(@PathVariable Long id, @PathVariable Long paiement) {
        return pdf(facturation.pdfRecu(id, paiement, etablissement()), facturation.numero(id, paiement));
    }

    private static Long etablissement() {
        Long id = EtablissementCourant.actuel();
        if (!EtablissementCourant.reel(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return id;
    }

    static ResponseEntity<byte[]> pdf(byte[] contenu, String nom) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(nom + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF).body(contenu);
    }
}
