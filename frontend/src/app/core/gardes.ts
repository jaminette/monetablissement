import { CanActivateFn, Router } from '@angular/router';
import { inject } from '@angular/core';
import { Session } from './session';

/** Espace Direction : utilisateur connecté (code vérifié) de la direction ou du personnel administratif. */
export const connecte: CanActivateFn = async () => {
  const session = inject(Session);
  const router = inject(Router);
  const e = await session.charger();
  if (!e.connecte || e.etape === 'CODE' || !e.utilisateur) return router.parseUrl('/connexion');
  if (e.utilisateur.espace !== 'direction') {
    window.location.href = Session.espaceServeur(e.utilisateur.espace);
    return false;
  }
  return true;
};

export const invite: CanActivateFn = async () => {
  const session = inject(Session);
  const router = inject(Router);
  const e = await session.charger();
  if (e.connecte && e.etape !== 'CODE' && e.utilisateur) {
    if (e.utilisateur.espace !== 'direction') {
      window.location.href = Session.espaceServeur(e.utilisateur.espace);
      return false;
    }
    return router.parseUrl('/direction');
  }
  return true;
};
