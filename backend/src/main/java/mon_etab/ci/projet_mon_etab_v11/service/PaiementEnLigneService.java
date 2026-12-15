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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Enregistre dans la scolarité une facture PayDunya payée, une seule fois par référence,
 * qu'elle arrive par le retour du parent ou par la notification de PayDunya.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaiementEnLigneService {

    public static final String PREFIXE = "MT-";

    /** Moyens proposés au parent : code du canal PayDunya → libellé. */
    public static final Map<String, String> CANAUX = canaux();

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{4,80}");

    /** Résultat : le paiement enregistré (ou déjà enregistré), sinon la raison du refus. */
    public record Resultat(Paiement paiement, boolean nouveau, String refus) {}

    private final ScolariteService scolarite;
    private final PaiementRepository paiements;
    private final EleveRepository eleves;
    private final JournalService journal;

    private static Map<String, String> canaux() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("wave-ci", "Wave");
        m.put("orange-money-ci", "Orange Money");
        m.put("mtn-ci", "MTN MoMo");
        m.put("moov-ci", "Moov Money");
        m.put("card", "carte bancaire");
        return java.util.Collections.unmodifiableMap(m);
    }

    public static boolean tokenValide(String token) {
        return token != null && TOKEN.matcher(token).matches();
    }

    /** Mode de paiement de l'école selon le moyen choisi : Mobile Money pour les opérateurs, paiement en ligne pour la carte. */
    public static ModePaiement mode(String canal) {
        return canal != null && CANAUX.containsKey(canal) && !"card".equals(canal) ? ModePaiement.MOBILE_MONEY : ModePaiement.BANQUE_EN_LIGNE;
    }

    public static String canal(String canal) {
        return canal == null ? "paiement en ligne" : CANAUX.getOrDefault(canal, "paiement en ligne");
    }

    @Transactional
    public synchronized Resultat enregistrer(PaydunyaService.Facture f) {
        JsonNode d = f.donnees();
        String reference = d.path("reference").asText("");
        if (!reference.startsWith(PREFIXE)) {
            return new Resultat(null, false, "Paiement inconnu.");
        }
        var deja = paiements.findFirstByReference(reference);
        if (deja.isPresent()) {
            return new Resultat(deja.get(), false, null);
        }
        if (!f.payee()) {
            return new Resultat(null, false, switch (f.statut()) {
                case "cancelled", "canceled" -> "Le paiement a été annulé.";
                case "failed" -> "Le paiement a échoué.";
                case "pending" -> "Le paiement n'est pas encore confirmé. S'il a été fait, il apparaîtra ici dans quelques minutes.";
                default -> "Le paiement n'a pas abouti.";
            });
        }
        long attendu = d.path("montant").asLong(0);
        if (f.montant() <= 0 || (attendu > 0 && attendu != f.montant())) {
            log.warn("PayDunya {} : montant inattendu ({} au lieu de {})", reference, f.montant(), attendu);
            return new Resultat(null, false, "Montant inattendu : contactez l'établissement.");
        }
        long eleveId = d.path("eleveId").asLong(0);
        long parentId = d.path("parentId").asLong(0);
        Long fraisDemande = d.hasNonNull("fraisId") ? d.path("fraisId").asLong() : null;
        String moyen = d.path("canal").asText(null);
        Eleve e = eleves.findById(eleveId).orElse(null);
        if (e == null || e.getParent() == null || e.getParent().getId() != parentId) {
            log.warn("PayDunya {} : élève {} non rattaché au parent {}", reference, eleveId, parentId);
            return new Resultat(null, false, "Élève introuvable pour ce paiement : contactez l'établissement.");
        }
        String payeur = e.getParent().getPrenom() + " " + e.getParent().getNom() + " (PayDunya, " + canal(moyen) + ")";
        // Si le frais visé n'est plus d'actualité, l'argent est reçu quand même : il est imputé sans frais précis
        Long fraisId = fraisDemande != null && scolarite.situation(e.getId()).echeances().stream().anyMatch(x -> fraisDemande.equals(x.fraisId()))
                ? fraisDemande : null;
        Paiement p = scolarite.encaisser(e.getId(), f.montant(), mode(moyen), reference, fraisId, payeur, "PayDunya");
        journal.noter(DomaineJournal.FINANCES, "Paiement en ligne (PayDunya)",
                e.getPrenom() + " " + e.getNom() + " · " + p.getMontant() + " · " + p.getMode().getLibelle() + " · " + p.getNumero()
                        + " · " + reference + " · facture " + f.token());
        return new Resultat(p, true, null);
    }
}
