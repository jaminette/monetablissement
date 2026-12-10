package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Affichage des montants (« 125 000 FCFA ») ; dans les gabarits : {@code ${@montants.f(x)}}. */
@Component("montants")
@RequiredArgsConstructor
public class Montants {

    private final ParametresService parametres;

    public String f(Long montant) {
        return montant == null ? "—" : nombre(montant) + " " + devise();
    }

    public String f(long montant) {
        return nombre(montant) + " " + devise();
    }

    /** Montant sans devise, pour les colonnes de tableau. */
    public String n(long montant) {
        return nombre(montant);
    }

    public String devise() {
        String d = parametres.devise();
        return d == null || d.isBlank() || d.equalsIgnoreCase("XOF") || d.equalsIgnoreCase("XAF") ? "FCFA" : d;
    }

    /** 125000 → « 125 000 » (espace simple, compatible PDF). */
    public static String nombre(long montant) {
        String s = Long.toString(Math.abs(montant));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) {
                sb.append(' ');
            }
            sb.append(s.charAt(i));
        }
        return (montant < 0 ? "-" : "") + sb;
    }
}
