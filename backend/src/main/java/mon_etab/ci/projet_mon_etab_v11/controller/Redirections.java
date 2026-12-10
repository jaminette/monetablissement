package mon_etab.ci.projet_mon_etab_v11.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Redirections avec message affiché dans le bandeau de la page d'arrivée (?success= / ?error=). */
final class Redirections {

    private Redirections() {
    }

    /**
     * Construit « redirect:chemin?cle=message » en encodant le message : sans encodage,
     * les accents arrivent illisibles (« crÃ©Ã© ») dans le navigateur.
     */
    static String message(String chemin, String cle, String texte) {
        String separateur = chemin.contains("?") ? "&" : "?";
        return "redirect:" + chemin + separateur + cle + "="
                + URLEncoder.encode(texte == null ? "" : texte, StandardCharsets.UTF_8);
    }
}
