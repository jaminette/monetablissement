package mon_etab.ci.projet_mon_etab_v11.controller;

import lombok.RequiredArgsConstructor;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EleveService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.EnseignantService;
import mon_etab.ci.projet_mon_etab_v11.service.inter.MatiereService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/statistiques")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class StatistiquesController {

    private final EleveService eleveService;
    private final EnseignantService enseignantService;
    private final MatiereService matiereService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getStatistiquesGlobales() {
        Map<String, Object> statistiques = new HashMap<>();

        // Nombre total d'élèves
        int totalEleves = eleveService.getAllEleves().size();

        // Nombre total de professeurs
        int totalProfesseurs = enseignantService.getAllEnseignants().size();

        // Nombre total de matières
        int totalMatieres = matiereService.getAllMatieres().size();

        statistiques.put("totalEleves", totalEleves);
        statistiques.put("totalProfesseurs", totalProfesseurs);
        statistiques.put("totalMatieres", totalMatieres);
        statistiques.put("message", "Statistiques globales de l'école");

        return ResponseEntity.ok(statistiques);
    }

    @GetMapping("/eleves")
    public ResponseEntity<Map<String, Object>> getStatistiquesEleves() {
        Map<String, Object> stats = new HashMap<>();

        int totalEleves = eleveService.getAllEleves().size();
        stats.put("totalEleves", totalEleves);
        stats.put("message", "Statistiques des élèves");

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/professeurs")
    public ResponseEntity<Map<String, Object>> getStatistiquesProfesseurs() {
        Map<String, Object> stats = new HashMap<>();

        int totalProfesseurs = enseignantService.getAllEnseignants().size();
        stats.put("totalProfesseurs", totalProfesseurs);
        stats.put("message", "Statistiques des professeurs");

        return ResponseEntity.ok(stats);
    }

    @GetMapping("/matieres")
    public ResponseEntity<Map<String, Object>> getStatistiquesMatieres() {
        Map<String, Object> stats = new HashMap<>();

        int totalMatieres = matiereService.getAllMatieres().size();
        stats.put("totalMatieres", totalMatieres);
        stats.put("message", "Statistiques des matières");

        return ResponseEntity.ok(stats);
    }
}