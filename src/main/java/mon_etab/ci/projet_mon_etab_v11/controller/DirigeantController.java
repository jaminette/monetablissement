package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.dto.*;
import mon_etab.ci.projet_mon_etab_v11.service.inter.*;
import mon_etab.ci.projet_mon_etab_v11.entity.SalaryPayout;
import mon_etab.ci.projet_mon_etab_v11.entity.SchoolBankConfig;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/dirigeants")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class DirigeantController {

    private final DirigeantService dirigeantService;
    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final ParentService parentService;
    private final ClasseService classeService;
    private final CoursService coursService;
    private final SalaryPayoutService salaryPayoutService;
    private final BankIntegrationService bankIntegrationService;
    private final SchoolBankConfigService schoolBankConfigService;

    // ===== PROFIL DIRIGEANT =====
    @GetMapping("/{dirigeantId}")
    public ResponseEntity<DirigeantDTO> getProfilDirigeant(@PathVariable Long dirigeantId) {
        DirigeantDTO dirigeant = dirigeantService.getDirigeantById(dirigeantId);
        return ResponseEntity.ok(dirigeant);
    }

    // ===== GESTION DU PERSONNEL =====
    
    // Gestion des Enseignants
    @GetMapping("/{dirigeantId}/enseignants")
    public ResponseEntity<List<EnseignantDTO>> getTousLesEnseignants(@PathVariable Long dirigeantId) {
        List<EnseignantDTO> enseignants = enseignantService.getAllEnseignants();
        return ResponseEntity.ok(enseignants);
    }

    @PostMapping("/{dirigeantId}/enseignants")
    public ResponseEntity<EnseignantDTO> creerEnseignant(
            @PathVariable Long dirigeantId,
            @RequestBody EnseignantDTO enseignantDTO) {
        EnseignantDTO enseignant = enseignantService.addEnseignant(enseignantDTO);
        return ResponseEntity.ok(enseignant);
    }

    @PutMapping("/{dirigeantId}/enseignants/{enseignantId}")
    public ResponseEntity<EnseignantDTO> modifierEnseignant(
            @PathVariable Long dirigeantId,
            @PathVariable Long enseignantId,
            @RequestBody EnseignantDTO enseignantDTO) {
        EnseignantDTO enseignant = enseignantService.updateEnseignant(enseignantId, enseignantDTO);
        return ResponseEntity.ok(enseignant);
    }

    @DeleteMapping("/{dirigeantId}/enseignants/{enseignantId}")
    public ResponseEntity<String> supprimerEnseignant(
            @PathVariable Long dirigeantId,
            @PathVariable Long enseignantId) {
        enseignantService.deleteEnseignant(enseignantId);
        return ResponseEntity.ok("Enseignant supprimé avec succès");
    }

    // Gestion des Élèves
    @GetMapping("/{dirigeantId}/eleves")
    public ResponseEntity<List<EleveDTO>> getTousLesEleves(@PathVariable Long dirigeantId) {
        List<EleveDTO> eleves = eleveService.getAllEleves();
        return ResponseEntity.ok(eleves);
    }

    @PostMapping("/{dirigeantId}/eleves")
    public ResponseEntity<EleveDTO> inscrireEleve(
            @PathVariable Long dirigeantId,
            @RequestBody EleveDTO eleveDTO) {
        EleveDTO eleve = eleveService.addEleve(eleveDTO);
        return ResponseEntity.ok(eleve);
    }

    @PutMapping("/{dirigeantId}/eleves/{eleveId}")
    public ResponseEntity<EleveDTO> modifierEleve(
            @PathVariable Long dirigeantId,
            @PathVariable Long eleveId,
            @RequestBody EleveDTO eleveDTO) {
        EleveDTO eleve = eleveService.updateEleve(eleveId, eleveDTO);
        return ResponseEntity.ok(eleve);
    }

    @DeleteMapping("/{dirigeantId}/eleves/{eleveId}")
    public ResponseEntity<String> supprimerEleve(
            @PathVariable Long dirigeantId,
            @PathVariable Long eleveId) {
        eleveService.deleteEleve(eleveId);
        return ResponseEntity.ok("Élève supprimé avec succès");
    }

    // Gestion des Parents
    @GetMapping("/{dirigeantId}/parents")
    public ResponseEntity<List<ParentDTO>> getTousLesParents(@PathVariable Long dirigeantId) {
        List<ParentDTO> parents = parentService.getAllParents();
        return ResponseEntity.ok(parents);
    }

    @PostMapping("/{dirigeantId}/parents")
    public ResponseEntity<ParentDTO> creerParent(
            @PathVariable Long dirigeantId,
            @RequestBody ParentDTO parentDTO) {
        ParentDTO parent = parentService.addParent(parentDTO);
        return ResponseEntity.ok(parent);
    }

    // ===== GESTION DES CLASSES =====
    @GetMapping("/{dirigeantId}/classes")
    public ResponseEntity<List<ClasseDTO>> getToutesLesClasses(@PathVariable Long dirigeantId) {
        List<ClasseDTO> classes = classeService.getAllClasses();
        return ResponseEntity.ok(classes);
    }

    @PostMapping("/{dirigeantId}/classes")
    public ResponseEntity<ClasseDTO> creerClasse(
            @PathVariable Long dirigeantId,
            @RequestBody ClasseDTO classeDTO) {
        ClasseDTO classe = classeService.addClasse(classeDTO);
        return ResponseEntity.ok(classe);
    }

    // ===== PAIE ENSEIGNANTS =====
    // Générer le salaire en attente pour un enseignant (mois courant)
    @PostMapping("/{dirigeantId}/payroll/teachers/{enseignantId}/generate")
    public ResponseEntity<SalaryPayout> generatePendingForTeacher(
            @PathVariable Long dirigeantId,
            @PathVariable Long enseignantId,
            @RequestParam(value = "currency", defaultValue = "XOF") String currency) {
        EnseignantDTO ens = enseignantService.getEnseignantById(enseignantId);
        if (ens == null || ens.getSalaire() == null || ens.getSalaire() <= 0) {
            return ResponseEntity.badRequest().build();
        }
        SalaryPayout p = salaryPayoutService.ensurePendingForTeacherCurrentMonth(enseignantId, ens.getSalaire(), currency);
        return ResponseEntity.ok(p);
    }

    // Générer les salaires en attente (batch) pour tous les enseignants actifs
    @PostMapping("/{dirigeantId}/payroll/generate-all")
    public ResponseEntity<Map<String, Object>> generatePendingForAllTeachers(
            @PathVariable Long dirigeantId,
            @RequestParam(value = "currency", defaultValue = "XOF") String currency) {
        List<EnseignantDTO> enseignants = enseignantService.getAllEnseignants();
        int created = 0;
        int skipped = 0;
        for (EnseignantDTO e : enseignants) {
            try {
                if (e.getSalaire() != null && e.getSalaire() > 0) {
                    salaryPayoutService.ensurePendingForTeacherCurrentMonth(e.getId(), e.getSalaire(), currency);
                    created++;
                } else {
                    skipped++;
                }
            } catch (Exception ex) {
                skipped++;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("created", created);
        result.put("skipped", skipped);
        result.put("total", enseignants.size());
        return ResponseEntity.ok(result);
    }

    // ===== BANQUE ÉTABLISSEMENT =====
    // Créer le compte bancaire de l'établissement via l'API privée d'intégration
    @PostMapping("/{dirigeantId}/bank/school-account/create-integration")
    public ResponseEntity<CreateAccountResponse> createSchoolBankAccountIntegration(
            @PathVariable Long dirigeantId,
            @RequestBody CreateEstablishmentAccountRequest request) {
        CreateAccountResponse resp = bankIntegrationService.createEstablishmentAccount(request);
        if (resp != null && resp.getAccountId() != null && ("ACTIVE".equalsIgnoreCase(resp.getStatus()) || "PENDING".equalsIgnoreCase(resp.getStatus()))) {
            schoolBankConfigService.setSchoolAccountId(resp.getAccountId());
        }
        return ResponseEntity.ok(resp);
    }

    // Créer le compte bancaire de l'établissement via l'API bancaire
    @PostMapping("/{dirigeantId}/bank/school-account/create")
    public ResponseEntity<CreateAccountResponse> createSchoolBankAccount(
            @PathVariable Long dirigeantId,
            @RequestBody CreateCorporateAccountRequest request) {
        // Appel API pour créer un compte corporate pour l'établissement
        CreateAccountResponse resp = bankIntegrationService.createCorporateAccount(request);
        // Si succès, persister l'accountId pour usage ultérieur
        if (resp != null && resp.getAccountId() != null && ("ACTIVE".equalsIgnoreCase(resp.getStatus()) || "PENDING".equalsIgnoreCase(resp.getStatus()))) {
            schoolBankConfigService.setSchoolAccountId(resp.getAccountId());
        }
        return ResponseEntity.ok(resp);
    }

    // Enregistrer manuellement l'ID du compte bancaire de l'établissement (si créé ailleurs)
    @PutMapping("/{dirigeantId}/bank/school-account/id")
    public ResponseEntity<SchoolBankConfig> setSchoolAccountId(
            @PathVariable Long dirigeantId,
            @RequestParam("accountId") String accountId) {
        SchoolBankConfig cfg = schoolBankConfigService.setSchoolAccountId(accountId);
        return ResponseEntity.ok(cfg);
    }
}