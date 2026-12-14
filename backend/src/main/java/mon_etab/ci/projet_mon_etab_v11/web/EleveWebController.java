package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import mon_etab.ci.projet_mon_etab_v11.service.CalendrierScolaire;
import mon_etab.ci.projet_mon_etab_v11.service.inter.NoteService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;
import java.util.Objects;

/** Espace Élève (Angular) : tableau de bord, notes, absences, emploi du temps, vie scolaire, profil. */
@RestController
@RequestMapping("/web-api/eleve")
@RequiredArgsConstructor
public class EleveWebController {

    private final EleveRepository eleveRepository;
    private final FamilleVue vue;
    private final NoteService noteService;
    private final CalendrierScolaire calendrier;

    /** Fiche du profil (élève et parent) : en-tête, indicateurs et coordonnées. */
    public record Indicateur(String icone, String couleur, String titre, String valeur, String aide) {}
    public record Champ(String libelle, String valeur) {}
    public record FicheProfil(String role, String identifiant, String prenom, String nom, String photo, String annee, List<Indicateur> indicateurs,
                              List<Champ> champs, String pied) {}

    @GetMapping("/tableau-de-bord")
    @Transactional(readOnly = true)
    public FamilleVue.Suivi tableauDeBord(Principal principal) {
        return vue.suivi(moi(principal), 5, 5);
    }

    @GetMapping("/notes")
    @Transactional(readOnly = true)
    public FamilleVue.Bulletin notes(Principal principal) {
        return vue.bulletin(moi(principal));
    }

    @GetMapping("/absences")
    @Transactional(readOnly = true)
    public FamilleVue.Absences absences(Principal principal) {
        return vue.absences(moi(principal));
    }

    @GetMapping("/emploi-du-temps")
    @Transactional(readOnly = true)
    public FamilleVue.Edt emploiDuTemps(Principal principal) {
        return vue.edt(moi(principal));
    }

    @GetMapping("/vie-scolaire")
    @Transactional(readOnly = true)
    public List<FamilleVue.VieScolaire> vieScolaire(Principal principal) {
        return List.of(vue.vieScolaire(moi(principal)));
    }

    @GetMapping("/profil")
    @Transactional(readOnly = true)
    public FicheProfil profil(Principal principal) {
        Eleve e = moi(principal);
        var a = vue.absences(e);
        var notes = noteService.getNotesByEleve(e.getId());
        double moy = notes.stream().map(n -> n.getValeur()).filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().orElse(0);
        return new FicheProfil("Élève", String.format("ELV%05d", e.getId()), e.getPrenom(), e.getNom(), FamilleVue.court(e).photo(),
                calendrier.getLibelleAnnee(),
                List.of(new Indicateur("fa-star-half-stroke", "#1F8F5A", "Moyenne générale", notes.isEmpty() ? "—" : String.format("%.2f", moy).replace('.', ','),
                                notes.size() + " note(s)"),
                        new Indicateur("fa-user-xmark", "#B42318", "Absences", String.valueOf(a.absences()), null),
                        new Indicateur("fa-clock", "#D9822B", "Retards", String.valueOf(a.retards()), null)),
                List.of(new Champ("Classe", e.getClasse() != null ? e.getClasse().getNom() : null), new Champ("Matricule", e.getMatricule()),
                        new Champ("Adresse e-mail", e.getEmail()), new Champ("Date de naissance", e.getDateNaissance() != null
                                ? String.format("%1$td/%1$tm/%1$tY", e.getDateNaissance()) : null),
                        new Champ("Nationalité", e.getNationalite())),
                "Une information est inexacte ? Signalez-la à l'administration.");
    }

    private Eleve moi(Principal principal) {
        return eleveRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux élèves."));
    }
}
