export interface Moi {
  id: number; nomComplet: string; prenom: string; email: string; initiales: string;
  role: string; roleLibelle: string; espace: 'direction' | 'enseignant' | 'parent' | 'eleve' | 'plateforme';
  admin: boolean; droits: string[]; nonLues: number;
}

export interface Etat {
  connecte: boolean; etape: 'CODE' | null; destination: string | null; utilisateur: Moi | null;
  nomEtablissement: string; libEleve: string; csrf: { entete?: string; jeton?: string }; plusieursEtablissements: boolean;
}

export interface Tache { titre: string; detail: string; lien: string; etiquette: string | null; enRetard: boolean; }

export interface TableauDeBord {
  eleves: number; enseignants: number; parents: number; classes: number;
  effectifs: { id: number; nom: string; eleves: number }[];
  miseEnService: { titre: string; lien: string; fait: boolean }[];
  validations: Tache[]; taches: Tache[];
}

export interface LigneEleve {
  id: number; matricule: string | null; nom: string; prenom: string; sexe: string | null; dateNaissance: string | null;
  classeId: number | null; classe: string | null; parent: string | null; telephoneParent: string | null; email: string | null; photo: string | null;
}

export interface Option { id: number; nom: string; }

export interface LigneJournal {
  quand: string; auteur: string; nomAuteur: string | null; domaine: string; domaineLibelle: string; icone: string;
  action: string; detail: string | null; ip: string | null;
}

export interface Journal { total: number; lignes: LigneJournal[]; echecs24h: Record<string, number>; domaines: Option[]; }

export interface Notif {
  id: number; titre: string; texte: string; type: string; typeLibelle: string; icone: string;
  lue: boolean; aTraiter: boolean; creeLe: string; quand: string;
}

export interface Panneau { nonLues: number; aTraiter: number; notifications: Notif[]; }

export interface Classe {
  id: number; nom: string; filiereId: number | null; filiereNom: string | null; filiereCode: string | null; niveau: string | null;
  eleves: { id: number; prenom: string; nom: string }[];
}
export interface FiliereCourte { id: number; nom: string; code: string | null; }
export interface ContexteClasses { filieresObligatoires: boolean; filieres: FiliereCourte[]; classes: Classe[]; }
export interface Matieres { matieres: { id: number; nom: string }[]; classes: FiliereCourte[]; coefficients: Record<string, number>; }
export interface Filiere {
  id: number | null; nom: string; code: string | null; departement: string | null; cycle: string | null;
  dureeAnnees: number | null; description: string | null; classes: string[];
}

export interface Ref { id: number; nom: string; }
export interface Personne {
  id: number | null; prenom: string; nom: string; email: string; telephone: string | null; sexe: string | null; adresse: string | null;
  ville: string | null; pays: string | null; dateNaissance: string | null; lieuNaissance: string | null; profession: string | null;
  typeDocumentIdentite: string | null; numeroDocumentIdentite: string | null; compteBancaireId: string | null;
  compteBancaireActif: boolean | null; dateCreationCompteBancaire: string | null;
}
export interface Enseignant extends Personne {
  motDePasse: string | null; specialite: string | null; anneesExperience: number | null; salaire: number | null; dateEmbauche: string | null;
  numeroMatricule: string | null; photo: string | null; classeIds: number[]; matiereIds: number[]; classes: Ref[]; matieres: Ref[];
}
export interface Parent extends Personne { enfants: { id: number; prenom: string; nom: string; classe: string | null }[]; }

export interface Cours {
  id: number; matiereId: number | null; matiere: string | null; classeId: number | null; classe: string | null;
  enseignantId: number | null; enseignant: string | null; jour: string | null; heureDebut: string | null; dureeEnMinutes: number; salle: string | null;
}
export const JOURS: [string, string][] = [['MONDAY', 'Lundi'], ['TUESDAY', 'Mardi'], ['WEDNESDAY', 'Mercredi'], ['THURSDAY', 'Jeudi'], ['FRIDAY', 'Vendredi'], ['SATURDAY', 'Samedi']];

