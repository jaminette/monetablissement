package mon_etab.ci.projet_mon_etab_v11.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.entity.Eleve;
import mon_etab.ci.projet_mon_etab_v11.enums.Trimestre;
import mon_etab.ci.projet_mon_etab_v11.repository.EleveRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Cartes scolaires (élèves) et cartes d'étudiant (supérieur). */
@Service
@RequiredArgsConstructor
public class CarteScolaireService {

    private final EleveRepository eleveRepository;
    private final ParametresService parametresService;

    /** Données imprimées sur une carte. */
    public record Carte(Long id, String prenom, String nom, String initiales, String photoUrl,
                        LocalDate dateNaissance, String lieuNaissance, String nationalite, String numero,
                        String classe, String filiere, String niveau, String qrSvg,
                        String sexe, String contactNom, String contactTelephone) {}

    /** En-tête commun : établissement, année, validité, intitulé de la carte. */
    public record Entete(String etablissement, String sigle, String ville, String telephone,
                         String anneeScolaire, LocalDate validite, String intitule,
                         String adresse, String email,
                         boolean ivoirien, String ministere, String directionRegionale, String codeEtablissement) {}

    public Entete entete() {
        var p = parametresService.get();
        String annee = StringUtils.hasText(p.getAnneeScolaire()) ? p.getAnneeScolaire() : ParametresService.anneeScolaireCourante();
        int fin = Trimestre.anneeScolaire(LocalDate.now()) + 1;
        try {
            fin = Integer.parseInt(annee.substring(annee.length() - 4));
        } catch (Exception ignore) {
            // format libre : on garde l'année scolaire courante
        }
        // Modèle ivoirien : en-tête République / ministère / DRENA (pays non renseigné = Côte d'Ivoire)
        String pays = p.getPays() == null ? "" : java.text.Normalizer.normalize(p.getPays(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase();
        boolean ivoirien = pays.isBlank() || pays.contains("ivoire") || pays.equals("ci") || pays.equals("rci");
        var type = p.getTypeEtablissement() != null ? p.getTypeEtablissement() : mon_etab.ci.projet_mon_etab_v11.enums.TypeEtablissement.SECONDAIRE;
        String ministere = switch (type) {
            case SUPERIEUR -> "Ministère de l'Enseignement supérieur et de la Recherche scientifique";
            case PROFESSIONNEL -> "Ministère de l'Enseignement technique, de la Formation professionnelle et de l'Apprentissage";
            default -> "Ministère de l'Éducation nationale et de l'Alphabétisation";
        };
        boolean etudiant = "Étudiant".equals(parametresService.libelleEleve());
        String intitule = etudiant ? "Carte d'étudiant" : (ivoirien ? "Carte d'identité scolaire" : "Carte scolaire");
        return new Entete(parametresService.nomEtablissement(), p.getSigle(), p.getVille(), p.getTelephone(), annee,
                LocalDate.of(fin, 8, 31), intitule, p.getAdresse(), p.getEmail(),
                ivoirien, ministere, p.getDirectionRegionale(), p.getCodeEtablissement());
    }

    @Transactional(readOnly = true)
    public Carte carte(Long eleveId) {
        return eleveRepository.findById(eleveId).map(this::vers).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<Carte> cartesDeLaClasse(Long classeId) {
        return eleveRepository.findAll().stream()
                .filter(e -> e.getClasse() != null && classeId.equals(e.getClasse().getId()))
                .sorted(Comparator.comparing((Eleve e) -> e.getNom() == null ? "" : e.getNom())
                        .thenComparing(e -> e.getPrenom() == null ? "" : e.getPrenom()))
                .map(this::vers)
                .toList();
    }

    /** Enregistre la photo d'un inscrit (déjà validée et stockée par PhotoService). */
    @Transactional
    public void changerPhoto(Long eleveId, String photoPath) {
        eleveRepository.findById(eleveId).ifPresent(e -> {
            e.setPhotoPath(photoPath);
            eleveRepository.save(e);
        });
    }

    /** Identifiant du parent d'un inscrit (contrôle d'accès des parents). */
    @Transactional(readOnly = true)
    public String emailParent(Long eleveId) {
        return eleveRepository.findById(eleveId)
                .map(e -> e.getParent() != null ? e.getParent().getEmail() : null).orElse(null);
    }

    @Transactional(readOnly = true)
    public Long idParEmail(String email) {
        return eleveRepository.findByEmail(email).map(Eleve::getId).orElse(null);
    }

    private Carte vers(Eleve e) {
        String numero = StringUtils.hasText(e.getMatricule()) ? e.getMatricule()
                : StringUtils.hasText(e.getEleveCode()) ? e.getEleveCode() : String.format("%06d", e.getId());
        String prenom = e.getPrenom() == null ? "" : e.getPrenom().trim();
        String nom = e.getNom() == null ? "" : e.getNom().trim();
        String ini = ((prenom.isEmpty() ? "" : prenom.substring(0, 1)) + (nom.isEmpty() ? "" : nom.substring(0, 1))).toUpperCase();
        var c = e.getClasse();
        String qr = "CARTE|" + parametresService.nomEtablissement() + "|" + numero + "|" + nom.toUpperCase() + " " + prenom
                + "|" + (c != null ? c.getNom() : "") + "|" + entete().anneeScolaire();
        return new Carte(e.getId(), prenom, nom.toUpperCase(), ini, PhotoService.url(e.getPhotoPath()),
                e.getDateNaissance(), e.getLieuNaissance(), e.getNationalite(), numero,
                c != null ? c.getNom() : null,
                c != null && c.getFiliere() != null ? c.getFiliere().getNom() : null,
                c != null ? c.getNiveau() : null,
                qrSvg(qr),
                e.getSexe(),
                e.getParent() != null ? ((e.getParent().getPrenom() == null ? "" : e.getParent().getPrenom() + " ")
                        + (e.getParent().getNom() == null ? "" : e.getParent().getNom())).trim() : null,
                e.getParent() != null ? e.getParent().getTelephone() : null);
    }

    /** QR code en SVG (aucun fichier image, imprimable net). */
    static String qrSvg(String texte) {
        try {
            BitMatrix m = new QRCodeWriter().encode(texte, BarcodeFormat.QR_CODE, 0, 0,
                    Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 0,
                            EncodeHintType.CHARACTER_SET, "UTF-8"));
            StringBuilder d = new StringBuilder();
            for (int y = 0; y < m.getHeight(); y++) {
                for (int x = 0; x < m.getWidth(); x++) {
                    if (m.get(x, y)) d.append('M').append(x).append(',').append(y).append("h1v1h-1z");
                }
            }
            return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + m.getWidth() + " " + m.getHeight()
                    + "\" shape-rendering=\"crispEdges\"><path fill=\"#0B1F5C\" d=\"" + d + "\"/></svg>";
        } catch (WriterException e) {
            return "";
        }
    }
}
