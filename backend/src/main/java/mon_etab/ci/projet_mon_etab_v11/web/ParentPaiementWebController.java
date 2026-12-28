package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity   .Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Parent;
import mon_etab.ci.projet_mon_etab_v11.repository.ParentRepository;
import mon_etab.ci.projet_mon_etab_v11.service.PaiementEnLigneService;
import mon_etab.ci.projet_mon_etab_v11.service.PaydunyaService;
import mon_etab.ci.projet_mon_etab_v11.service.ScolariteService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Paiement en ligne des frais de scolarité par le parent, sur la page de paiement PayDunya (Mobile Money, carte). */
@RestController
@RequestMapping("/web-api/parent/paiements")
@RequiredArgsConstructor
public class ParentPaiementWebController {

    private final ParentRepository parentRepository;
    private final ScolariteService scolarite;
    private final PaydunyaService paydunya;
    private final PaiementEnLigneService enLigne;
    private final mon_etab.ci.projet_mon_etab_v11.service.ParametresService parametres;

    public record Moyen(String code, String libelle) {}
    public record Disponibilite(boolean actif, boolean test, List<Moyen> moyens) {}
    public record Demande(Long enfantId, Long fraisId, Long montant, String canal) {}
    public record Redirection(String url) {}
    public record Verification(String token) {}
    public record Bilan(boolean paye, String message, Long paiementId, String numero) {}

    @GetMapping("/disponible")
    public Disponibilite disponible() {
        return new Disponibilite(paydunya.configure(), !paydunya.production(),
                PaiementEnLigneService.CANAUX.entrySet().stream().map(x -> new Moyen(x.getKey(), x.getValue())).toList());
    }

    /** Crée la facture PayDunya et renvoie l'adresse de la page de paiement où envoyer le parent. */
    @PostMapping("/paydunya")
    @Transactional(readOnly = true)
    public Redirection payer(@RequestBody Demande d, Principal principal) {
        Parent p = moi(principal);
        if (d.enfantId() == null || d.montant() == null || d.montant() <= 0) {
            throw new IllegalArgumentException("Indiquez l'enfant et un montant positif.");
        }
        Eleve e = ParentWebController.enfants(p).stream().filter(x -> x.getId().equals(d.enfantId())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Cet élève n'est pas rattaché à votre compte."));
        if (d.canal() == null || !PaiementEnLigneService.CANAUX.containsKey(d.canal())) {
            throw new IllegalArgumentException("Choisissez un moyen de paiement.");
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
        String notification = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/paydunya/notification").build().toUriString();
        Map<String, Object> donnees = new LinkedHashMap<>();
        donnees.put("reference", reference);
        donnees.put("parentId", p.getId());
        donnees.put("eleveId", e.getId());
        if (d.fraisId() != null) {
            donnees.put("fraisId", d.fraisId());
        }
        donnees.put("montant", d.montant());
        donnees.put("canal", d.canal());
        Map<String, Object> client = new LinkedHashMap<>();
        client.put("name", p.getPrenom() + " " + p.getNom());
        if (StringUtils.hasText(p.getEmail())) {
            client.put("email", p.getEmail());
        }
        if (StringUtils.hasText(p.getTelephone())) {
            client.put("phone", p.getTelephone());
        }
        String objet = d.fraisId() != null
                ? s.echeances().stream().filter(x -> d.fraisId().equals(x.fraisId())).findFirst().map(ScolariteService.Echeance::frais).orElse("Scolarité")
                : "Scolarité";
        String description = objet + " · " + e.getPrenom() + " " + e.getNom() + (e.getClasse() != null ? " (" + e.getClasse().getNom() + ")" : "");
        return new Redirection(paydunya.creerFacture(d.montant(), description, d.canal(), client, parametres.nomEtablissement(), retour, notification, donnees));
    }

    /** Au retour de PayDunya (?token=…) : confirme la facture auprès de PayDunya, puis l'enregistre (une seule fois). */
    @PostMapping("/paydunya/verifier")
    public Bilan verifier(@RequestBody Verification v, Principal principal) {
        Parent p = moi(principal);
        if (!PaiementEnLigneService.tokenValide(v.token())) {
            throw new IllegalArgumentException("Référence de paiement invalide.");
        }
        PaydunyaService.Facture t = paydunya.confirmer(v.token());
        long parentId = t.donnees().path("parentId").asLong(0);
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