// ── Scolarité et caisse ──
export interface Code { code: string; libelle: string; }
export interface ParMode { mode: string; libelle: string; montant: number; }
export interface Echeance { fraisId: number; frais: string; tranche: string; dateLimite: string; du: number; paye: number; reste: number; enRetard: boolean; statut: string; }
export interface Situation {
  eleveId: number; prenom: string; nom: string; photo: string | null; classeId: number | null; classe: string | null;
  du: number; paye: number; reste: number; enRetard: number; avance: number; prochaine: string | null; prochaineReste: number; echeances: Echeance[];
}
export interface LigneClasseCaisse { classeId: number; classe: string; eleves: number; du: number; paye: number; reste: number; enRetard: number; elevesEnRetard: number; taux: number; }
export interface AccueilScolarite {
  annee: string; devise: string; nbFrais: number; emailDisponible: boolean; situations: Situation[]; classes: Ref[];
  tdb: { du: number; encaisse: number; reste: number; enRetard: number; elevesEnRetard: number; eleves: number; encaisseAujourdhui: number;
    encaisse30j: number; taux: number; parMode: ParMode[]; classes: LigneClasseCaisse[] };
}
export interface Tranche { libelle: string | null; montant: number | null; dateLimite: string | null; }
export interface Frais {
  id: number | null; libelle: string; type: string; typeLibelle?: string; classeId: number | null; classe?: string | null;
  obligatoire: boolean; montant?: number; tranches: Tranche[];
}
export interface Paiement {
  id: number; numero: string; date: string; eleveId: number; eleve: string; classe: string | null; objet: string | null; mode: string;
  modeLibelle: string; reference: string | null; payeur: string | null; encaissePar: string | null; montant: number; annule: boolean; motifAnnulation: string | null;
}
export interface ServiceEleve { fraisId: number; libelle: string; montant: number; obligatoire: boolean; remise: number; motif: string | null; souscrit: boolean; }
export interface FicheScolarite {
  eleve: { id: number; prenom: string; nom: string; matricule: string | null; photo: string | null; classe: string | null; parent: string | null };
  devise: string; situation: Situation; paiements: Paiement[]; services: ServiceEleve[]; modes: Code[];
  relances: { date: string; canal: string; montant: number }[]; payeurDefaut: string;
}
export interface JournalCaisse { du: string; au: string; devise: string; total: number; parMode: ParMode[]; paiements: Paiement[]; }
export interface AlerteInscription {
  id: number; message: string | null; eleveId: number | null; eleve: string | null; classe: string | null; montant: number | null;
  devise: string; transaction: string | null; creeLe: string | null; traiteLe: string | null;
}
export interface Inscriptions {
  aValider: AlerteInscription[]; confirmees: AlerteInscription[]; rejetees: AlerteInscription[];
  payes: { id: number; prenom: string; nom: string; classe: string | null; photo: string | null }[];
}

