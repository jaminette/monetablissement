package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.PaiementEnLigneService;
import mon_etab.ci.projet_mon_etab_v11.service.PaystackService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Paiement en ligne des frais de scolarité par le parent, sur la page de paiement Paystack. */
@RestController
@RequestMapping("/web-api/parent/paiements")
@RequiredArgsConstructor
public class ParentPaiementWebController {

    private final ParentRepository parentRepository;
    private final ScolariteService scolarite;
    private final PaystackService paystack;
    private final PaiementEnLigneService enLigne;

    public record Disponibilite(boolean actif) {}
    public record Demande(Long enfantId, Long fraisId, Long montant) {}
    public record Redirection(String url) {}
    public record Verification(String reference) {}
    public record Bilan(boolean paye, String message, Long paiementId, String numero) {}

    @GetMapping("/disponible")
    public Disponibilite disponible() {
        return new Disponibilite(paystack.configure());
    }

    /** Crée la transaction Paystack et renvoie l'adresse de la page de paiement où envoyer le parent. */
    @PostMapping("/paystack")
    @Transactional(readOnly = true)
    public Redirection payer(@RequestBody Demande d, Principal principal) {
        Parent p = moi(principal);
        if (d.enfantId() == null || d.montant() == null || d.montant() <= 0) {
            throw new IllegalArgumentException("Indiquez l'enfant et un montant positif.");
        }
        Eleve e = ParentWebController.enfants(p).stream().filter(x -> x.getId().equals(d.enfantId())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Cet élève n'est pas rattaché à votre compte."));
        if (!StringUtils.hasText(p.getEmail())) {
            throw new IllegalArgumentException("Votre compte n'a pas d'adresse e-mail : demandez à l'établissement de la renseigner.");
        }
        ScolariteService.Situation s = scolarite.situation(e.getId());
        long reste;
        if (d.fraisId() != null) {
            var lignes = s.echeances().stream().filter(x -> d.fraisId().equals(x.fraisId())).toList();
            if (lignes.isEmpty()) {
                throw new IllegalArgumentException("Ce frais ne concerne pas cet élève.");
            }
            reste = lignes.stream().mapToLong(ScolariteService.Echeance::reste).sum();
        } else {
            reste = s.reste();
        }
        if (reste <= 0) {
            throw new IllegalArgumentException("Il n'y a plus rien à payer ici.");
        }
        if (d.montant() > reste) {
            throw new IllegalArgumentException("Le montant dépasse le reste à payer (" + reste + ").");
        }
        String reference = PaiementEnLigneService.PREFIXE + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
        String retour = ServletUriComponentsBuilder.fromCurrentContextPath().path("/app/parent/scolarite").build().toUriString();
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("parentId", p.getId());
        metadata.put("eleveId", e.getId());
        if (d.fraisId() != null) {
            metadata.put("fraisId", d.fraisId());
        }
        metadata.put("eleve", e.getPrenom() + " " + e.getNom());
        return new Redirection(paystack.initialiser(p.getEmail(), d.montant(), reference, retour, metadata));
    }

    /** Au retour de Paystack : vérifie la transaction auprès de Paystack, puis l'enregistre (une seule fois). */
    @PostMapping("/paystack/verifier")
    public Bilan verifier(@RequestBody Verification v, Principal principal) {
        Parent p = moi(principal);
        if (v.reference() == null || !v.reference().startsWith(PaiementEnLigneService.PREFIXE) || v.reference().length() > 40) {
            throw new IllegalArgumentException("Référence de paiement invalide.");
        }
        PaystackService.Transaction t = paystack.verifier(v.reference());
        long parentId = t.metadata() == null ? 0 : t.metadata().path("parentId").asLong(0);
        if (parentId != 0 && parentId != p.getId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce paiement ne concerne pas votre compte.");
        }
        PaiementEnLigneService.Resultat r = enLigne.enregistrer(t);
        if (r.paiement() == null) {
            return new Bilan(false, r.refus(), null, null);
        }
        if (!r.paiement().getEleve().getParent().getId().equals(p.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce paiement ne concerne pas votre compte.");
        }
        return new Bilan(true, "Paiement reçu, merci. Reçu " + r.paiement().getNumero() + ".", r.paiement().getId(), r.paiement().getNumero());
    }

    private Parent moi(Principal principal) {
        return parentRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux parents."));
    }
}
