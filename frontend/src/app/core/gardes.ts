import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { Session } from './session';

/** Accès à un espace de l'application : utilisateur connecté (code vérifié) dont le rôle ouvre cet espace. */
export function espace(nom: string): CanActivateFn {
  return async () => {
    const session = inject(Session);
    const router = inject(Router);
    const e = await session.charger();
    if (!e.connecte || e.etape === 'CODE' || !e.utilisateur) return router.parseUrl('/connexion');
    if (e.utilisateur.espace === nom) return true;
    const angular = Session.ESPACES_ANGULAR[e.utilisateur.espace];
    if (angular) return router.parseUrl(angular);
    window.location.href = Session.espaceServeur(e.utilisateur.espace);
    return false;
  };
}

/** Espace Direction : direction ou personnel administratif. */
export const connecte: CanActivateFn = espace('direction');

/** Page de connexion : renvoie vers son espace un utilisateur déjà connecté. */
export const invite: CanActivateFn = async () => {
  const session = inject(Session);
  const router = inject(Router);
  const e = await session.charger();
  if (e.connecte && e.etape !== 'CODE' && e.utilisateur) {
    const angular = Session.ESPACES_ANGULAR[e.utilisateur.espace];
    if (angular) return router.parseUrl(angular);
    window.location.href = Session.espaceServeur(e.utilisateur.espace);
    return false;
  }
  return true;
};

/** Première page de chaque domaine, dans l'ordre des domaines (ModuleAcces côté serveur). */
const ACCUEIL_DOMAINE: [string, string][] = [
  ['PILOTAGE', '/direction'], ['ELEVES', '/direction/eleves'], ['PEDAGOGIE', '/direction/classes'],
  ['VIE_SCOLAIRE', '/direction/discipline'], ['FINANCES', '/direction/scolarite'], ['PERSONNEL', '/direction/enseignants'],
];

/** Tableau de bord de la direction : un membre du personnel sans le domaine Pilotage arrive sur son premier domaine ouvert. */
export const accueilDirection: CanActivateFn = async () => {
  const session = inject(Session);
  const router = inject(Router);
  const m = (await session.charger()).utilisateur;
  if (!m || m.admin || m.droits.includes('PILOTAGE')) return true;
  const premier = ACCUEIL_DOMAINE.find(([module]) => m.droits.includes(module));
  return router.parseUrl(premier ? premier[1] : '/direction/profil');
};