// ── Bulletins, barème, années ──
export interface PeriodeV { id: number | null; ordre: number; libelle: string; dateDebut: string; dateFin: string; verrouillee: boolean; }
export interface Bulletins {
  classes: Ref[]; periodes: PeriodeV[]; classeId: number | null; periode: number; verrouillee: boolean; echelle: number; seuil: number;
  afficherRang: boolean; lmd: boolean; moyenneClasse: number | null; minClasse: number | null; maxClasse: number | null;
  lignes: { eleveId: number; prenom: string; nom: string; photo: string | null; moyenne: number | null; rang: number | null; creditsAcquis: number | null;
    creditsTotal: number | null; resultatPeriode: string | null; mention: string | null; absences: number; retards: number }[];
}
export interface Bareme {
  systeme: string; styleMention: string; echelle: number; seuilAdmission: number; seuilMention1: number; seuilMention2: number; seuilMention3: number;
  seuilAvertissement: number; afficherRang: boolean; compensation: boolean; noteEliminatoire: number | null;
}
export interface PageBareme { bareme: Bareme; type: string; recommande: Bareme; personnalise: boolean; systemes: Code[]; styles: Code[]; classes: Ref[]; }
export interface Ue { id: number; code: string; intitule: string; credits: number; periode: number | null; }
export interface PageUes { classe: Ref; lmd: boolean; ues: Ue[]; matieres: { id: number; matiere: string; coefficient: number | null; ueId: number | null }[]; periodes: PeriodeV[]; }
export interface Annee {
  id: number; libelle: string; dateDebut: string; dateFin: string; statut: string; statutLibelle: string; decoupage: string; decoupageLibelle: string; periodes: PeriodeV[];
}
export interface PageAnnees {
  courante: Annee | null; suivante: Annee | null; toutes: Annee[]; decoupages: Code[];
  etatPassage: { id: number; nom: string; eleves: number; decisions: number; complete: boolean }[];
  proposition: { libelle: string; dateDebut: string; dateFin: string; decoupage: string } | null;
}
export interface PagePassage {
  classe: Ref; seuil: number; echelle: number; vers: number | null; suivantePreparee: boolean; dejaEnregistre: boolean; classes: Ref[];
  decisions: { code: string; libelle: string; resteInscrit: boolean }[];
  lignes: { eleveId: number; prenom: string; nom: string; photo: string | null; moyenne: number | null; rang: number | null; decision: string | null; classeSuivanteId: number | null; enregistree: boolean }[];
}

// ── Vie scolaire, vacations, personnel ──
export interface Incident {
  id: number; date: string; nature: string; natureLibelle: string; description: string; eleveId: number; eleve: string; classe: string | null;
  signalePar: string | null; traite: boolean; sanction: string | null; sanctionLibelle: string | null; detailSanction: string | null;
}
export interface Discipline { aTraiter: Incident[]; recents: Incident[]; natures: Code[]; sanctions: Code[]; eleves: { id: number; nom: string; classe: string }[]; aujourdhui: string; }
export interface SeanceCahier { id: number; date: string; matiere: string | null; enseignant: string | null; contenu: string | null; travail: string | null; pourLe: string | null; }
export interface Cahier { classes: Ref[]; classeId: number | null; lundi: string; seances: SeanceCahier[]; aFaire: SeanceCahier[]; }
export interface LigneConseil {
  eleveId: number; prenom: string; nom: string; photo: string | null; moyenne: number | null; rang: number | null; absencesNonJustifiees: number; retards: number;
  incidents: number; sanctions: string | null; proposee: string | null; distinction: string | null; appreciation: string | null; enregistree: boolean;
}
export interface Conseil {
  classes: Ref[]; periodes: { ordre: number; libelle: string }[]; classeId: number | null; periode: number; distinctions: Code[]; tenu: boolean;
  effectif: number; moyenneClasse: number | null; min: number | null; max: number | null; seuil: number; taux: number; auDessusDuSeuil: number;
  nbDistinctions: number; nbAvertissements: number; lignes: LigneConseil[];
}
export interface EtatVacation { enseignantId: number; enseignant: string; taux: number; heures: number; minutesAValider: number; montantAValider: number; montantValide: number; montantPaye: number; }
export interface Vacations { mois: string; libelleMois: string; devise: string; etats: EtatVacation[]; enseignants: { id: number; nom: string; vacataire: boolean; taux: number | null }[]; }
export interface Vacation {
  mois: string; libelleMois: string; devise: string; etat: EtatVacation; classes: Ref[]; matieres: Ref[]; aujourdhui: string;
  lignes: { id: number; date: string; classe: string | null; matiere: string | null; libelle: string | null; minutes: number; statut: string; statutLibelle: string; montant: number }[];
}
export interface MembrePersonnel { id: number; prenom: string; nom: string; email: string; telephone: string | null; fonction: string | null; modules: string[]; actif: boolean; }
export interface PagePersonnel { personnels: MembrePersonnel[]; fonctions: { code: string; libelle: string; modulesParDefaut: string[] }[]; modules: Code[]; }
export interface Identifiants { nom: string; email: string; motDePasse: string; page: PagePersonnel; }

