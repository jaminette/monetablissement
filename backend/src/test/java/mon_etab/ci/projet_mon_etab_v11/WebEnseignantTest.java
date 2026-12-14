package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import mon_etab.ci.projet_mon_etab_v11.entity.Cours;
import mon_etab.ci.projet_mon_etab_v11.entity.Enseignant;
import mon_etab.ci.projet_mon_etab_v11.entity.Matiere;
import mon_etab.ci.projet_mon_etab_v11.enums.UserRole;
import mon_etab.ci.projet_mon_etab_v11.repository.CoursRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EvaluationRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.MatiereRepository;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** API Angular de l'espace Enseignant : pages de consultation, appel, absences, notes, cahier, discipline, banque ; accès réservé aux enseignants. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webenseignant;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebEnseignantTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EnseignantRepository enseignants;
    @Autowired EleveRepository eleves;
    @Autowired MatiereRepository matieres;
    @Autowired CoursRepository cours;
    @Autowired EvaluationRepository evaluations;
    private final RequestPostProcessor prof = user("prof@etab.ci").roles("TEACHER");

    private MvcResult lireGet(String url, RequestPostProcessor qui) throws Exception {
        return mvc.perform(get(url).with(qui)).andReturn();
    }

    private JsonNode lire(String url) throws Exception {
        MvcResult r = lireGet(url, prof);
        assertThat(r.getResponse().getStatus()).as(url).isEqualTo(200);
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void pagesDeLEnseignant() throws Exception {
        JsonNode accueil = lire("/web-api/enseignant/tableau-de-bord");
        assertThat(accueil.get("prenom").asText()).isNotBlank();
        assertThat(accueil.get("classes").isArray()).isTrue();
        assertThat(accueil.get("aSaisirListe").size()).isLessThanOrEqualTo(4);

        JsonNode classes = lire("/web-api/enseignant/classes");
        assertThat(classes.isArray()).isTrue();
        for (JsonNode c : classes) {
            assertThat(c.get("nom").asText()).isNotBlank();
            assertThat(c.get("eleves").isArray()).isTrue();
        }

        JsonNode edt = lire("/web-api/enseignant/emploi-du-temps");
        assertThat(edt.isArray()).isTrue();
        JsonNode profil = lire("/web-api/enseignant/profil");
        assertThat(profil.get("email").asText()).isEqualTo("prof@etab.ci");
        assertThat(profil.get("identifiant").asText()).startsWith("ENS");
        assertThat(profil.get("nbCours").asInt()).isEqualTo(edt.size());
        for (JsonNode c : edt) {
            assertThat(c.get("enseignantId").asLong()).isEqualTo(profil.get("id").asLong());
        }

        JsonNode vac = lire("/web-api/enseignant/vacations?mois=2026-01");
        assertThat(vac.get("mois").asText()).isEqualTo("2026-01");
        assertThat(vac.get("lignes").isArray()).isTrue();
        assertThat(vac.get("etat").get("taux").isNumber()).isTrue();
        assertThat(lireGet("/web-api/enseignant/vacations?mois=janvier", prof).getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void reserveAuxEnseignants() throws Exception {
        assertThat(lireGet("/web-api/enseignant/classes", user("admin@gmail.com").roles("ADMIN")).getResponse().getStatus()).isEqualTo(403);
        assertThat(lireGet("/web-api/enseignant/profil", user("parent@etab.ci").roles("PARENT")).getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/enseignant/tableau-de-bord")).andReturn().getResponse().getStatus()).isEqualTo(401);
        // L'accueil envoie l'enseignant vers son espace Angular
        assertThat(mvc.perform(get("/").with(prof)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/app/enseignant");
    }

    private MvcResult envoyer(MockHttpServletRequestBuilder r, RequestPostProcessor qui, Object corps) throws Exception {
        if (corps != null) {
            r = r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps));
        }
        return mvc.perform(r.with(qui).with(csrf())).andReturn();
    }

    private JsonNode ok(MvcResult r) throws Exception {
        assertThat(r.getResponse().getStatus()).as(r.getResponse().getContentAsString(StandardCharsets.UTF_8)).isEqualTo(200);
        return json.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void travailEnClasse() throws Exception {
        // Un enseignant dédié, avec un cours aujourd'hui dans la classe de l'élève de démo
        Enseignant ens = enseignants.save(Enseignant.builder().nom("Koné").prenom("Awa").email("awa@test.ci").motDePasse("x").role(UserRole.TEACHER).build());
        var eleve = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        var classe = eleve.getClasse();
        Matiere matiere = matieres.findAll().stream().findFirst().orElseGet(() -> matieres.save(Matiere.builder().nom("Physique").build()));
        Cours c = cours.save(Cours.builder().enseignant(ens).classe(classe).matiere(matiere).jour(LocalDate.now().getDayOfWeek())
                .heureDebut(LocalTime.of(23, 0)).dureeEnMinutes(59).salle("B2").build());
        RequestPostProcessor awa = user("awa@test.ci").roles("TEACHER");

        // Appel
        JsonNode appel = ok(envoyer(get("/web-api/enseignant/appel"), awa, null));
        assertThat(appel.get("cours").size()).isEqualTo(1);
        assertThat(appel.get("coursChoisi").asLong()).isEqualTo(c.getId());
        JsonNode liste = ok(envoyer(get("/web-api/enseignant/appel/" + c.getId() + "/eleves"), awa, null));
        assertThat(liste.findValuesAsText("id")).contains(String.valueOf(eleve.getId()));
        JsonNode r = ok(envoyer(post("/web-api/enseignant/appel"), awa,
                java.util.Map.of("coursId", c.getId(), "eleves", java.util.List.of(java.util.Map.of("eleveId", eleve.getId(), "statut", "ABSENT")))));
        assertThat(r.get("absents").asInt()).isEqualTo(1);
        assertThat(envoyer(post("/web-api/enseignant/appel"), awa,
                java.util.Map.of("coursId", c.getId(), "eleves", java.util.List.of(java.util.Map.of("eleveId", 999999, "statut", "ABSENT")))).getResponse().getStatus()).isEqualTo(400);
        // Le cours d'un collègue est refusé
        assertThat(envoyer(get("/web-api/enseignant/appel/" + c.getId() + "/eleves"), prof, null).getResponse().getStatus()).isEqualTo(403);

        // Absences : la classe n'est pas encore rattachée à la fiche, puis l'est
        ens.setClasses(new java.util.ArrayList<>(java.util.List.of(classe)));
        enseignants.save(ens);
        JsonNode abs = ok(envoyer(get("/web-api/enseignant/absences"), awa, null));
        assertThat(abs.get("absentsAujourdhui").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(abs.get("recentes").findValuesAsText("eleve")).contains(eleve.getPrenom() + " " + eleve.getNom());

        // Évaluation : annonce, saisie, publication
        JsonNode page = ok(envoyer(get("/web-api/enseignant/evaluations"), awa, null));
        assertThat(page.get("classes").findValuesAsText("nom")).contains(classe.getNom());
        int echelle = page.get("echelle").asInt();
        JsonNode ev = ok(envoyer(post("/web-api/enseignant/evaluations"), awa, java.util.Map.of("classeId", classe.getId(), "matiereId", matiere.getId(),
                "intitule", "Contrôle 1", "date", LocalDate.now().toString(), "dureeMinutes", 60)));
        long evId = ev.get("id").asLong();
        assertThat(envoyer(post("/web-api/enseignant/evaluations"), prof, java.util.Map.of("classeId", classe.getId(), "matiereId", matiere.getId(),
                "intitule", "X", "date", LocalDate.now().toString(), "dureeMinutes", 60)).getResponse().getStatus()).isEqualTo(400);
        var e = evaluations.findById(evId).orElseThrow();
        e.setDateEvaluation(LocalDate.now().minusDays(1)); // l'évaluation a eu lieu
        evaluations.save(e);
        JsonNode notes = ok(envoyer(get("/web-api/enseignant/evaluations/" + evId + "/notes"), awa, null));
        assertThat(notes.size()).isGreaterThanOrEqualTo(1);
        long noteId = notes.get(0).get("id").asLong();
        ok(envoyer(put("/web-api/enseignant/evaluations/" + evId + "/notes"), awa, java.util.List.of(java.util.Map.of("id", noteId, "note", "12.5", "appreciation", "Bon travail"))));
        assertThat(envoyer(put("/web-api/enseignant/evaluations/" + evId + "/notes"), awa,
                java.util.List.of(java.util.Map.of("id", noteId, "note", String.valueOf(echelle + 1), "appreciation", ""))).getResponse().getStatus()).isEqualTo(400);
        assertThat(envoyer(put("/web-api/enseignant/evaluations/" + evId + "/notes"), awa,
                java.util.List.of(java.util.Map.of("id", 999999, "note", "10", "appreciation", ""))).getResponse().getStatus()).isEqualTo(400);
        assertThat(ok(envoyer(get("/web-api/enseignant/evaluations/" + evId + "/notes"), awa, null)).get(0).get("note").asText()).startsWith("12.5");
        assertThat(envoyer(get("/web-api/enseignant/evaluations/" + evId + "/notes"), prof, null).getResponse().getStatus()).isEqualTo(400);
        // Avancement de la saisie : 1 note sur l'effectif de la classe
        JsonNode aSaisir = ok(envoyer(get("/web-api/enseignant/evaluations"), awa, null)).get("aSaisir").get(0);
        assertThat(aSaisir.get("saisies").asLong()).isEqualTo(1);
        assertThat(aSaisir.get("total").asLong()).isEqualTo(notes.size());
        ok(envoyer(post("/web-api/enseignant/evaluations/" + evId + "/publier"), awa, null));
        assertThat(ok(envoyer(get("/web-api/enseignant/evaluations"), awa, null)).get("publiees").findValuesAsText("id")).contains(String.valueOf(evId));

        // Cahier de textes
        JsonNode cahier = ok(envoyer(get("/web-api/enseignant/cahier"), awa, null));
        String cle = cahier.get("enseignements").get(0).get("cle").asText();
        cahier = ok(envoyer(post("/web-api/enseignant/cahier"), awa, java.util.Map.of("enseignement", cle, "date", LocalDate.now().toString(), "contenu", "Leçon 1")));
        assertThat(cahier.get("seances").size()).isEqualTo(1);
        long sId = cahier.get("seances").get(0).get("id").asLong();
        cahier = ok(envoyer(put("/web-api/enseignant/cahier/" + sId), awa, java.util.Map.of("enseignement", cle, "date", LocalDate.now().toString(), "contenu", "Leçon 1 bis")));
        assertThat(cahier.get("seances").get(0).get("contenu").asText()).isEqualTo("Leçon 1 bis");
        assertThat(envoyer(post("/web-api/enseignant/cahier"), awa, java.util.Map.of("enseignement", "n'importe", "date", LocalDate.now().toString())).getResponse().getStatus()).isEqualTo(400);
        assertThat(ok(envoyer(delete("/web-api/enseignant/cahier/" + sId), awa, null)).get("seances").size()).isZero();

        // Discipline : seulement ses propres élèves
        JsonNode disc = ok(envoyer(get("/web-api/enseignant/discipline"), awa, null));
        assertThat(disc.get("eleves").findValuesAsText("id")).contains(String.valueOf(eleve.getId()));
        String nature = disc.get("natures").get(0).get("code").asText();
        disc = ok(envoyer(post("/web-api/enseignant/discipline"), awa, java.util.Map.of("eleveId", eleve.getId(), "nature", nature, "description", "Bavardages répétés")));
        assertThat(disc.get("incidents").size()).isEqualTo(1);
        assertThat(envoyer(post("/web-api/enseignant/discipline"), prof, java.util.Map.of("eleveId", eleve.getId(), "nature", nature, "description", "X")).getResponse().getStatus())
                .isEqualTo(400);

        // Banque : la page locale répond même sans API bancaire ; pas de compte → pas de solde
        JsonNode banque = ok(envoyer(get("/web-api/enseignant/banque"), awa, null));
        assertThat(banque.get("compte").isNull()).isTrue();
        assertThat(banque.get("fiche").get("email").asText()).isEqualTo("awa@test.ci");
        assertThat(ok(envoyer(get("/web-api/enseignant/banque/salaires"), awa, null)).size()).isZero();
        assertThat(envoyer(post("/web-api/enseignant/banque/recevoir-salaire"), awa, null).getResponse().getStatus()).isEqualTo(400);
        assertThat(envoyer(post("/web-api/enseignant/banque/ouvrir"), awa, java.util.Map.of("prenom", "Awa")).getResponse().getStatus()).isEqualTo(400);
    }
}
