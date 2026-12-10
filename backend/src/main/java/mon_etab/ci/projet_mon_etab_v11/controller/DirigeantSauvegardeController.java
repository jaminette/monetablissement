package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import mon_etab.ci.projet_mon_etab_v11.service.JournalService;
import mon_etab.ci.projet_mon_etab_v11.service.SauvegardeService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** Sauvegardes de la base (chef d'établissement). */
@Controller
@RequestMapping("/dirigeant/sauvegardes")
@RequiredArgsConstructor
public class DirigeantSauvegardeController {

    private final SauvegardeService sauvegardes;
    private final JournalService journal;

    @GetMapping
    public String index(Model model) {
        var liste = sauvegardes.liste();
        model.addAttribute("fichiers", liste);
        model.addAttribute("base", sauvegardes.getBase());
        model.addAttribute("dossier", sauvegardes.getDossier().toString());
        model.addAttribute("auto", sauvegardes.isAuto());
        model.addAttribute("conserver", sauvegardes.getConserver());
        model.addAttribute("restauration", sauvegardes.commandeRestauration(liste.isEmpty() ? "monetab-AAAAMMJJ-HHMMSS.dump" : liste.get(0).nom()));
        return "dirigeant/sauvegardes";
    }

    @PostMapping
    public String sauvegarder() {
        try {
            var f = sauvegardes.sauvegarder();
            return Redirections.message("/dirigeant/sauvegardes", "success", "Sauvegarde créée : " + f.nom() + " (" + f.tailleLisible() + ").");
        } catch (RuntimeException e) {
            return Redirections.message("/dirigeant/sauvegardes", "error", e.getMessage());
        }
    }

    @GetMapping("/{nom:.+}")
    public ResponseEntity<Resource> telecharger(@PathVariable String nom) {
        var chemin = sauvegardes.chemin(nom);
        journal.noter(DomaineJournal.SYSTEME, "Téléchargement d'une sauvegarde", nom);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nom).build().toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new FileSystemResource(chemin));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> introuvable(IllegalArgumentException e) {
        return ResponseEntity.status(404).body(e.getMessage());
    }
}
