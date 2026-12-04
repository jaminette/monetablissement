package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.PhotoService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/** Affichage des photos enregistrées (utilisateurs connectés uniquement). */
@RestController
@RequiredArgsConstructor
public class PhotoController {

    private final PhotoService photoService;

    @GetMapping("/photos/{dossier}/{nom}")
    public ResponseEntity<Resource> photo(@PathVariable String dossier, @PathVariable String nom) {
        var fichier = photoService.fichier(dossier, nom);
        if (fichier == null) {
            return ResponseEntity.notFound().build();
        }
        Resource r = new FileSystemResource(fichier);
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(r).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePrivate())
                .body(r);
    }
}
