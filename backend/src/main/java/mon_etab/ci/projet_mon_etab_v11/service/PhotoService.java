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

    public static final Set<String> DOSSIERS = Set.of("eleves", "enseignants", "logos");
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
        if (!vraieImage(fichier)) {
            throw new IllegalArgumentException("Le fichier n'est pas une image JPG, PNG ou WebP valide.");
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

    /** Vérifie la signature du fichier (le type annoncé par le navigateur ne suffit pas). */
    private static boolean vraieImage(MultipartFile fichier) {
        byte[] t = new byte[12];
        int n;
        try (InputStream in = fichier.getInputStream()) {
            n = in.readNBytes(t, 0, t.length);
        } catch (IOException e) {
            return false;
        }
        boolean jpeg = n >= 3 && (t[0] & 0xFF) == 0xFF && (t[1] & 0xFF) == 0xD8 && (t[2] & 0xFF) == 0xFF;
        boolean png = n >= 8 && (t[0] & 0xFF) == 0x89 && t[1] == 'P' && t[2] == 'N' && t[3] == 'G'
                && t[4] == 0x0D && t[5] == 0x0A && t[6] == 0x1A && t[7] == 0x0A;
        boolean webp = n >= 12 && t[0] == 'R' && t[1] == 'I' && t[2] == 'F' && t[3] == 'F' && t[8] == 'W' && t[9] == 'E' && t[10] == 'B' && t[11] == 'P';
        return jpeg || png || webp;
    }

    private static String extension(String nom) {
        if (nom == null || !nom.contains(".")) return "";
        return nom.substring(nom.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
