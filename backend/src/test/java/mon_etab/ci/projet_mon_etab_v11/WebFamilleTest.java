package mon_etab.ci.projet_mon_etab_v11;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import mon_etab.ci.projet_mon_etab_v11.entity.Absence;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceStatus;
import mon_etab.ci.projet_mon_etab_v11.enums.AbsenceType;
import mon_etab.ci.projet_mon_etab_v11.repository.AbsenceRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.EnseignantRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** API Angular des espaces Parent et Élève : consultation, enfants rattachés seulement, justification, rendez-vous ; accès réservé. */
@SpringBootTest(properties = {"app.demo-data.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:webfamille;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;NON_KEYWORDS=MONTH,YEAR,VALUE"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebFamilleTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EleveRepository eleves;
    @Autowired EnseignantRepository enseignants;
    @Autowired AbsenceRepository absences;
    private final RequestPostProcessor parent = user("parent@etab.ci").roles("PARENT");
    private final RequestPostProcessor eleve = user("eleve@etab.ci").roles("STUDENT");

    private MvcResult envoyer(MockHttpServletRequestBuilder r, RequestPostProcessor qui, Object corps) throws Exception {
        if (corps != null) {
            r = r.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps));
        }
        return mvc.perform(r.with(qui).with(csrf())).andReturn();
    }

    private int statut(MockHttpServletRequestBuilder r, RequestPostProcessor qui, Object corps) throws Exception {
        return envoyer(r, qui, corps).getResponse().getStatus();
    }

    private JsonNode ok(MockHttpServletRequestBuilder r, RequestPostProcessor qui, Object corps) throws Exception {
        MvcResult m = envoyer(r, qui, corps);
        String texte = m.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(m.getResponse().getStatus()).as(texte).isEqualTo(200);
        return json.readTree(texte);
    }

    @Test
    void pagesDeLEleve() throws Exception {
        var moi = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        JsonNode accueil = ok(get("/web-api/eleve/tableau-de-bord"), eleve, null);
        assertThat(accueil.get("eleve").get("id").asLong()).isEqualTo(moi.getId());
        assertThat(accueil.get("dernieresNotes").isArray()).isTrue();
        assertThat(accueil.get("coursDuJour").isArray()).isTrue();

        JsonNode notes = ok(get("/web-api/eleve/notes"), eleve, null);
        assertThat(notes.get("periodes").size()).isGreaterThanOrEqualTo(2);
        assertThat(notes.get("periodes").findValuesAsText("courante")).contains("true");
        assertThat(ok(get("/web-api/eleve/absences"), eleve, null).get("liste").isArray()).isTrue();
        assertThat(ok(get("/web-api/eleve/emploi-du-temps"), eleve, null).get("cours").isArray()).isTrue();
        JsonNode vie = ok(get("/web-api/eleve/vie-scolaire"), eleve, null);
        assertThat(vie.size()).isEqualTo(1);
        JsonNode profil = ok(get("/web-api/eleve/profil"), eleve, null);
        assertThat(profil.get("identifiant").asText()).startsWith("ELV");
        assertThat(profil.get("champs").isArray()).isTrue();
    }

    @Test
    void pagesDuParent() throws Exception {
        var enfant = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        var autre = eleves.findByEmail("sophie@etab.ci").orElseThrow();

        JsonNode accueil = ok(get("/web-api/parent/tableau-de-bord"), parent, null);
        assertThat(accueil.get("enfants").findValuesAsText("id")).contains(String.valueOf(enfant.getId()));
        assertThat(accueil.get("suivi").get("eleve").get("id").asLong()).isEqualTo(enfant.getId());
        // Un élève qui n'est pas le sien est ignoré : on retombe sur ses enfants
        assertThat(ok(get("/web-api/parent/tableau-de-bord?enfant=" + autre.getId()), parent, null).get("suivi").get("eleve").get("id").asLong())
                .isEqualTo(enfant.getId());

        String base = "/web-api/parent/enfants/" + enfant.getId();
        assertThat(ok(get(base + "/notes"), parent, null).get("eleve").get("id").asLong()).isEqualTo(enfant.getId());
        assertThat(ok(get(base + "/absences"), parent, null).get("liste").isArray()).isTrue();
        assertThat(ok(get(base + "/emploi-du-temps"), parent, null).get("cours").isArray()).isTrue();
        for (String page : new String[] {"notes", "absences", "emploi-du-temps"}) {
            assertThat(statut(get("/web-api/parent/enfants/" + autre.getId() + "/" + page), parent, null)).as(page).isEqualTo(403);
        }
        assertThat(ok(get("/web-api/parent/vie-scolaire"), parent, null).size()).isEqualTo(accueil.get("enfants").size());
        assertThat(ok(get("/web-api/parent/contacts"), parent, null).isArray()).isTrue();
        assertThat(ok(get("/web-api/parent/scolarite"), parent, null).get("comptes").size()).isEqualTo(accueil.get("enfants").size());
        assertThat(ok(get("/web-api/parent/profil"), parent, null).get("role").asText()).isEqualTo("Parent");
    }

    @Test
    void justifierUneAbsence() throws Exception {
        var enfant = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        var autre = eleves.findByEmail("sophie@etab.ci").orElseThrow();
        Absence a = absences.save(Absence.builder().eleve(enfant).date(LocalDate.now()).type(AbsenceType.ABSENCE).statut(AbsenceStatus.UNJUSTIFIED).build());
        Absence b = absences.save(Absence.builder().eleve(autre).date(LocalDate.now()).type(AbsenceType.ABSENCE).statut(AbsenceStatus.UNJUSTIFIED).build());

        assertThat(statut(post("/web-api/parent/absences/" + a.getId() + "/justifier"), parent, Map.of("motif", " "))).isEqualTo(400);
        assertThat(statut(post("/web-api/parent/absences/" + a.getId() + "/justifier"), parent, Map.of("motif", "x".repeat(251)))).isEqualTo(400);
        assertThat(statut(post("/web-api/parent/absences/" + b.getId() + "/justifier"), parent, Map.of("motif", "Maladie"))).isEqualTo(403);
        JsonNode r = ok(post("/web-api/parent/absences/" + a.getId() + "/justifier"), parent, Map.of("motif", "Maladie"));
        assertThat(absences.findById(a.getId()).orElseThrow().getStatut()).isEqualTo(AbsenceStatus.JUSTIFIED);
        assertThat(r.get("liste").findValuesAsText("motif")).contains("Maladie");
        assertThat(statut(post("/web-api/parent/absences/" + a.getId() + "/justifier"), parent, Map.of("motif", "Encore"))).isEqualTo(400);
        assertThat(absences.findById(b.getId()).orElseThrow().getStatut()).isEqualTo(AbsenceStatus.UNJUSTIFIED);
    }

    @Test
    void demanderUnRendezVous() throws Exception {
        var enfant = eleves.findByEmail("eleve@etab.ci").orElseThrow();
        var autre = eleves.findByEmail("sophie@etab.ci").orElseThrow();
        long ensId = enseignants.findAll().get(0).getId();
        String demain = LocalDate.now().plusDays(1).toString();

        assertThat(ok(get("/web-api/parent/rendez-vous/enseignants?enfant=" + enfant.getId()), parent, null).isArray()).isTrue();
        assertThat(statut(get("/web-api/parent/rendez-vous/enseignants?enfant=" + autre.getId()), parent, null)).isEqualTo(403);
        assertThat(statut(post("/web-api/parent/rendez-vous"), parent,
                Map.of("enfantId", enfant.getId(), "enseignantId", ensId, "date", demain, "heure", "21:00"))).isEqualTo(400);
        assertThat(statut(post("/web-api/parent/rendez-vous"), parent,
                Map.of("enfantId", enfant.getId(), "enseignantId", ensId, "date", LocalDate.now().minusDays(1).toString(), "heure", "10:00"))).isEqualTo(400);
        assertThat(statut(post("/web-api/parent/rendez-vous"), parent,
                Map.of("enfantId", autre.getId(), "enseignantId", ensId, "date", demain, "heure", "10:00"))).isEqualTo(403);
        int avant = ok(get("/web-api/parent/rendez-vous"), parent, null).get("enAttente").asInt();
        JsonNode page = ok(post("/web-api/parent/rendez-vous"), parent,
                Map.of("enfantId", enfant.getId(), "enseignantId", ensId, "date", demain, "heure", "10:00", "motif", "Résultats"));
        assertThat(page.get("enAttente").asInt()).isEqualTo(avant + 1);
        assertThat(page.get("aVenir").findValuesAsText("motif")).contains("Résultats");
    }

    @Test
    void reserveAuxFamilles() throws Exception {
        RequestPostProcessor prof = user("prof@etab.ci").roles("TEACHER");
        RequestPostProcessor admin = user("admin@gmail.com").roles("ADMIN");
        assertThat(statut(get("/web-api/parent/enfants"), prof, null)).isEqualTo(403);
        assertThat(statut(get("/web-api/parent/enfants"), eleve, null)).isEqualTo(403);
        assertThat(statut(get("/web-api/eleve/notes"), admin, null)).isEqualTo(403);
        assertThat(statut(get("/web-api/eleve/notes"), parent, null)).isEqualTo(403);
        assertThat(mvc.perform(get("/web-api/parent/tableau-de-bord")).andReturn().getResponse().getStatus()).isEqualTo(401);
        assertThat(mvc.perform(get("/web-api/eleve/tableau-de-bord")).andReturn().getResponse().getStatus()).isEqualTo(401);
        // L'accueil envoie chacun vers son espace Angular
        assertThat(mvc.perform(get("/").with(parent)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/app/parent");
        assertThat(mvc.perform(get("/").with(eleve)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/app/eleve");
    }
}
