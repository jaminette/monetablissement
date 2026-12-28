package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.entity.ParametresEtablissement;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.service.*;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;

/** Espace Direction (Angular) : paramètres de l'établissement, sauvegardes. */
@Slf4j
@RestController
@RequestMapping("/web-api/direction")
@RequiredArgsConstructor
public class ReglagesWebController {

    private final ParametresService parametres;
    private final BaremeService baremeService;
    private final CalendrierScolaire calendrier;
    private final SauvegardeService sauvegardes;
    private final JournalService journal;
    private final mon_etab.ci.projet_mon_etab_v11.service.PhotoService photos;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    public record Code(String code, String libelle) {}

    // ── Paramètres ──────────────────────────────────────────────────────────────────────────

    public record Etablissement(String nom, String sigle, String codeEtablissement, String directionRegionale, String typeEtablissement,
                                String adresse, String ville, String pays, String telephone, String email, String siteWeb,
                                Double fraisInscription, String devise, String accroche, String presentation, String logo) {}
    public record PageParametres(Etablissement p, List<Code> types, String annee, int nombrePeriodes, String nomPeriode, String vitrine) {}

    /** Champs comparés pour le journal (libellé lisible → valeur). */
    private static final Map<String, Function<Etablissement, Object>> CHAMPS = new LinkedHashMap<>();
    static {
        CHAMPS.put("nom", Etablissement::nom);
        CHAMPS.put("sigle", Etablissement::sigle);
        CHAMPS.put("code établissement", Etablissement::codeEtablissement);
        CHAMPS.put("DRENA", Etablissement::directionRegionale);
        CHAMPS.put("type", Etablissement::typeEtablissement);
        CHAMPS.put("adresse", Etablissement::adresse);
        CHAMPS.put("ville", Etablissement::ville);
        CHAMPS.put("pays", Etablissement::pays);
        CHAMPS.put("téléphone", Etablissement::telephone);
        CHAMPS.put("e-mail", Etablissement::email);
        CHAMPS.put("site web", Etablissement::siteWeb);
        CHAMPS.put("frais d'inscription", Etablissement::fraisInscription);
        CHAMPS.put("devise", Etablissement::devise);
        CHAMPS.put("accroche", Etablissement::accroche);
        CHAMPS.put("présentation", Etablissement::presentation);
    }

    @GetMapping("/parametres")
    public PageParametres parametres() {
        return new PageParametres(etablissement(parametres.get()),
                Arrays.stream(TypeEtablissement.values()).map(t -> new Code(t.name(), t.getLibelle())).toList(),
                calendrier.getLibelleAnnee(), calendrier.getNombrePeriodes(), calendrier.getNomPeriode(), lienVitrine());
    }

    /** Adresse de la vitrine publique de l'établissement (/e/<code>). */
    private String lienVitrine() {
        Long id = mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.actuel();
        if (!mon_etab.ci.projet_mon_etab_v11.config.etablissement.EtablissementCourant.reel(id)) {
            return null;
        }
        List<String> codes = jdbc.queryForList("select code from etablissements where id = ?", String.class, id);
        return codes.isEmpty() ? null : "/e/" + codes.get(0);
    }

    /** Logo de l'établissement (vitrine, page de connexion). */
    @PostMapping(path = "/parametres/logo", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public PageParametres logo(@RequestParam("fichier") org.springframework.web.multipart.MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new IllegalArgumentException("Choisissez une image.");
        }
        if (fichier.getSize() > 2 * 1024 * 1024) {
            throw new IllegalArgumentException("Le logo ne doit pas dépasser 2 Mo.");
        }
        var p = parametres.get();
        p.setLogoPath(photos.enregistrer(fichier, "logos"));
        parametres.enregistrer(p);
        journal.noter(DomaineJournal.PARAMETRES, "Logo de l'établissement", "Nouveau logo");
        return parametres();
    }

    @DeleteMapping("/parametres/logo")
    public PageParametres retirerLogo() {
        var p = parametres.get();
        p.setLogoPath(null);
        parametres.enregistrer(p);
        journal.noter(DomaineJournal.PARAMETRES, "Logo de l'établissement", "Logo retiré");
        return parametres();
    }

