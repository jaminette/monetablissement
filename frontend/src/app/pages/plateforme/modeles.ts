/** Données du back-office de la plateforme (API /web-api/plateforme). */
export interface EtablissementLigne {
  id: number; nom: string; code: string; ville: string | null; pays: string | null; telephone: string | null; email: string | null;
  statut: 'ACTIF' | 'SUSPENDU'; statutLibelle: string; motifSuspension: string | null; suspenduLe: string | null; creeLe: string | null;
  eleves: number; enseignants: number; parents: number; personnel: number; encaisse: number; derniereActivite: string | null;
  dirigeant: string | null; dirigeantEmail: string | null;
}

export interface Synthese {
  etablissements: number; actifs: number; suspendus: number; eleves: number; enseignants: number; parents: number;
  encaisse: number; encaisse30j: number; liste: EtablissementLigne[];
}

export interface CompteDirection { id: number; nom: string; email: string; }
export interface DetailEtablissement { etablissement: EtablissementLigne; direction: CompteDirection[]; }
export interface MotDePasse { nom: string; email: string; motDePasse: string; }
export interface Creation { etablissement: EtablissementLigne; dirigeant: MotDePasse; }

export interface SaisieEtablissement {
  nom: string; code: string; ville: string; pays: string; telephone: string; email: string; type: string;
  dirigeantPrenom: string; dirigeantNom: string; dirigeantEmail: string;
}

/** « 2026-12-28T10:15:00 » → « 28/12/2026 » (ou « — »). */
export function jour(iso: string | null): string {
  if (!iso) return '—';
  const [a, m, j] = iso.slice(0, 10).split('-');
  return `${j}/${m}/${a}`;
}
