package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.extern.slf4j.Slf4j;
import mon_etab.ci.projet_mon_etab_v11.enums.DomaineJournal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Sauvegardes de la base PostgreSQL avec pg_dump (format personnalisé, compressé), à la demande ou chaque nuit,
 * en gardant les N plus récentes. La restauration se fait hors de l'application, avec pg_restore.
 */
@Slf4j
@Service
public class SauvegardeService {

    /** Nom d'un fichier de sauvegarde : seul ce motif est lu ou servi (pas de chemin arbitraire). */
    static final Pattern NOM = Pattern.compile("monetab-\\d{8}-\\d{6}\\.dump");
    private static final Pattern URL_PG = Pattern.compile("jdbc:postgresql://([^:/?]+)(?::(\\d+))?/([^?]+).*");

    public record Fichier(String nom, long taille, LocalDateTime date) {
        public String tailleLisible() {
            return taille < 1024 * 1024 ? Math.max(1, taille / 1024) + " Ko" : String.format(Locale.FRENCH, "%.1f Mo", taille / (1024.0 * 1024));
        }
    }

    /** Base visée par pg_dump. */
    record Cible(String hote, String port, String base) {}

    private final String url, utilisateur, motDePasse, pgDump;
    private final Path dossier;
    private final boolean auto;
    private final int conserver;
    /** Paresseux : une sauvegarde peut précéder les migrations, avant que JPA (et donc le journal) existe. */
    private final org.springframework.beans.factory.ObjectProvider<JournalService> journal;

    public SauvegardeService(@Value("${spring.datasource.url:}") String url,
                             @Value("${spring.datasource.username:}") String utilisateur,
                             @Value("${spring.datasource.password:}") String motDePasse,
                             @Value("${app.sauvegarde.pg-dump:pg_dump}") String pgDump,
                             @Value("${app.sauvegarde.dossier:${user.home}/monetab-sauvegardes}") String dossier,
                             @Value("${app.sauvegarde.auto:false}") boolean auto,
                             @Value("${app.sauvegarde.conserver:14}") int conserver,
                             org.springframework.beans.factory.ObjectProvider<JournalService> journal) {
        this.url = url;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
        this.pgDump = pgDump;
        this.dossier = Paths.get(dossier).toAbsolutePath().normalize();
        this.auto = auto;
        this.conserver = Math.max(1, conserver);
        this.journal = journal;
    }

    public Path getDossier() {
        return dossier;
    }

    public boolean isAuto() {
        return auto;
    }

    public int getConserver() {
        return conserver;
    }

    /** Null si la base n'est pas PostgreSQL (les sauvegardes sont alors indisponibles). */
    public String getBase() {
        Cible c = cible(url);
        return c == null ? null : c.base();
    }

    static Cible cible(String url) {
        Matcher m = url == null ? null : URL_PG.matcher(url);
        if (m == null || !m.matches()) return null;
        return new Cible(m.group(1), m.group(2) != null ? m.group(2) : "5432", m.group(3));
    }

    /** Sauvegarde automatique, chaque nuit à 2 h 30 par défaut (app.sauvegarde.auto=true). */
    @Scheduled(cron = "${app.sauvegarde.cron:0 30 2 * * *}")
    public void sauvegardeNocturne() {
        if (!auto) return;
        try {
            sauvegarder();
        } catch (RuntimeException e) {
            log.error("Sauvegarde automatique impossible : {}", e.getMessage());
            journal.getObject().noterPour(null, DomaineJournal.SYSTEME, "Échec de la sauvegarde automatique", e.getMessage());
        }
    }

    public Fichier sauvegarder() {
        Fichier f = creer();
        journal.getObject().noterPour(null, DomaineJournal.SYSTEME, "Sauvegarde de la base", f.nom() + " · " + f.tailleLisible());
        return f;
    }

    /** Sauvegarde sans écrire au journal (avant les migrations, quand JPA n'est pas encore prêt). */
    public Fichier sauvegarderSansJournal() {
        return creer();
    }

