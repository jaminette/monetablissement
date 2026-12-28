package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.ComptePaydunya;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.repository.ComptePaydunyaRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EtablissementRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

/** Clés PayDunya des établissements, saisies par la plateforme (jamais renvoyées en clair). */
@Service
@RequiredArgsConstructor
public class ComptesPaydunyaService {

    private final ComptePaydunyaRepository comptes;
    private final EtablissementRepository etablissements;
    private final PaydunyaService paydunya;
    private final ExecutionEtablissement execution;
    private final JournalService journal;
    private final mon_etab.ci.projet_mon_etab_v11.config.Chiffrement chiffrement;

    /**
     * État du paiement en ligne d'un établissement. {@code source} : ETABLISSEMENT (ses clés), ENVIRONNEMENT
     * (clés du serveur, établissement n° 1) ou null (pas de paiement en ligne).
     */
    public record Etat(boolean configure, boolean production, String source, String masterFin, String tokenFin, LocalDateTime modifieLe,
                       boolean illisible) {}

    public record Saisie(String masterKey, String privateKey, String token, Boolean production) {}

    public Etat etat(Long etablissement) {
        return execution.enPlateforme(() -> {
            exister(etablissement);
            ComptePaydunya c = comptes.findById(etablissement).orElse(null);
            if (c != null) {
                try {
                    return new Etat(true, c.isProduction(), "ETABLISSEMENT", fin(chiffrement.dechiffrer(c.getMasterKey())),
                            fin(chiffrement.dechiffrer(c.getToken())), c.getModifieLe(), false);
                } catch (IllegalStateException ex) {
                    // Clé de chiffrement changée : les clés doivent être saisies de nouveau
                    return new Etat(false, c.isProduction(), "ETABLISSEMENT", null, null, c.getModifieLe(), true);
                }
            }
            PaydunyaService.Cles e = paydunya.cles(etablissement);
            return e.completes() ? new Etat(true, e.production(), "ENVIRONNEMENT", fin(e.master()), fin(e.jeton()), null, false)
                    : new Etat(false, false, null, null, null, null, false);
        });
    }

    /** Enregistre les clés ; un champ laissé vide garde la valeur déjà enregistrée. */
    public Etat enregistrer(Long etablissement, Saisie s) {
        execution.enPlateforme(() -> {
            String nom = exister(etablissement);
            ComptePaydunya c = comptes.findById(etablissement).orElse(ComptePaydunya.builder().etablissementId(etablissement).build());
            // Stockées chiffrées ; une valeur illisible (clé de chiffrement changée) doit être saisie de nouveau
            c.setMasterKey(chiffrement.chiffrer(valeur(s.masterKey(), actuelle(c.getMasterKey()), "la clé principale")));
            c.setPrivateKey(chiffrement.chiffrer(valeur(s.privateKey(), actuelle(c.getPrivateKey()), "la clé privée")));
            c.setToken(chiffrement.chiffrer(valeur(s.token(), actuelle(c.getToken()), "le token")));
            c.setProduction(Boolean.TRUE.equals(s.production()));
            c.setModifieLe(LocalDateTime.now());
            comptes.save(c);
            journal.noter(DomaineJournal.PLATEFORME, "Clés PayDunya enregistrées", nom + (c.isProduction() ? " · production" : " · test"));
            return null;
        });
        return etat(etablissement);
    }

    public Etat retirer(Long etablissement) {
        execution.enPlateforme(() -> {
            String nom = exister(etablissement);
            if (comptes.existsById(etablissement)) {
                comptes.deleteById(etablissement);
                journal.noter(DomaineJournal.PLATEFORME, "Clés PayDunya retirées", nom);
            }
            return null;
        });
        return etat(etablissement);
    }

    private String actuelle(String stockee) {
        try {
            return chiffrement.dechiffrer(stockee);
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private String exister(Long etablissement) {
        return etablissements.findById(etablissement)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Établissement introuvable.")).getNom();
    }

    private static String valeur(String saisie, String actuelle, String libelle) {
        if (StringUtils.hasText(saisie)) {
            String v = saisie.trim();
            if (v.length() > 200 || !v.matches("[A-Za-z0-9_\\-]+")) {
                throw new IllegalArgumentException("Format invalide pour " + libelle + " (lettres, chiffres, - et _).");
            }
            return v;
        }
        if (StringUtils.hasText(actuelle)) {
            return actuelle;
        }
        throw new IllegalArgumentException("Saisissez " + libelle + ".");
    }

    private static String fin(String cle) {
        return cle == null || cle.length() < 4 ? "••••" : "••••" + cle.substring(cle.length() - 4);
    }
}
