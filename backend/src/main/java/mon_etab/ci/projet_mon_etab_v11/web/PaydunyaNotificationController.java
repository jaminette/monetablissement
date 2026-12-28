package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.service.PaiementEnLigneService;
import mon_etab.ci.projet_mon_etab_v11.service.PaydunyaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Notification de PayDunya (callback_url, envoyée serveur à serveur) : enregistre le paiement même si le parent
 * ferme la page avant le retour. Elle n'est acceptée que si son empreinte est celle de la clé principale de l'école,
 * et elle ne sert qu'à désigner la facture : son état est toujours relu auprès de PayDunya.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class PaydunyaNotificationController {

    private final PaydunyaService paydunya;
    private final PaiementEnLigneService enLigne;
    private final mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement execution;

    @PostMapping("/api/paydunya/notification")
    public ResponseEntity<Void> recevoir(@RequestParam(name = "data[invoice][token]", required = false) String token,
                                         @RequestParam(name = "data[hash]", required = false) String empreinte) {
        if (token == null || token.isBlank() || empreinte == null) {
            return ResponseEntity.badRequest().build();
        }
        // L'empreinte désigne le compte PayDunya, donc l'établissement : la suite se fait chez lui, avec ses clés
        Long etablissement = paydunya.etablissementDeNotification(empreinte);
        if (!mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.reel(etablissement)) {
            return ResponseEntity.status(403).build();
        }
        if (!PaiementEnLigneService.tokenValide(token)) {
            return ResponseEntity.badRequest().build();
        }
        try {
            var r = execution.executer(etablissement, () -> {
                var facture = paydunya.confirmer(token);
                // L'élève doit appartenir à cet établissement (sinon il n'est pas trouvé : paiement refusé)
                return enLigne.enregistrer(facture);
            });
            if (r.paiement() == null) {
                log.info("Notification PayDunya {} non enregistrée : {}", token, r.refus());
            }
        } catch (RuntimeException e) {
            // PayDunya renverra la notification : on répond une erreur pour qu'il réessaie
            log.warn("Notification PayDunya {} : {}", token, e.getMessage());
            return ResponseEntity.status(503).build();
        }
        return ResponseEntity.ok().build();
    }
}