    private synchronized Fichier creer() {
        Cible c = cible(url);
        if (c == null) {
            throw new IllegalStateException("Les sauvegardes ne fonctionnent qu'avec une base PostgreSQL.");
        }
        try {
            Files.createDirectories(dossier);
            String nom = "monetab-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".dump";
            Path cibleFichier = dossier.resolve(nom);
            Path partiel = dossier.resolve(nom + ".partiel");
            ProcessBuilder pb = new ProcessBuilder(pgDump, "--format=custom", "--no-owner", "--host=" + c.hote(), "--port=" + c.port(),
                    "--username=" + utilisateur, "--file=" + partiel, c.base());
            pb.environment().put("PGPASSWORD", motDePasse == null ? "" : motDePasse);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String sortie = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (!p.waitFor(15, TimeUnit.MINUTES)) {
                p.destroyForcibly();
                Files.deleteIfExists(partiel);
                throw new IllegalStateException("La sauvegarde a dépassé 15 minutes et a été interrompue.");
            }
            if (p.exitValue() != 0) {
                Files.deleteIfExists(partiel);
                throw new IllegalStateException("pg_dump a échoué : " + (sortie.length() > 300 ? sortie.substring(0, 300) : sortie));
            }
            verifier(partiel);
            Files.move(partiel, cibleFichier, StandardCopyOption.ATOMIC_MOVE);
            Fichier f = fichier(cibleFichier);
            purger();
            log.info("Sauvegarde créée : {} ({})", cibleFichier, f.tailleLisible());
            return f;
        } catch (IOException e) {
            throw new IllegalStateException("Sauvegarde impossible : " + e.getMessage()
                    + (e.getMessage() != null && e.getMessage().contains("pg_dump") ? " (pg_dump est-il installé ?)" : ""), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Sauvegarde interrompue.", e);
        }
    }

    /**
     * Relit le fichier avec pg_restore --list : une sauvegarde tronquée ou corrompue est refusée au lieu d'être
     * gardée (et de remplacer une bonne sauvegarde à la rotation).
     */
    private void verifier(Path fichier) throws IOException, InterruptedException {
        String pgRestore = pgDump.replaceAll("pg_dump(\\.exe)?$", "pg_restore$1");
        if (pgRestore.equals(pgDump)) {
            return;
        }
        Process p;
        try {
            p = new ProcessBuilder(pgRestore, "--list", fichier.toString()).redirectErrorStream(true).start();
        } catch (IOException e) {
            log.warn("pg_restore introuvable : la sauvegarde n'est pas relue ({})", e.getMessage());
            return;
        }
        String sortie = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        boolean fini = p.waitFor(5, TimeUnit.MINUTES);
        if (fini && p.exitValue() != 0 && sortie.contains("unsupported version")) {
            // pg_restore plus ancien que pg_dump : il ne sait pas relire le fichier, qui n'est pas en cause
            log.warn("Sauvegarde non relue : pg_restore est plus ancien que pg_dump ({}).", sortie.trim());
            return;
        }
        if (!fini || p.exitValue() != 0 || !sortie.contains("TABLE DATA")) {
            p.destroyForcibly();
            Files.deleteIfExists(fichier);
            throw new IllegalStateException("La sauvegarde produite est illisible et n'a pas été gardée.");
        }
    }

    /** Sauvegardes présentes, de la plus récente à la plus ancienne. */
    public List<Fichier> liste() {
        if (!Files.isDirectory(dossier)) return List.of();
        try (Stream<Path> s = Files.list(dossier)) {
            return s.filter(x -> NOM.matcher(x.getFileName().toString()).matches()).map(SauvegardeService::fichier)
                    .sorted(Comparator.comparing(Fichier::nom).reversed()).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** Fichier d'une sauvegarde à télécharger (nom contrôlé). */
    public Path chemin(String nom) {
        if (nom == null || !NOM.matcher(nom).matches()) {
            throw new IllegalArgumentException("Sauvegarde inconnue.");
        }
        Path p = dossier.resolve(nom).normalize();
        if (!p.startsWith(dossier) || !Files.isRegularFile(p)) {
            throw new IllegalArgumentException("Sauvegarde inconnue.");
        }
        return p;
    }

    void purger() throws IOException {
        List<Fichier> toutes = liste();
        for (int i = conserver; i < toutes.size(); i++) {
            Files.deleteIfExists(dossier.resolve(toutes.get(i).nom()));
        }
    }

    private static Fichier fichier(Path p) {
        try {
            return new Fichier(p.getFileName().toString(), Files.size(p),
                    LocalDateTime.ofInstant(Files.getLastModifiedTime(p).toInstant(), ZoneId.systemDefault()));
        } catch (IOException e) {
            return new Fichier(p.getFileName().toString(), 0, null);
        }
    }

    /** Commande de restauration à exécuter sur le serveur (application arrêtée). */
    public String commandeRestauration(String nom) {
        Cible c = cible(url);
        String base = c == null ? "monetablissement" : c.base();
        return "pg_restore --clean --if-exists --no-owner -h " + (c == null ? "localhost" : c.hote()) + " -p " + (c == null ? "5432" : c.port())
                + " -U " + (utilisateur == null || utilisateur.isBlank() ? "postgres" : utilisateur) + " -d " + base + " \"" + dossier.resolve(nom) + "\"";
    }
}
