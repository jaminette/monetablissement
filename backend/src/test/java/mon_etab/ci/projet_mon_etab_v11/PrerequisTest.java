package mon_etab.ci.projet_mon_etab_v11;

import mon_etab.ci.projet_mon_etab_v11.entity.Classe;
import mon_etab.ci.projet_mon_etab_v11.repository.ClasseRepository;
import mon_etab.ci.projet_mon_etab_v11.repository.ParametresEtablissementRepository;
import mon_etab.ci.projet_mon_etab_v11.service.ParametresService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ordre de mise en service : établissement → classes/matières → enseignants → élèves → cours. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@WithMockUser(username = "admin@test.ci", roles = "ADMIN")
class PrerequisTest {

    @Autowired MockMvc mvc;
    @Autowired ParametresService parametresService;
    @Autowired ParametresEtablissementRepository parametresRepository;
    @Autowired ClasseRepository classeRepository;

    @BeforeEach
    void etablissementVierge() {
        parametresRepository.deleteAll();
    }

    private void nommerEtablissement() {
        var p = parametresService.get();
        p.setNom("Lycée de test");
        parametresService.enregistrer(p);
    }

    @Test
    void sansEtablissementOnNePeutPasCreerDeClasse() throws Exception {
        mvc.perform(get("/dirigeant/classes/nouvelle"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/dirigeant/parametres?error=*"));
        mvc.perform(get("/dirigeant/matieres/nouvelle"))
                .andExpect(redirectedUrlPattern("/dirigeant/parametres?error=*"));
    }

    @Test
    void avecEtablissementOnPeutCreerUneClasse() throws Exception {
        nommerEtablissement();
        mvc.perform(get("/dirigeant/classes/nouvelle")).andExpect(status().isOk());
    }

    @Test
    void sansClasseOnNePeutPasInscrireDEleve() throws Exception {
        nommerEtablissement();
        mvc.perform(get("/dirigeant/eleves/nouveau"))
                .andExpect(redirectedUrlPattern("/dirigeant/classes/nouvelle?error=*"));
    }

    @Test
    void avecUneClasseOnPeutInscrireUnEleve() throws Exception {
        nommerEtablissement();
        classeRepository.save(Classe.builder().nom("6ème A").build());
        mvc.perform(get("/dirigeant/eleves/nouveau")).andExpect(status().isOk());
    }

    @Test
    void sansMatiereOnNePeutPasAjouterDEnseignant() throws Exception {
        nommerEtablissement();
        classeRepository.save(Classe.builder().nom("6ème A").build());
        mvc.perform(get("/dirigeant/enseignants/nouveau"))
                .andExpect(redirectedUrlPattern("/dirigeant/matieres/nouvelle?error=*"));
    }

    @Test
    void sansEnseignantOnNePeutPasPlanifierDeCours() throws Exception {
        nommerEtablissement();
        mvc.perform(get("/dirigeant/cours/nouveau")).andExpect(status().is3xxRedirection());
    }

    @Test
    void universiteSansFiliereOnNePeutPasCreerDeClasse() throws Exception {
        var p = parametresService.get();
        p.setNom("Université de test");
        p.setTypeEtablissement(mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SUPERIEUR);
        parametresService.enregistrer(p);
        mvc.perform(get("/dirigeant/classes/nouvelle"))
                .andExpect(redirectedUrlPattern("/dirigeant/filieres/nouvelle?error=*"));
        mvc.perform(get("/dirigeant/filieres/nouvelle")).andExpect(status().isOk());
    }
}
