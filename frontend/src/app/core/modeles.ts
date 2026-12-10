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
