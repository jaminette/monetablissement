package mon_etab.ci.projet_mon_etab_v11.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class JournalInterceptorTest {

    @Test
    void leDetailNeContientJamaisDeSecret() {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/dirigeant/scolarite/eleves/12/encaisser");
        r.addParameter("montant", "50000");
        r.addParameter("mode", "ESPECES");
        r.addParameter("motDePasse", "secret-1");
        r.addParameter("nouveau", "secret-2");
        r.addParameter("code", "123456");
        r.addParameter("_csrf", "jeton-csrf");
        r.addParameter("inconnu", "valeur");
        String d = JournalInterceptor.detail("/dirigeant/scolarite/eleves/12/encaisser", r);
        assertThat(d).startsWith("/dirigeant/scolarite/eleves/12/encaisser").contains("montant=50000").contains("mode=ESPECES")
                .doesNotContain("secret").doesNotContain("123456").doesNotContain("jeton-csrf").doesNotContain("valeur");
    }
}
