package mon_etab.ci.projet_mon_etab_v11.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Stockage des photos (élèves, enseignants) sur disque, dans app.uploads.dir. */
@Service
public class PhotoService {

    public static final Set<String> DOSSIERS = Set.of("eleves", "enseignants");
    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final Path racine;

    public PhotoService(@Value("${app.uploads.dir:uploads}") String dossier) {
        this.racine = Path.of(dossier).toAbsolutePath().normalize();
    }

    /** Enregistre la photo et renvoie son chemin relatif (« eleves/xxx.jpg »), ou null si aucun fichier. */
    public String enregistrer(MultipartFile fichier, String dossier) {
        if (fichier == null || fichier.isEmpty()) {
            return null;
        }
        if (!DOSSIERS.contains(dossier)) {
            throw new IllegalArgumentException("Dossier de photo inconnu");
        }
        String type = fichier.getContentType() == null ? "" : fichier.getContentType();
        String ext = extension(fichier.getOriginalFilename());
        if (!type.startsWith("image/") || !EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("La photo doit être une image JPG, PNG ou WebP.");
        }
        String nom = UUID.randomUUID() + "." + ext;
        try (InputStream in = fichier.getInputStream()) {
            Path cible = racine.resolve(dossier);
            Files.createDirectories(cible);
            Files.copy(in, cible.resolve(nom), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'enregistrer la photo", e);
        }
        return dossier + "/" + nom;
    }

    /** Fichier d'une photo, ou null si le chemin est invalide ou absent. */
    public Path fichier(String dossier, String nom) {
        if (!DOSSIERS.contains(dossier) || nom == null || !nom.matches("[A-Za-z0-9._-]+")) {
            return null;
        }
        Path p = racine.resolve(dossier).resolve(nom).normalize();
        return p.startsWith(racine) && Files.isRegularFile(p) ? p : null;
    }

    /** URL d'affichage d'une photo enregistrée (null si aucune). */
    public static String url(String photoPath) {
        if (photoPath == null || photoPath.isBlank() || photoPath.startsWith("uploads/")) {
            return null; // anciens chemins jamais écrits sur disque
        }
        return "/photos/" + photoPath;
    }

    private static String extension(String nom) {
        if (nom == null || !nom.contains(".")) return "";
        return nom.substring(nom.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
