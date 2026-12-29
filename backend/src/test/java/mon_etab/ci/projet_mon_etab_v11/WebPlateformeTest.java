package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mon_etab.ci.projet_mon_etab_v11.config.etablissement.ExecutionEtablissement;
import mon_etab.ci.projet_mon_etab_v11.entity.AdministrateurPlateforme;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.AdministrateurPlateformeRepository;
import mon_etab.ci.projet_mon_etab_v11.service.EnvoiMail;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Back-office de la plateforme : création, suivi, suspension et réactivation d'un établissement. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webplateforme;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebPlateformeTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ExecutionEtablissement execution;
    @Autowired AdministrateurPlateformeRepository administrateurs;
    @Autowired PasswordEncoder encodeur;
    @MockitoBean EnvoiMail mail;
    @Autowired mon_etab.ci.projet_mon_etab_v11.service.PaydunyaService paydunya;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired mon_etab.ci.projet_mon_etab_v11.config.etablissement.MigrationSecrets migrationSecrets;

    /** Session connectée et son jeton CSRF. */
    private record Connexion(MockHttpSession session, String entete, String jeton, int statut, JsonNode corps) {
        MockHttpServletRequestBuilder avec(MockHttpServletRequestBuilder r) {
            return r.session(session).header(entete, jeton).contentType(MediaType.APPLICATION_JSON);
        }
    }

    private JsonNode lire(MvcResult r) throws Exception {
        String t = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
        return t.isEmpty() ? json.nullNode() : json.readTree(t);
    }

    private Connexion connexion(String email, String mdp) throws Exception {
        MockHttpSession s = new MockHttpSession();
        JsonNode etat = lire(mvc.perform(get("/web-api/session").session(s)).andReturn());
        String entete = etat.at("/csrf/entete").asText(), jeton = etat.at("/csrf/jeton").asText();
        MvcResult r = mvc.perform(post("/web-api/session").session(s).contentType(MediaType.APPLICATION_JSON).header(entete, jeton)
                .content(json.writeValueAsString(java.util.Map.of("email", email, "motDePasse", mdp)))).andReturn();
        MockHttpSession apres = (MockHttpSession) r.getRequest().getSession();
        JsonNode etat2 = lire(mvc.perform(get("/web-api/session").session(apres)).andReturn());
        return new Connexion(apres, etat2.at("/csrf/entete").asText(), etat2.at("/csrf/jeton").asText(), r.getResponse().getStatus(), lire(r));
    }

    private Connexion plateforme() throws Exception {
        execution.enPlateforme(() -> administrateurs.findByEmail("plateforme@smart-academy.ci").orElseGet(() ->
                administrateurs.save(AdministrateurPlateforme.builder().nom("").prenom("Plateforme").email("plateforme@smart-academy.ci")
                        .motDePasse(encodeur.encode("Plateforme-2026!")).role(UserRole.SUPER_ADMIN).build())));
        Connexion c = connexion("plateforme@smart-academy.ci", "Plateforme-2026!");
        assertThat(c.statut()).isEqualTo(200);
        return c;
    }

    @Test
    void cycleDeVieDUnEtablissement() throws Exception {
        Connexion p = plateforme();
        JsonNode avant = lire(mvc.perform(get("/web-api/plateforme/synthese").session(p.session())).andReturn());
        int nombre = avant.get("etablissements").asInt();
        assertThat(nombre).isPositive();
        assertThat(avant.at("/liste/0/eleves").asLong()).isPositive(); // données de démo de l'établissement n° 1

        // Création : établissement + compte du chef d'établissement, mot de passe provisoire renvoyé une fois
        String saisie = """
                {"nom":"Lycée Moderne de Cocody","ville":"Abidjan","type":"SECONDAIRE",
                 "dirigeantPrenom":"Awa","dirigeantNom":"Koné","dirigeantEmail":"Direction@Lmc.ci"}""";
        MvcResult cree = mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content(saisie)).andReturn();
        assertThat(cree.getResponse().getStatus()).as(cree.getResponse().getContentAsString()).isEqualTo(201);
        JsonNode c = lire(cree);
        long id = c.at("/etablissement/id").asLong();
        assertThat(c.at("/etablissement/code").asText()).isEqualTo("lycee-moderne-de-cocody");
        assertThat(c.at("/dirigeant/email").asText()).isEqualTo("direction@lmc.ci");
        String mdp = c.at("/dirigeant/motDePasse").asText();

        // Le même e-mail ne peut pas servir deux fois, même dans un autre établissement
        MvcResult doublon = mvc.perform(p.avec(post("/web-api/plateforme/etablissements"))
                .content(saisie.replace("Lycée Moderne de Cocody", "Autre école"))).andReturn();
        assertThat(doublon.getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(mvc.perform(get("/web-api/plateforme/synthese").session(p.session())).andReturn()).get("etablissements").asInt()).isEqualTo(nombre + 1);

        // Le chef d'établissement se connecte : son établissement, vide, porte le nom choisi
        Connexion d = connexion("direction@lmc.ci", mdp);
        assertThat(d.statut()).isEqualTo(200);
        assertThat(d.corps().get("nomEtablissement").asText()).isEqualTo("Lycée Moderne de Cocody");
        assertThat(lire(mvc.perform(get("/web-api/direction/eleves").session(d.session())).andReturn()).size()).isZero();
        // … et n'atteint pas le back-office
        assertThat(mvc.perform(get("/web-api/plateforme/synthese").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(403);

        // Fiche : un compte de direction
        JsonNode detail = lire(mvc.perform(get("/web-api/plateforme/etablissements/" + id).session(p.session())).andReturn());
        assertThat(detail.get("direction").size()).isEqualTo(1);

        // Suspension : la session ouverte est fermée, la connexion refusée avec un message clair
        MvcResult suspendu = mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/suspendre")).content("{\"motif\":\"Impayé\"}")).andReturn();
        assertThat(lire(suspendu).get("statut").asText()).isEqualTo("SUSPENDU");
        assertThat(mvc.perform(get("/web-api/direction/eleves").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(401);
        Connexion refus = connexion("direction@lmc.ci", mdp);
        assertThat(refus.statut()).isEqualTo(401);
        assertThat(refus.corps().get("message").asText()).contains("suspendu");
        // L'établissement n° 1 n'est pas touché
        assertThat(connexion("admin@gmail.com", "123456").statut()).isEqualTo(200);

        // Réactivation, puis nouveau mot de passe provisoire pour l'assistance
        mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/reactiver"))).andReturn();
        assertThat(connexion("direction@lmc.ci", mdp).statut()).isEqualTo(200);
        long compte = detail.at("/direction/0/id").asLong();
        JsonNode nouveau = lire(mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + id + "/direction/" + compte + "/mot-de-passe"))).andReturn());
        assertThat(connexion("direction@lmc.ci", mdp).statut()).isEqualTo(401);
        assertThat(connexion("direction@lmc.ci", nouveau.get("motDePasse").asText()).statut()).isEqualTo(200);

        // Modification de l'identité
        MvcResult modif = mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id))
                .content("{\"nom\":\"Lycée Moderne Cocody\",\"code\":\"lmc\",\"ville\":\"Abidjan\"}")).andReturn();
        assertThat(lire(modif).get("code").asText()).isEqualTo("lmc");
        MvcResult codeInvalide = mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id)).content("{\"nom\":\"X\",\"code\":\"Pas Bon\"}")).andReturn();
        assertThat(codeInvalide.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void abonnementsFacturesEtPaiements() throws Exception {
        Connexion p = plateforme();
        // Formule à prix fixe
        JsonNode formule = lire(mvc.perform(p.avec(post("/web-api/plateforme/formules"))
                .content("{\"nom\":\"Standard\",\"prixMensuel\":50000,\"description\":\"Jusqu'à 500 élèves\"}")).andReturn());
        long fid = formule.get("id").asLong();

        // Création avec abonnement trimestriel : la première période (qui commence aujourd'hui) est facturée tout de suite
        MvcResult cree = mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content("""
                {"nom":"Collège Les Palmiers","dirigeantPrenom":"Ali","dirigeantNom":"Diallo","dirigeantEmail":"direction@palmiers.ci",
                 "formuleId":%d,"periodicite":"TRIMESTRIEL"}""".formatted(fid))).andReturn();
        assertThat(cree.getResponse().getStatus()).as(cree.getResponse().getContentAsString()).isEqualTo(201);
        long etab = lire(cree).at("/etablissement/id").asLong();
        JsonNode abo = lire(mvc.perform(get("/web-api/plateforme/etablissements/" + etab + "/abonnement").session(p.session())).andReturn());
        assertThat(abo.get("montantPeriode").asLong()).isEqualTo(150000);
        JsonNode fs = lire(mvc.perform(get("/web-api/plateforme/factures").param("etablissement", "" + etab).session(p.session())).andReturn());
        assertThat(fs.size()).isEqualTo(1);
        JsonNode f = fs.get(0);
        assertThat(f.get("montant").asLong()).isEqualTo(150000);
        assertThat(f.get("statut").asText()).isEqualTo("A_PAYER");
        assertThat(f.get("numero").asText()).startsWith("F");
        long fac = f.get("id").asLong();

        // Paiements à la main : partiel, trop élevé (refusé), solde
        String url = "/web-api/plateforme/factures/" + fac + "/paiements";
        JsonNode apres1 = lire(mvc.perform(p.avec(post(url)).content("{\"montant\":100000,\"mode\":\"VIREMENT\",\"reference\":\"VIR-1\"}")).andReturn());
        assertThat(apres1.get("reste").asLong()).isEqualTo(50000);
        assertThat(apres1.at("/paiements/0/recu").asText()).startsWith("RP");
        assertThat(mvc.perform(p.avec(post(url)).content("{\"montant\":60000,\"mode\":\"ESPECES\"}")).andReturn().getResponse().getStatus()).isEqualTo(400);
        JsonNode apres2 = lire(mvc.perform(p.avec(post(url)).content("{\"montant\":50000,\"mode\":\"MOBILE_MONEY\"}")).andReturn());
        assertThat(apres2.get("statut").asText()).isEqualTo("PAYEE");
        // Une facture réglée ne s'annule pas
        assertThat(mvc.perform(p.avec(post("/web-api/plateforme/factures/" + fac + "/annuler")).content("{\"motif\":\"Erreur\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(400);

        // Abonnement mensuel commencé il y a 70 jours : trois périodes facturées, deux en retard
        long autre = lire(mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content("""
                {"nom":"École Les Manguiers","dirigeantPrenom":"Fanta","dirigeantNom":"Bamba","dirigeantEmail":"direction@manguiers.ci"}"""))
                .andReturn()).at("/etablissement/id").asLong();
        String debut = java.time.LocalDate.now().minusDays(70).toString();
        mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + autre + "/abonnement"))
                .content("{\"formuleId\":%d,\"periodicite\":\"MENSUEL\",\"dateDebut\":\"%s\"}".formatted(fid, debut))).andReturn();
        JsonNode retard = lire(mvc.perform(get("/web-api/plateforme/factures").param("etablissement", "" + autre).session(p.session())).andReturn());
        assertThat(retard.size()).isEqualTo(3);
        assertThat(java.util.stream.StreamSupport.stream(retard.spliterator(), false).filter(x -> x.get("statut").asText().equals("EN_RETARD")).count()).isEqualTo(2);

        JsonNode synthese = lire(mvc.perform(get("/web-api/plateforme/synthese").session(p.session())).andReturn());
        assertThat(synthese.get("enRetard").asLong()).isEqualTo(100000);
        assertThat(synthese.get("etablissementsEnRetard").asLong()).isEqualTo(1);
        assertThat(synthese.get("du").asLong()).isEqualTo(150000);
        // Rien de neuf à facturer : un second passage n'émet aucune facture en double
        assertThat(lire(mvc.perform(get("/web-api/plateforme/factures").param("etablissement", "" + autre).session(p.session())).andReturn()).size()).isEqualTo(3);

        // Annulation d'une facture impayée (motif obligatoire), résiliation
        long aAnnuler = retard.get(0).get("id").asLong();
        assertThat(mvc.perform(p.avec(post("/web-api/plateforme/factures/" + aAnnuler + "/annuler")).content("{}")).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(mvc.perform(p.avec(post("/web-api/plateforme/factures/" + aAnnuler + "/annuler")).content("{\"motif\":\"Geste commercial\"}")).andReturn())
                .get("statut").asText()).isEqualTo("ANNULEE");
        assertThat(lire(mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + autre + "/abonnement/resilier"))).andReturn()).get("actif").asBoolean()).isFalse();

        // Les factures restent invisibles pour un chef d'établissement
        Connexion d = connexion("admin@gmail.com", "123456");
        assertThat(mvc.perform(get("/web-api/plateforme/factures").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void vitrinePaiementEnLigneSauvegardesEtAbonnementParEtablissement() throws Exception {
        Connexion p = plateforme();
        MvcResult cree = mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content("""
                {"nom":"Institut Horizon","code":"institut-horizon","ville":"Yamoussoukro",
                 "dirigeantPrenom":"Awa","dirigeantNom":"Koné","dirigeantEmail":"direction@horizon.ci"}""")).andReturn();
        assertThat(cree.getResponse().getStatus()).as(cree.getResponse().getContentAsString()).isEqualTo(201);
        long id = lire(cree).at("/etablissement/id").asLong();
        String mdp = lire(cree).at("/dirigeant/motDePasse").asText();

        // Valeur hors liste dans le corps : refus propre (400), pas d'erreur serveur
        assertThat(mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id)).content("{\"nom\":\"Institut Horizon\",\"type\":\"\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(400);

        // Vitrine publique de l'établissement
        assertThat(mvc.perform(get("/e/inconnu")).andReturn().getResponse().getStatus()).isEqualTo(404);
        MockHttpSession visiteur = new MockHttpSession();
        MvcResult v = mvc.perform(get("/e/institut-horizon").session(visiteur)).andReturn();
        assertThat(v.getResponse().getStatus()).isEqualTo(200);
        assertThat(v.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("Institut Horizon").contains("/e/institut-horizon/connexion");
        // Le visiteur garde son établissement : la page de connexion porte son nom
        assertThat(lire(mvc.perform(get("/web-api/session").session(visiteur)).andReturn()).get("nomEtablissement").asText()).isEqualTo("Institut Horizon");
        assertThat(lire(mvc.perform(get("/web-api/session/etablissement").session(visiteur)).andReturn()).get("code").asText()).isEqualTo("institut-horizon");
        // Sans choix et avec plusieurs établissements : page générique, aucune donnée d'établissement
        JsonNode anonyme = lire(mvc.perform(get("/web-api/session")).andReturn());
        assertThat(anonyme.get("nomEtablissement").asText()).isEqualTo("Smart Academy");
        assertThat(anonyme.get("plusieursEtablissements").asBoolean()).isTrue();
        assertThat(lire(mvc.perform(get("/web-api/session/etablissement").param("code", "institut-horizon")).andReturn()).get("nom").asText())
                .isEqualTo("Institut Horizon");

        // La direction rédige sa vitrine
        Connexion d = connexion("direction@horizon.ci", mdp);
        assertThat(d.statut()).isEqualTo(200);
        JsonNode param = lire(mvc.perform(get("/web-api/direction/parametres").session(d.session())).andReturn());
        assertThat(param.get("vitrine").asText()).isEqualTo("/e/institut-horizon");
        var saisie = (com.fasterxml.jackson.databind.node.ObjectNode) param.get("p");
        saisie.put("accroche", "Excellence et discipline depuis 1990");
        saisie.put("presentation", "Premier paragraphe.\n\nSecond paragraphe.");
        assertThat(mvc.perform(d.avec(put("/web-api/direction/parametres")).content(saisie.toString())).andReturn().getResponse().getStatus()).isEqualTo(200);
        String page = mvc.perform(get("/e/institut-horizon")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(page).contains("Excellence et discipline depuis 1990").contains("Second paragraphe.");
        // Plusieurs établissements : les sauvegardes (toute la base) passent à la plateforme
        assertThat(mvc.perform(get("/web-api/direction/sauvegardes").session(d.session())).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(lire(mvc.perform(get("/web-api/plateforme/sauvegardes").session(p.session())).andReturn()).has("fichiers")).isTrue();

        // Clés PayDunya propres à l'établissement, jamais renvoyées en clair
        String url = "/web-api/plateforme/etablissements/" + id + "/paydunya";
        assertThat(lire(mvc.perform(get(url).session(p.session())).andReturn()).get("configure").asBoolean()).isFalse();
        assertThat(mvc.perform(p.avec(put(url)).content("{\"masterKey\":\"MK horizon\",\"privateKey\":\"pk\",\"token\":\"t\"}"))
                .andReturn().getResponse().getStatus()).isEqualTo(400);
        MvcResult cles = mvc.perform(p.avec(put(url)).content("{\"masterKey\":\"MK-horizon-1234\",\"privateKey\":\"PK-horizon\",\"token\":\"TK-5678\",\"production\":false}")).andReturn();
        assertThat(cles.getResponse().getContentAsString()).doesNotContain("MK-horizon").doesNotContain("PK-horizon");
        assertThat(lire(cles).get("masterFin").asText()).endsWith("1234");
        // Champ vide : la clé enregistrée est gardée
        mvc.perform(p.avec(put(url)).content("{\"masterKey\":\"\",\"privateKey\":\"\",\"token\":\"TK-9999\",\"production\":true}")).andReturn();
        assertThat(paydunya.cles(id).master()).isEqualTo("MK-horizon-1234");
        assertThat(paydunya.cles(id).jeton()).isEqualTo("TK-9999");
        assertThat(paydunya.cles(id).production()).isTrue();
        String empreinte = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-512")
                .digest("MK-horizon-1234".getBytes(StandardCharsets.UTF_8)));
        assertThat(paydunya.etablissementDeNotification(empreinte)).isEqualTo(id);
        assertThat(paydunya.etablissementDeNotification("autre")).isNull();
        assertThat(paydunya.cles(1L).completes()).isFalse(); // l'établissement n° 1 n'utilise pas les clés d'Horizon
        // Stockées chiffrées en base
        var stockees = jdbc.queryForMap("select master_key, private_key, token from comptes_paydunya where etablissement_id = ?", id);
        assertThat(stockees.values()).allSatisfy(x -> assertThat((String) x).startsWith("v1:").doesNotContain("horizon").doesNotContain("TK-"));
        // Des clés d'avant le chiffrement (en clair) sont chiffrées au démarrage, et restent utilisables
        jdbc.update("update comptes_paydunya set master_key = 'MK-clair-1', private_key = 'PK-clair', token = 'TK-clair' where etablissement_id = ?", id);
        assertThat(paydunya.cles(id).master()).isEqualTo("MK-clair-1");
        migrationSecrets.migrer();
        assertThat(jdbc.queryForObject("select master_key from comptes_paydunya where etablissement_id = ?", String.class, id)).startsWith("v1:");
        assertThat(paydunya.cles(id).master()).isEqualTo("MK-clair-1");
        // Valeur chiffrée avec une autre clé (clé de chiffrement changée) : signalée, plus utilisée
        String autreCle = new mon_etab.ci.projet_mon_etab_v11.config.Chiffrement("une-tout-autre-cle-de-chiffrement-1234567", "").chiffrer("MK-x");
        jdbc.update("update comptes_paydunya set master_key = ? where etablissement_id = ?", autreCle, id);
        assertThat(paydunya.cles(id).completes()).isFalse();
        JsonNode illisible = lire(mvc.perform(get(url).session(p.session())).andReturn());
        assertThat(illisible.get("illisible").asBoolean()).isTrue();
        assertThat(illisible.get("configure").asBoolean()).isFalse();
        // Nouvelle saisie : la clé illisible doit être fournie
        assertThat(mvc.perform(p.avec(put(url)).content("{\"masterKey\":\"\",\"privateKey\":\"\",\"token\":\"\"}")).andReturn().getResponse().getStatus()).isEqualTo(400);
        mvc.perform(p.avec(put(url)).content("{\"masterKey\":\"MK-horizon-1234\",\"privateKey\":\"\",\"token\":\"\"}")).andReturn();
        assertThat(paydunya.cles(id).completes()).isTrue();
        assertThat(paydunya.cles(id).cle()).isEqualTo("PK-clair");

        // Abonnement vu par la direction, factures en PDF ; jamais celles d'un autre établissement
        long fid = lire(mvc.perform(p.avec(post("/web-api/plateforme/formules")).content("{\"nom\":\"Essentiel\",\"prixMensuel\":30000}")).andReturn()).get("id").asLong();
        mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + id + "/abonnement")).content("{\"formuleId\":%d,\"periodicite\":\"MENSUEL\"}".formatted(fid))).andReturn();
        JsonNode abo = lire(mvc.perform(get("/web-api/direction/abonnement").session(d.session())).andReturn());
        assertThat(abo.at("/abonnement/formule").asText()).isEqualTo("Essentiel");
        assertThat(abo.get("factures").size()).isEqualTo(1);
        long facture = abo.at("/factures/0/id").asLong();
        MvcResult pdf = mvc.perform(get("/web-api/direction/abonnement/factures/" + facture + "/pdf").session(d.session())).andReturn();
        assertThat(pdf.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        mvc.perform(p.avec(post("/web-api/plateforme/factures/" + facture + "/paiements")).content("{\"montant\":30000,\"mode\":\"VIREMENT\"}")).andReturn();
        long paiement = lire(mvc.perform(get("/web-api/plateforme/factures/" + facture).session(p.session())).andReturn()).at("/paiements/0/id").asLong();
        assertThat(mvc.perform(get("/web-api/plateforme/factures/" + facture + "/paiements/" + paiement + "/recu").session(p.session())).andReturn()
                .getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(mvc.perform(get("/web-api/direction/abonnement/factures/" + facture + "/paiements/" + paiement + "/recu").session(d.session())).andReturn()
                .getResponse().getStatus()).isEqualTo(200);
        Connexion autre = connexion("admin@gmail.com", "123456");
        assertThat(mvc.perform(get("/web-api/direction/abonnement/factures/" + facture + "/pdf").session(autre.session())).andReturn()
                .getResponse().getStatus()).isEqualTo(404);
        assertThat(lire(mvc.perform(get("/web-api/direction/abonnement").session(autre.session())).andReturn()).get("factures").size()).isZero();
    }

    @Test
    void pilotageJournalAdministrateursRelancesEtExports() throws Exception {
        Connexion p = plateforme();
        long fid = lire(mvc.perform(p.avec(post("/web-api/plateforme/formules"))
                .content("{\"nom\":\"Pilotage\",\"prixMensuel\":40000}")).andReturn()).get("id").asLong();
        long etab = lire(mvc.perform(p.avec(post("/web-api/plateforme/etablissements")).content("""
                {"nom":"Lycée Pilote","email":"contact@pilote.ci","dirigeantPrenom":"Awa","dirigeantNom":"Koné","dirigeantEmail":"direction@pilote.ci"}"""))
                .andReturn()).at("/etablissement/id").asLong();
        mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + etab + "/abonnement"))
                .content("{\"formuleId\":%d,\"periodicite\":\"MENSUEL\",\"dateDebut\":\"%s\"}".formatted(fid, java.time.LocalDate.now().minusDays(40)))).andReturn();
        JsonNode fs = lire(mvc.perform(get("/web-api/plateforme/factures").param("etablissement", "" + etab).session(p.session())).andReturn());
        long enRetard = java.util.stream.StreamSupport.stream(fs.spliterator(), false)
                .filter(x -> x.get("statut").asText().equals("EN_RETARD")).findFirst().orElseThrow().get("id").asLong();

        // Tableau de bord : revenu récurrent, 12 mois, échéances, activité de la plateforme
        JsonNode t = lire(mvc.perform(get("/web-api/plateforme/tableau").session(p.session())).andReturn());
        assertThat(t.get("revenuMensuel").asLong()).isGreaterThanOrEqualTo(40000);
        assertThat(t.get("revenus").size()).isEqualTo(12);
        assertThat(t.get("echeances").size()).isGreaterThan(0);
        assertThat(t.get("activite").toString()).contains("Établissement créé");

        // Relance : impossible sans serveur d'e-mail, puis envoyée à la direction et à l'adresse de l'établissement
        String relance = "/web-api/plateforme/factures/" + enRetard + "/relancer";
        assertThat(mvc.perform(p.avec(post(relance))).andReturn().getResponse().getStatus()).isEqualTo(400);
        org.mockito.Mockito.when(mail.disponible()).thenReturn(true);
        org.mockito.Mockito.when(mail.envoyer(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString())).thenReturn(true);
        try {
            JsonNode r = lire(mvc.perform(p.avec(post(relance))).andReturn());
            assertThat(r.get("envois").asInt()).isEqualTo(2);
            org.mockito.Mockito.verify(mail).envoyer(org.mockito.ArgumentMatchers.eq("direction@pilote.ci"),
                    org.mockito.ArgumentMatchers.startsWith("Facture en retard"), org.mockito.ArgumentMatchers.anyString());
            assertThat(lire(mvc.perform(get("/web-api/plateforme/factures/" + enRetard).session(p.session())).andReturn())
                    .get("relanceeLe").isNull()).isFalse();
            assertThat(lire(mvc.perform(p.avec(post("/web-api/plateforme/factures/relancer-retards"))).andReturn()).get("factures").asInt())
                    .isGreaterThanOrEqualTo(1);
        } finally {
            org.mockito.Mockito.reset(mail);
        }

        // Journal : actions de la plateforme seulement, pas celles des établissements
        String du = java.time.LocalDate.now().minusDays(1).toString(), au = java.time.LocalDate.now().toString();
        JsonNode j = lire(mvc.perform(get("/web-api/plateforme/journal").param("du", du).param("au", au).session(p.session())).andReturn());
        assertThat(j.get("lignes").toString()).contains("Relance de facture").contains("Établissement créé")
                .doesNotContain("Compte du chef d'établissement créé par la plateforme");
        MvcResult csv = mvc.perform(get("/web-api/plateforme/journal/export.csv").param("du", du).param("au", au).session(p.session())).andReturn();
        assertThat(csv.getResponse().getContentType()).startsWith("text/csv");
        assertThat(csv.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("Relance de facture");

        // Exports
        assertThat(mvc.perform(get("/web-api/plateforme/etablissements/export.csv").session(p.session())).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("Lycée Pilote;lycee-pilote");
        assertThat(mvc.perform(get("/web-api/plateforme/factures/export.csv").session(p.session())).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("Lycée Pilote").contains("En retard");

        // Compte de direction supplémentaire, e-mail unique, connexion possible
        String dir = "/web-api/plateforme/etablissements/" + etab + "/direction";
        JsonNode adj = lire(mvc.perform(p.avec(post(dir)).content("{\"prenom\":\"Issa\",\"nom\":\"Traoré\",\"email\":\"adjoint@pilote.ci\"}")).andReturn());
        assertThat(mvc.perform(p.avec(post(dir)).content("{\"prenom\":\"X\",\"nom\":\"Y\",\"email\":\"adjoint@pilote.ci\"}")).andReturn()
                .getResponse().getStatus()).isEqualTo(400);
        assertThat(connexion("adjoint@pilote.ci", adj.get("motDePasse").asText()).statut()).isEqualTo(200);

        // Notes internes
        mvc.perform(p.avec(put("/web-api/plateforme/etablissements/" + etab + "/notes")).content("{\"notes\":\"Contrat signé le 12/09\"}")).andReturn();
        JsonNode detail = lire(mvc.perform(get("/web-api/plateforme/etablissements/" + etab).session(p.session())).andReturn());
        assertThat(detail.get("notes").asText()).isEqualTo("Contrat signé le 12/09");
        assertThat(detail.get("direction").size()).isEqualTo(2);

        // Administrateurs : ajout, connexion, nouveau mot de passe, retrait (pas soi-même)
        JsonNode admins = lire(mvc.perform(get("/web-api/plateforme/administrateurs").session(p.session())).andReturn());
        long moi = java.util.stream.StreamSupport.stream(admins.spliterator(), false).filter(a -> a.get("moi").asBoolean()).findFirst().orElseThrow().get("id").asLong();
        JsonNode nouvel = lire(mvc.perform(p.avec(post("/web-api/plateforme/administrateurs"))
                .content("{\"prenom\":\"Mariam\",\"nom\":\"Sy\",\"email\":\"mariam@smart-academy.ci\"}")).andReturn());
        Connexion m = connexion("mariam@smart-academy.ci", nouvel.get("motDePasse").asText());
        assertThat(m.statut()).isEqualTo(200);
        assertThat(mvc.perform(get("/web-api/plateforme/tableau").session(m.session())).andReturn().getResponse().getStatus()).isEqualTo(200);
        long idMariam = java.util.stream.StreamSupport.stream(lire(mvc.perform(get("/web-api/plateforme/administrateurs").session(p.session())).andReturn()).spliterator(), false)
                .filter(a -> a.get("email").asText().equals("mariam@smart-academy.ci")).findFirst().orElseThrow().get("id").asLong();
        assertThat(mvc.perform(p.avec(delete("/web-api/plateforme/administrateurs/" + moi))).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(lire(mvc.perform(p.avec(post("/web-api/plateforme/administrateurs/" + idMariam + "/mot-de-passe"))).andReturn())
                .get("motDePasse").asText()).isNotBlank();
        assertThat(mvc.perform(p.avec(delete("/web-api/plateforme/administrateurs/" + idMariam))).andReturn().getResponse().getStatus()).isEqualTo(204);
        assertThat(connexion("mariam@smart-academy.ci", nouvel.get("motDePasse").asText()).statut()).isNotEqualTo(200);

        // Les factures de cet établissement sont soldées : les totaux vérifiés par les autres tests ne bougent pas
        mvc.perform(p.avec(post("/web-api/plateforme/etablissements/" + etab + "/abonnement/resilier"))).andReturn();
        for (JsonNode f : lire(mvc.perform(get("/web-api/plateforme/factures").param("etablissement", "" + etab).session(p.session())).andReturn())) {
            if (f.get("reste").asLong() > 0) {
                mvc.perform(p.avec(post("/web-api/plateforme/factures/" + f.get("id").asLong() + "/paiements"))
                        .content("{\"montant\":%d,\"mode\":\"VIREMENT\"}".formatted(f.get("reste").asLong()))).andReturn();
            }
        }

        // Rien de tout cela pour un chef d'établissement
        Connexion d = connexion("admin@gmail.com", "123456");
        for (String u : new String[]{"/web-api/plateforme/tableau", "/web-api/plateforme/administrateurs", "/web-api/plateforme/etablissements/export.csv"}) {
            assertThat(mvc.perform(get(u).session(d.session())).andReturn().getResponse().getStatus()).as(u).isEqualTo(403);
        }
    }
}
