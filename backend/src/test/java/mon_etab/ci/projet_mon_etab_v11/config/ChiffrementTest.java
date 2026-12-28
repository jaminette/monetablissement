package mon_etab.ci.projet_mon_etab_v11.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChiffrementTest {

    @Test
    void allerRetourEtCleChangee() {
        Chiffrement c = new Chiffrement("", "secret-jwt-de-test");
        String a = c.chiffrer("MK-1234"), b = c.chiffrer("MK-1234");
        assertThat(a).startsWith("v1:").doesNotContain("MK-1234").isNotEqualTo(b); // IV aléatoire
        assertThat(c.dechiffrer(a)).isEqualTo("MK-1234");
        assertThat(c.dechiffrer("ancienne-valeur-en-clair")).isEqualTo("ancienne-valeur-en-clair");
        assertThat(c.dechiffrer(null)).isNull();
        // Même secret : même clé ; clé dédiée ou autre secret : illisible
        assertThat(new Chiffrement("", "secret-jwt-de-test").dechiffrer(a)).isEqualTo("MK-1234");
        assertThatThrownBy(() -> new Chiffrement("une-cle-dediee-d-au-moins-trente-deux-caracteres", "secret-jwt-de-test").dechiffrer(a))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new Chiffrement("trop-courte", "x")).isInstanceOf(IllegalStateException.class);
        // Valeur altérée : refusée (authentification GCM)
        String altere = a.substring(0, a.length() - 4) + (a.endsWith("AAAA") ? "BBBB" : "AAAA");
        assertThatThrownBy(() -> c.dechiffrer(altere)).isInstanceOf(IllegalStateException.class);
    }
}