// ── Réglages, profil, fiche élève ──
export interface Etablissement {
  nom: string | null; sigle: string | null; codeEtablissement: string | null; directionRegionale: string | null; typeEtablissement: string;
  adresse: string | null; ville: string | null; pays: string | null; telephone: string | null; email: string | null; siteWeb: string | null;
  fraisInscription: number | null; devise: string | null; accroche: string | null; presentation: string | null; logo: string | null;
}
export interface PageParametres { p: Etablissement; types: Code[]; annee: string; nombrePeriodes: number; nomPeriode: string; vitrine: string | null; }
export interface Sauvegardes { disponible: boolean; base: string | null; dossier: string; auto: boolean; conserver: number; restauration: string;
  fichiers: { nom: string; taille: number; tailleLisible: string; date: string | null }[]; }
export interface Profil { prenom: string; nom: string; email: string; role: string; fonction: string | null; doubleAuthActive: boolean;
  activationEnCours: string | null; emailConfigure: boolean; }
export interface FicheEleve {
  id: number; prenom: string; nom: string; sexe: string | null; nationalite: string | null; dateNaissance: string | null; lieuNaissance: string | null;
  classeId: number | null; classe: string | null; matricule: string | null; eleveCode: string | null; email: string; telephone: string | null;
  adresse: string | null; ville: string | null; pays: string | null; profession: string | null; photo: string | null; compteOuvert: boolean;
  parentId: number | null; parent: string | null;
  parcours: { annee: string; classe: string | null; moyenne: number | null; rang: number | null; decision: string | null; decisionLibelle: string | null; classeSuivante: string | null }[];
}
export interface ChoixEleve { libelle: string; classes: Ref[]; parents: { id: number; nom: string; email: string | null }[]; }

