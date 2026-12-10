package mon_etab.ci.projet_mon_etab_v11.service;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Bareme;
import mon_etab.ci.projet_mon_etab_v11.enums.StyleMention;
import mon_etab.ci.projet_mon_etab_v11.enums.SystemeNotation;
import mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement;
import mon_etab.ci.projet_mon_etab_v11.repository.BaremeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Barème de l'établissement : échelle de notation, seuils d'admission et de mentions, rang, système LMD.
 * Tant qu'il n'a pas été personnalisé, le barème recommandé pour le type d'établissement s'applique.
 * Les calculs se font sur 20 ; l'échelle ne sert qu'à l'affichage et aux seuils.
 */
@Service("baremeService")
@RequiredArgsConstructor
public class BaremeService {

    private final BaremeRepository repository;
    private final ParametresService parametres;

    /** Règles en vigueur (copie immuable). Seuils dans l'échelle affichée. */
    public record Regles(SystemeNotation systeme, StyleMention styleMention, int echelle, double seuilAdmission,
                         double seuilMention1, double seuilMention2, double seuilMention3, double seuilAvertissement,
                         boolean afficherRang, boolean compensation, Double noteEliminatoire) {

        public boolean lmd() {
            return systeme == SystemeNotation.CREDITS;
        }

        /** Note sur 20 → note dans l'échelle (arrondie au centième). */
        public Double versEchelle(Double sur20) {
            return sur20 == null ? null : Math.round(sur20 * echelle / 20.0 * 100) / 100.0;
        }

        /** Note dans l'échelle → note sur 20. */
        public Double sur20(Double note) {
            return note == null ? null : note * 20.0 / echelle;
        }

        public boolean admis(Double note) {
            return note != null && note >= seuilAdmission - 1e-9;
        }

        /** Mention du bulletin pour une moyenne exprimée dans l'échelle (null : aucune). */
        public String mention(Double m) {
            if (m == null) return null;
            if (styleMention == StyleMention.MENTIONS) {
                if (m >= seuilMention3) return "Très bien";
                if (m >= seuilMention2) return "Bien";
                if (m >= seuilMention1) return "Assez bien";
                if (m >= seuilAdmission) return "Passable";
                return null;
            }
            if (m >= seuilMention3) return "Félicitations";
            if (m >= seuilMention2) return "Encouragements";
            if (m >= seuilMention1) return "Tableau d'honneur";
            if (m < seuilAvertissement) return "Avertissement travail";
            return null;
        }

        public String libelleMention(int i) {
            return styleMention == StyleMention.MENTIONS
                    ? new String[]{"Assez bien", "Bien", "Très bien"}[i - 1]
                    : new String[]{"Tableau d'honneur", "Encouragements", "Félicitations"}[i - 1];
        }
    }

    private volatile Regles cache;

    public Regles regles() {
        Regles r = cache;
        if (r == null) {
            r = repository.findById(1L).map(BaremeService::regles).orElseGet(() -> regles(recommande(parametres.type())));
            cache = r;
        }
        return r;
    }

    /** true si le barème a été personnalisé (sinon il suit le type d'établissement). */
    public boolean personnalise() {
        return repository.existsById(1L);
    }

    /** À appeler quand le type d'établissement change. */
    public void oublier() {
        cache = null;
    }

    public static Bareme recommande(TypeEtablissement type) {
        Bareme b = Bareme.builder().id(1L).systeme(SystemeNotation.MOYENNES).styleMention(StyleMention.DISTINCTIONS).echelle(20)
                .seuilAdmission(10).seuilMention1(12).seuilMention2(14).seuilMention3(16).seuilAvertissement(8)
                .afficherRang(true).compensation(false).build();
        switch (type == null ? TypeEtablissement.SECONDAIRE : type) {
            case PRIMAIRE -> {
                b.setEchelle(10);
                b.setSeuilAdmission(5);
                b.setSeuilMention1(6);
                b.setSeuilMention2(7);
                b.setSeuilMention3(8);
                b.setSeuilAvertissement(4);
            }
            case SUPERIEUR -> {
                b.setSysteme(SystemeNotation.CREDITS);
                b.setStyleMention(StyleMention.MENTIONS);
                b.setAfficherRang(false);
                b.setCompensation(true);
            }
            case PROFESSIONNEL -> b.setStyleMention(StyleMention.MENTIONS);
            default -> { }
        }
        return b;
    }

    @Transactional(readOnly = true)
    public Bareme formulaire() {
        return repository.findById(1L).orElseGet(() -> recommande(parametres.type()));
    }

    @Transactional
    public void enregistrer(Bareme b) {
        int e = b.getEchelle();
        if (e != 10 && e != 20 && e != 100) {
            throw new IllegalArgumentException("L'échelle doit être 10, 20 ou 100.");
        }
        for (double s : new double[]{b.getSeuilAdmission(), b.getSeuilMention1(), b.getSeuilMention2(), b.getSeuilMention3()}) {
            if (s <= 0 || s > e) {
                throw new IllegalArgumentException("Les seuils doivent être compris entre 0 et " + e + ".");
            }
        }
        if (!(b.getSeuilMention1() <= b.getSeuilMention2() && b.getSeuilMention2() <= b.getSeuilMention3())) {
            throw new IllegalArgumentException("Les seuils des mentions doivent aller croissant.");
        }
        if (b.getSeuilMention1() < b.getSeuilAdmission()) {
            throw new IllegalArgumentException("La première mention ne peut pas être inférieure à la moyenne d'admission.");
        }
        if (b.getSeuilAvertissement() < 0 || b.getSeuilAvertissement() > b.getSeuilAdmission()) {
            throw new IllegalArgumentException("Le seuil d'avertissement doit être inférieur à la moyenne d'admission.");
        }
        if (b.getNoteEliminatoire() != null && (b.getNoteEliminatoire() < 0 || b.getNoteEliminatoire() >= b.getSeuilAdmission())) {
            throw new IllegalArgumentException("La note éliminatoire doit être inférieure à la moyenne de validation.");
        }
        b.setId(1L);
        if (b.getSysteme() == null) b.setSysteme(SystemeNotation.MOYENNES);
        if (b.getStyleMention() == null) b.setStyleMention(StyleMention.DISTINCTIONS);
        repository.save(b);
        cache = null;
    }

    /** Revient au barème recommandé pour le type d'établissement. */
    @Transactional
    public void retablir() {
        repository.deleteById(1L);
        cache = null;
    }

    private static Regles regles(Bareme b) {
        return new Regles(b.getSysteme(), b.getStyleMention(), b.getEchelle(), b.getSeuilAdmission(), b.getSeuilMention1(),
                b.getSeuilMention2(), b.getSeuilMention3(), b.getSeuilAvertissement(), b.isAfficherRang(), b.isCompensation(), b.getNoteEliminatoire());
    }
}