    @PutMapping("/parametres")
    public PageParametres enregistrerParametres(@RequestBody Etablissement s) {
        var actuel = parametres.get();
        Etablissement avant = etablissement(actuel);
        String email = t(s.email());
        if (email != null && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new IllegalArgumentException("Adresse e-mail de l'établissement invalide.");
        }
        String devise = t(s.devise());
        if (devise != null && !devise.matches("[A-Za-z]{3}")) {
            throw new IllegalArgumentException("La devise s'écrit en trois lettres (XOF, EUR…).");
        }
        if (s.fraisInscription() != null && s.fraisInscription() < 0) {
            throw new IllegalArgumentException("Les frais d'inscription ne peuvent pas être négatifs.");
        }
        String site = t(s.siteWeb());
        if (site != null && !site.matches("(?i)https?://\\S+")) {
            throw new IllegalArgumentException("Le site web doit commencer par http:// ou https://.");
        }
        TypeEtablissement type;
        try {
            type = s.typeEtablissement() == null ? TypeEtablissement.SECONDAIRE : TypeEtablissement.valueOf(s.typeEtablissement());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Type d'établissement inconnu.");
        }
        actuel.setNom(t(s.nom()));
        actuel.setSigle(t(s.sigle()));
        actuel.setCodeEtablissement(t(s.codeEtablissement()));
        actuel.setDirectionRegionale(t(s.directionRegionale()));
        actuel.setTypeEtablissement(type);
        actuel.setAdresse(t(s.adresse()));
        actuel.setVille(t(s.ville()));
        actuel.setPays(t(s.pays()));
        actuel.setTelephone(t(s.telephone()));
        actuel.setEmail(email == null ? null : email.toLowerCase(Locale.ROOT));
        actuel.setSiteWeb(site);
        actuel.setFraisInscription(s.fraisInscription());
        actuel.setDevise(devise == null ? "XOF" : devise.toUpperCase(Locale.ROOT));
        String accroche = t(s.accroche());
        if (accroche != null && accroche.length() > 200) {
            throw new IllegalArgumentException("L'accroche ne doit pas dépasser 200 caractères.");
        }
        String presentation = t(s.presentation());
        if (presentation != null && presentation.length() > 4000) {
            throw new IllegalArgumentException("La présentation ne doit pas dépasser 4 000 caractères.");
        }
        actuel.setAccroche(accroche);
        actuel.setPresentation(presentation);
        parametres.enregistrer(actuel);
        baremeService.oublier(); // le barème recommandé suit le type d'établissement
        Etablissement apres = etablissement(parametres.get());
        List<String> modifies = CHAMPS.entrySet().stream()
                .filter(e -> !Objects.equals(e.getValue().apply(avant), e.getValue().apply(apres))).map(Map.Entry::getKey).toList();
        if (!modifies.isEmpty()) {
            journal.noter(DomaineJournal.PARAMETRES, "Paramètres de l'établissement", "Modifié : " + String.join(", ", modifies));
        }
        return parametres();
    }

    private static Etablissement etablissement(ParametresEtablissement p) {
        return new Etablissement(p.getNom(), p.getSigle(), p.getCodeEtablissement(), p.getDirectionRegionale(),
                p.getTypeEtablissement() != null ? p.getTypeEtablissement().name() : TypeEtablissement.SECONDAIRE.name(),
                p.getAdresse(), p.getVille(), p.getPays(), p.getTelephone(), p.getEmail(), p.getSiteWeb(), p.getFraisInscription(), p.getDevise(),
                p.getAccroche(), p.getPresentation(), mon_etab.ci.projet_mon_etab_v11.service.PhotoService.url(p.getLogoPath()));
    }

    // ── Sauvegardes ─────────────────────────────────────────────────────────────────────────

    public record FichierV(String nom, long taille, String tailleLisible, LocalDateTime date) {}
    public record Sauvegardes(boolean disponible, String base, String dossier, boolean auto, int conserver, String restauration, List<FichierV> fichiers) {}

    @GetMapping("/sauvegardes")
    public Sauvegardes sauvegardes() {
        return page(sauvegardes);
    }

    /** Page des sauvegardes (direction d'un établissement seul, ou plateforme). */
    public static Sauvegardes page(SauvegardeService sauvegardes) {
        var liste = sauvegardes.liste();
        return new Sauvegardes(sauvegardes.getBase() != null, sauvegardes.getBase(), sauvegardes.getDossier().toString(), sauvegardes.isAuto(),
                sauvegardes.getConserver(), sauvegardes.commandeRestauration(liste.isEmpty() ? "monetab-AAAAMMJJ-HHMMSS.dump" : liste.get(0).nom()),
                liste.stream().map(f -> new FichierV(f.nom(), f.taille(), f.tailleLisible(), f.date())).toList());
    }

    /** Crée une sauvegarde (journalisée par le service). */
    @PostMapping("/sauvegardes")
    public Map<String, Object> sauvegarder() {
        if (sauvegardes.getBase() == null) {
            throw new IllegalStateException("La base utilisée n'est pas PostgreSQL : les sauvegardes ne sont pas disponibles dans cet environnement.");
        }
        return creer(sauvegardes);
    }

    public static Map<String, Object> creer(SauvegardeService sauvegardes) {
        if (sauvegardes.getBase() == null) {
            throw new IllegalStateException("La base utilisée n'est pas PostgreSQL : les sauvegardes ne sont pas disponibles dans cet environnement.");
        }
        var f = sauvegardes.sauvegarder();
        return Map.of("message", "Sauvegarde créée : " + f.nom() + " (" + f.tailleLisible() + ").", "page", page(sauvegardes));
    }

    private static String t(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
