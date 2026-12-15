package mon_etab.ci.projet_mon_etab_v11.web;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.CarteScolaireService;
import mon_etab.ci.projet_mon_etab_v11.service.CarteScolaireService.Carte;
import mon_etab.ci.projet_mon_etab_v11.service.CarteScolaireService.Entete;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ClasseService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.ParentService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Cartes scolaires (Angular) : l'élève voit la sienne, le parent celles de ses enfants, la direction celle d'une fiche
 * ou de toute une classe. La photo se change depuis la carte, par les mêmes personnes.
 * Les droits par chemin sont posés dans SecurityConfig (élève, parent, direction ou domaine « Élèves »).
 */
@RestController
@RequiredArgsConstructor
public class CartesWebController {

    private final CarteScolaireService cartes;
    private final ParentService parents;
    private final ClasseService classes;
    private final PhotoService photos;

    public record PageCartes(String titre, Entete entete, List<Carte> cartes, LocalDate aujourdhui) {}

    private PageCartes page(String titre, List<Carte> liste) {
        return new PageCartes(titre, cartes.entete(), liste, LocalDate.now());
    }

    // ── Élève ──
    @GetMapping("/web-api/eleve/carte")
    public PageCartes maCarte(Principal principal) {
        return page("Ma carte", maCarteListe(principal));
    }

    @PostMapping("/web-api/eleve/carte/photo")
    public PageCartes maPhoto(@RequestParam("photo") MultipartFile photo, Principal principal) {
        Long id = cartes.idParEmail(principal.getName());
        if (id == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fiche introuvable.");
        changer(id, photo);
        return maCarte(principal);
    }

    private List<Carte> maCarteListe(Principal principal) {
        Long id = cartes.idParEmail(principal.getName());
        Carte c = id == null ? null : cartes.carte(id);
        return c == null ? List.of() : List.of(c);
    }

    // ── Parent ──
    @GetMapping("/web-api/parent/cartes")
    public PageCartes cartesEnfants(Principal principal) {
        var parent = parents.getParentByEmail(principal.getName());
        List<Carte> liste = parent == null || parent.getEnfants() == null ? List.of()
                : parent.getEnfants().stream().map(e -> cartes.carte(e.getId())).filter(Objects::nonNull).toList();
        return page("Cartes de mes enfants", liste);
    }

    @PostMapping("/web-api/parent/cartes/{id}/photo")
    public PageCartes photoEnfant(@PathVariable Long id, @RequestParam("photo") MultipartFile photo, Principal principal) {
        if (!principal.getName().equalsIgnoreCase(String.valueOf(cartes.emailParent(id)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne pouvez modifier que la photo de vos enfants.");
        }
        changer(id, photo);
        return cartesEnfants(principal);
    }

    // ── Direction ──
    @GetMapping("/web-api/direction/eleves/{id}/carte")
    public PageCartes carteEleve(@PathVariable Long id) {
        Carte c = cartes.carte(id);
        if (c == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fiche introuvable.");
        return page(c.prenom() + " " + c.nom(), List.of(c));
    }

    @PostMapping("/web-api/direction/eleves/{id}/carte/photo")
    public PageCartes photoEleve(@PathVariable Long id, @RequestParam("photo") MultipartFile photo) {
        if (cartes.carte(id) == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fiche introuvable.");
        changer(id, photo);
        return carteEleve(id);
    }

    @GetMapping("/web-api/direction/classes/{id}/cartes")
    public PageCartes cartesClasse(@PathVariable Long id) {
        String nom;
        try {
            nom = classes.getClasseById(id).getNom();
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable.");
        }
        return page("Classe " + nom, cartes.cartesDeLaClasse(id));
    }

    private void changer(Long eleveId, MultipartFile photo) {
        String chemin = photos.enregistrer(photo, "eleves");
        if (chemin == null) throw new IllegalArgumentException("Choisissez une photo.");
        cartes.changerPhoto(eleveId, chemin);
    }
}
