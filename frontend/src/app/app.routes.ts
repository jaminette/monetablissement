import { Routes } from '@angular/router';
import { connecte, invite } from './core/gardes';

export const routes: Routes = [
  { path: 'connexion', canActivate: [invite], loadComponent: () => import('./pages/connexion').then(m => m.Connexion), title: 'Connexion · MonEtab' },
  {
    path: 'direction',
    canActivate: [connecte],
    loadComponent: () => import('./pages/direction/coque').then(m => m.Coque),
    children: [
      { path: '', loadComponent: () => import('./pages/direction/tableau-de-bord').then(m => m.TableauDeBord), title: 'Tableau de bord · MonEtab' },
      { path: 'eleves', loadComponent: () => import('./pages/direction/eleves').then(m => m.Eleves), title: 'Élèves · MonEtab' },
      { path: 'journal', loadComponent: () => import('./pages/direction/journal').then(m => m.Journal), title: 'Journal des actions · MonEtab' },
    ],
  },
  { path: '', pathMatch: 'full', redirectTo: 'direction' },
  { path: '**', redirectTo: 'direction' },
];
