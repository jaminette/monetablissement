export interface Moi {
  id: number; nomComplet: string; prenom: string; email: string; initiales: string;
  role: string; roleLibelle: string; espace: 'direction' | 'enseignant' | 'parent' | 'eleve';
  admin: boolean; droits: string[]; nonLues: number;
}

export interface Etat {
  connecte: boolean; etape: 'CODE' | null; destination: string | null; utilisateur: Moi | null;
  nomEtablissement: string; libEleve: string; csrf: { entete?: string; jeton?: string };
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