// ── Espace Enseignant ──
export interface EleveClasse { id: number; prenom: string | null; nom: string | null; email: string | null; photo: string | null; }
export interface ClasseEnseignant { id: number; nom: string; filiere: string | null; filiereNom: string | null; niveau: string | null; minutesHebdo: number; eleves: EleveClasse[]; }
export interface EvalCourte { id: number; intitule: string; classeId: number | null; classe: string | null; matiere: string | null; date: string | null; saisies: number; total: number; }
export interface Hero { etat: string; titre: string; detail: string; coursId: number; enCours: boolean; }
export interface AccueilEnseignant {
  prenom: string; maintenant: string; hero: Hero | null; coursDuJour: Cours[]; aDesCours: boolean; minutesHebdo: number;
  classes: ClasseEnseignant[]; aSaisir: number; aSaisirListe: EvalCourte[]; annoncees: EvalCourte[];
}
export interface ProfilEnseignant {
  id: number; identifiant: string; prenom: string; nom: string; email: string; telephone: string | null; specialite: string | null;
  dateNaissance: string | null; ville: string | null; pieceIdentite: string | null;
  anneeScolaire: string; nbClasses: number; totalEleves: number; nbCours: number; matieres: string[]; evaluationsAnnoncees: number; evaluationsTerminees: number;
}
export interface MesVacations { vacataire: boolean; mois: string; libelleMois: string; devise: string; etat: EtatVacation; lignes: Vacation['lignes']; }
export interface CoursAppel { id: number; matiere: string; classeId: number | null; classe: string | null; jour: string | null; heureDebut: string | null; heureFin: string | null; salle: string | null; }
export interface PageAppel { cours: CoursAppel[]; coursChoisi: number | null; aujourdhui: string; }
export interface EleveAppel { id: number; prenom: string | null; nom: string | null; photo: string | null; }
export interface AbsenceEns { id: number; date: string | null; eleve: string; classe: string; type: string | null; typeLibelle: string | null; motif: string | null; statut: string | null; statutLibelle: string | null; }
export interface AbsencesEns { presentsAujourdhui: number; absentsAujourdhui: number; retardsAujourdhui: number; nonJustifiees: number; enAttente: number; classes: string[]; recentes: AbsenceEns[]; }
export interface EvalEns { id: number; intitule: string; classeId: number | null; classe: string | null; matiere: string | null; date: string | null; dureeMinutes: number | null; description: string | null; saisies: number; total: number; }
export interface PageNotes { aSaisir: EvalEns[]; annoncees: EvalEns[]; publiees: EvalEns[]; classes: Ref[]; matieres: Ref[]; echelle: number; seuil: number; }
export interface NoteEleve { id: number; eleveId: number; prenom: string; nom: string; photo: string | null; note: string | null; statut: string | null; appreciation: string | null; }
export interface Enseignement { cle: string; classeId: number; classe: string; matiereId: number; matiere: string; }
export interface SeanceEns { id: number; cle: string; date: string; classe: string; matiere: string; contenu: string | null; travail: string | null; pourLe: string | null; }
export interface PageCahier { enseignements: Enseignement[]; seances: SeanceEns[]; aujourdhui: string; }
export interface PageDisciplineEns { incidents: Incident[]; eleves: { id: number; nom: string; classe: string }[]; natures: Code[]; aujourdhui: string; }
// ── Familles (parent et élève) ──
export interface EleveCourt { id: number; prenom: string; nom: string; classeId: number | null; classe: string | null; photo: string | null; matricule: string | null; email: string | null; }
export interface NoteFamille { id: number; matiere: string | null; type: string; valeur: number | null; appreciation: string | null; }
export interface PeriodeBulletin { ordre: number; libelle: string; verrouillee: boolean; courante: boolean; moyenne: number | null; notes: NoteFamille[]; }
export interface BulletinFamille { eleve: EleveCourt; nomPeriode: string; periodes: PeriodeBulletin[]; }
export interface AbsenceFamille { id: number; date: string | null; type: string | null; typeLibelle: string | null; cours: string | null; motif: string | null; statut: string | null; statutLibelle: string | null; }
export interface AbsencesFamille { eleve: EleveCourt; absences: number; retards: number; justifiees: number; nonJustifiees: number; enAttente: number; liste: AbsenceFamille[]; }
export interface EdtFamille { eleve: EleveCourt; cours: Cours[]; }
export interface VieScolaireFamille {
  eleve: EleveCourt; aFaire: { pourLe: string; matiere: string; travail: string }[]; recentes: { date: string; matiere: string; contenu: string }[];
  remarques: { date: string; sanction: string; nature: string; detail: string | null }[];
}
export interface EvalAVenir { id: number; date: string; matiere: string | null; intitule: string; detail: string | null; }
export interface SuiviEleve {
  eleve: EleveCourt; trimestre: string; moyenne: number | null; dernieresNotes: NoteFamille[]; absTrimestre: number; retardsTrimestre: number;
  absencesTotal: number; aJustifier: number; absentAujourdhui: boolean; retardAujourdhui: boolean; dernieresAbsences: AbsenceFamille[];
  evaluationsAVenir: EvalAVenir[]; maintenant: string; hero: Hero | null; coursDuJour: Cours[];
}
export interface AccueilParent { prenom: string; enfants: EleveCourt[]; suivi: SuiviEleve | null; paiementEnAttente: { montant: number | null; devise: string | null } | null; }
export interface FicheProfil {
  role: string; identifiant: string | null; prenom: string; nom: string; photo: string | null; annee: string | null;
  indicateurs: { icone: string; couleur: string; titre: string; valeur: string; aide: string | null }[]; champs: { libelle: string; valeur: string | null }[]; pied: string;
}
export interface ContactEnseignant { id: number; prenom: string; nom: string; specialite: string | null; email: string | null; enfants: string[]; }
export interface RdvParent { id: number; dateHeure: string; enseignant: string | null; motif: string | null; statut: string; statutLibelle: string; }
export interface PageRdv { enAttente: number; confirmes: number; termines: number; annules: number; aVenir: RdvParent[]; passes: RdvParent[]; enfants: EleveCourt[]; aujourdhui: string; }
export interface ScolariteParent { annee: string; devise: string; comptes: { situation: Situation; paiements: Paiement[] }[]; }
