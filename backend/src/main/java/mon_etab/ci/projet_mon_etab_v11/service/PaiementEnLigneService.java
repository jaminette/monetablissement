package mon_etab.ci.projet_mon_etab_v11.service;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.entity.Paiement;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.ModePaiement;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.PaiementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Enregistre dans la scolarité un paiement Paystack réussi, une seule fois par référence,
 * qu'il arrive par le retour du parent ou par la notification de Paystack.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaiementEnLigneService {

    public static final String PREFIXE = "MT-";

    /** Résultat : le paiement enregistré (ou déjà enregistré), sinon la raison du refus. */
    public record Resultat(Paiement paiement, boolean nouveau, String refus) {}

    private final PaystackService paystack;
    private final ScolariteService scolarite;
    private final PaiementRepository paiements;
    private final EleveRepository eleves;
    private final JournalService journal;

    /** Mode de paiement de l'école selon le canal Paystack. */
    public static ModePaiement mode(String canal) {
        return switch (canal == null ? "" : canal.toLowerCase(Locale.ROOT)) {
            case "mobile_money" -> ModePaiement.MOBILE_MONEY;
            case "bank", "bank_transfer", "dedicated_nuban" -> ModePaiement.VIREMENT;
            default -> ModePaiement.BANQUE_EN_LIGNE;
        };
    }

    public static String canal(String canal) {
        return switch (canal == null ? "" : canal.toLowerCase(Locale.ROOT)) {
            case "card" -> "carte bancaire";
            case "mobile_money" -> "Mobile Money";
            case "bank", "bank_transfer", "dedicated_nuban" -> "virement";
            case "ussd" -> "USSD";
            case "qr" -> "QR code";
            case "" -> "paiement en ligne";
            default -> canal;
        };
    }

    @Transactional
    public synchronized Resultat enregistrer(PaystackService.Transaction t) {
        if (t.reference() == null || !t.reference().startsWith(PREFIXE)) {
            return new Resultat(null, false, "Transaction inconnue.");
        }
        var deja = paiements.findFirstByReference(t.reference());
        if (deja.isPresent()) {
            return new Resultat(deja.get(), false, null);
        }
        if (!t.reussie()) {
            return new Resultat(null, false, switch (t.statut()) {
                case "abandoned" -> "Le paiement n'a pas été terminé.";
                case "failed" -> "Le paiement a échoué.";
                case "ongoing", "pending", "processing", "queued" -> "Le paiement est encore en cours de traitement.";
                default -> "Le paiement n'a pas abouti.";
            });
        }
        if (!paystack.devise().equalsIgnoreCase(t.devise()) || t.montant() <= 0) {
            log.warn("Paystack {} : devise ou montant inattendu ({} {})", t.reference(), t.montant(), t.devise());
            return new Resultat(null, false, "Montant ou devise inattendu : contactez l'établissement.");
        }
        JsonNode m = metadata(t.metadata());
        long eleveId = m.path("eleveId").asLong(0);
        long parentId = m.path("parentId").asLong(0);
        Long fraisDemande = m.hasNonNull("fraisId") ? m.path("fraisId").asLong() : null;
        Eleve e = eleves.findById(eleveId).orElse(null);
        if (e == null || e.getParent() == null || e.getParent().getId() != parentId) {
            log.warn("Paystack {} : élève {} non rattaché au parent {}", t.reference(), eleveId, parentId);
            return new Resultat(null, false, "Élève introuvable pour ce paiement : contactez l'établissement.");
        }
        String payeur = e.getParent().getPrenom() + " " + e.getParent().getNom() + " (Paystack, " + canal(t.canal()) + ")";
        // Si le frais visé n'est plus d'actualité, l'argent est reçu quand même : il est imputé sans frais précis
        Long fraisId = fraisDemande != null && scolarite.situation(e.getId()).echeances().stream().anyMatch(x -> fraisDemande.equals(x.fraisId()))
                ? fraisDemande : null;
        Paiement p = scolarite.encaisser(e.getId(), t.montant(), mode(t.canal()), t.reference(), fraisId, payeur, "Paystack");
        journal.noter(DomaineJournal.FINANCES, "Paiement en ligne (Paystack)",
                e.getPrenom() + " " + e.getNom() + " · " + p.getMontant() + " · " + p.getMode().getLibelle() + " · " + p.getNumero() + " · " + t.reference());
        return new Resultat(p, true, null);
    }

    private JsonNode metadata(JsonNode m) {
        if (m != null && m.isTextual()) {
            try {
                return paystack.lireJson(m.asText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (RuntimeException ex) {
                return com.fasterxml.jackson.databind.node.MissingNode.getInstance();
            }
        }
        return m == null ? com.fasterxml.jackson.databind.node.MissingNode.getInstance() : m;
    }
}
