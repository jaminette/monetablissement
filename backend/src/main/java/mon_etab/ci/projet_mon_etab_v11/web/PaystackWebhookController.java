package mon_etab.ci.projet_mon_etab_v11.web;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.service.PaiementEnLigneService;
import mon_etab.ci.projet_mon_etab_v11.service.PaystackService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Notification de Paystack (webhook) : enregistre le paiement même si le parent ferme la page avant le retour.
 * Adresse à déclarer dans le tableau de bord Paystack (Settings → API Keys et Webhooks) : https://votre-domaine/api/paystack/webhook.
 * Seule une notification signée avec la clé secrète de l'école est acceptée ; la transaction est revérifiée auprès de Paystack.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class PaystackWebhookController {

    private final PaystackService paystack;
    private final PaiementEnLigneService enLigne;

    @PostMapping("/api/paystack/webhook")
    public ResponseEntity<Void> recevoir(@RequestBody byte[] corps, @RequestHeader(value = "x-paystack-signature", required = false) String signature) {
        if (!paystack.signatureValide(corps, signature)) {
            return ResponseEntity.status(401).build();
        }
        JsonNode n = paystack.lireJson(corps);
        if (!"charge.success".equals(n.path("event").asText())) {
            return ResponseEntity.ok().build();
        }
        String reference = n.path("data").path("reference").asText("");
        if (!reference.startsWith(PaiementEnLigneService.PREFIXE)) {
            return ResponseEntity.ok().build(); // transaction d'une autre application du même compte Paystack
        }
        try {
            var r = enLigne.enregistrer(paystack.verifier(reference));
            if (r.paiement() == null) {
                log.warn("Webhook Paystack {} non enregistré : {}", reference, r.refus());
            }
        } catch (RuntimeException e) {
            // Paystack renverra la notification : on répond une erreur pour qu'il réessaie
            log.warn("Webhook Paystack {} : {}", reference, e.getMessage());
            return ResponseEntity.status(503).build();
        }
        return ResponseEntity.ok().build();
    }
}
