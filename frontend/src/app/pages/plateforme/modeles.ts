/** Données du back-office de la plateforme (API /web-api/plateforme). */
export interface EtablissementLigne {
  id: number; nom: string; code: string; ville: string | null; pays: string | null; telephone: string | null; email: string | null;
  statut: 'ACTIF' | 'SUSPENDU'; statutLibelle: string; motifSuspension: string | null; suspenduLe: string | null; creeLe: string | null;
  eleves: number; enseignants: number; parents: number; personnel: number; encaisse: number; derniereActivite: string | null;
  dirigeant: string | null; dirigeantEmail: string | null;
  formule: string | null; periodicite: string | null; du: number; enRetard: number; joursRetard: number;
}

export interface Synthese {
  etablissements: number; actifs: number; suspendus: number; eleves: number; enseignants: number; parents: number;
  encaisse: number; encaisse30j: number; du: number; enRetard: number; etablissementsEnRetard: number; sansAbonnement: number;
  liste: EtablissementLigne[];
}

export interface CompteDirection { id: number; nom: string; email: string; }
export interface DetailEtablissement { etablissement: EtablissementLigne; direction: CompteDirection[]; notes: string | null; }
export interface MotDePasse { nom: string; email: string; motDePasse: string; }
export interface Creation { etablissement: EtablissementLigne; dirigeant: MotDePasse; }

export interface SaisieEtablissement {
  nom: string; code: string; ville: string; pays: string; telephone: string; email: string; type: string | null;
  dirigeantPrenom: string; dirigeantNom: string; dirigeantEmail: string;
  formuleId: number | null; periodicite: string | null;
}

export interface Choix { valeur: string; libelle: string; }

export interface Formule { id: number; nom: string; description: string | null; prixMensuel: number; active: boolean; abonnes: number; }

export interface Abonnement {
  formuleId: number; formule: string; prixMensuel: number; periodicite: string; periodiciteLibelle: string;
  montantPeriode: number; dateDebut: string; prochaineFacture: string; actif: boolean;
}

export interface PaiementFacture {
  id: number; recu: string; montant: number; date: string; mode: string; modeLibelle: string;
  reference: string | null; note: string | null; enregistrePar: string | null;
}

export type StatutFacture = 'A_PAYER' | 'EN_RETARD' | 'PAYEE' | 'ANNULEE';

export interface Facture {
  id: number; numero: string; etablissementId: number; etablissement: string; libelle: string;
  periodeDebut: string; periodeFin: string; montant: number; paye: number; reste: number;
  emiseLe: string; echeance: string; joursRetard: number; statut: StatutFacture; statutLibelle: string;
  motifAnnulation: string | null; paiements: PaiementFacture[]; relanceeLe: string | null;
}

/** Classe de pastille pour l'état d'une facture. */
export function pastilleFacture(s: StatutFacture): string {
  return ({ A_PAYER: 'info', EN_RETARD: 'late', PAYEE: 'ok', ANNULEE: '' } as Record<string, string>)[s] ?? '';
}

/** « 2026-12-28T10:15:00 » → « 28/12/2026 » (ou « — »). */
export function jour(iso: string | null): string {
  if (!iso) return '—';
  const [a, m, j] = iso.slice(0, 10).split('-');
  return `${j}/${m}/${a}`;
}

export interface Relance { factures: number; envois: number; }

export interface Tableau {
  revenuMensuel: number; factureMois: number; encaisseMois: number; encaisseMoisPrecedent: number; recouvrement: number;
  revenus: { mois: string; facture: number; encaisse: number }[];
  echeances: { id: number; numero: string; etablissementId: number; etablissement: string; reste: number; echeance: string; jours: number; statut: StatutFacture }[];
  activite: { quand: string; auteur: string; action: string; detail: string | null; icone: string }[];
}

export interface LigneJournal {
  quand: string; auteur: string; nomAuteur: string | null; domaine: string; icone: string; action: string; detail: string | null; ip: string | null;
}
export interface JournalPlateforme { total: number; lignes: LigneJournal[]; echecs24h: Record<string, number>; }

export interface Administrateur { id: number; nom: string; email: string; moi: boolean; derniereConnexion: string | null; }

/** « 2026-12-28T10:15:00 » → « il y a 3 h », « hier », « le 12/11/2026 ». */
export function depuis(iso: string | null): string {
  if (!iso) return '—';
  const ecart = (Date.now() - new Date(iso).getTime()) / 60000;
  if (ecart < 1) return 'à l\'instant';
  if (ecart < 60) return `il y a ${Math.floor(ecart)} min`;
  if (ecart < 1440) return `il y a ${Math.floor(ecart / 60)} h`;
  if (ecart < 2880) return 'hier';
  if (ecart < 10080) return `il y a ${Math.floor(ecart / 1440)} jours`;
  return 'le ' + jour(iso);
}
