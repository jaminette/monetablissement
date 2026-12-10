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
      { path: 'classes', loadComponent: () => import('./pages/direction/pedagogie/classes').then(m => m.Classes), title: 'Classes · MonEtab' },
      { path: 'classes/nouvelle', loadComponent: () => import('./pages/direction/pedagogie/classe-form').then(m => m.ClasseForm), title: 'Nouvelle classe · MonEtab' },
      { path: 'classes/:id', loadComponent: () => import('./pages/direction/pedagogie/classe-form').then(m => m.ClasseForm), title: 'Classe · MonEtab' },
      { path: 'matieres', loadComponent: () => import('./pages/direction/pedagogie/matieres').then(m => m.Matieres), title: 'Matières · MonEtab' },
      { path: 'filieres', loadComponent: () => import('./pages/direction/pedagogie/filieres').then(m => m.Filieres), title: 'Filières · MonEtab' },
      { path: 'filieres/nouvelle', loadComponent: () => import('./pages/direction/pedagogie/filiere-form').then(m => m.FiliereForm), title: 'Nouvelle filière · MonEtab' },
      { path: 'filieres/:id', loadComponent: () => import('./pages/direction/pedagogie/filiere-form').then(m => m.FiliereForm), title: 'Filière · MonEtab' },
      { path: 'statistiques', loadComponent: () => import('./pages/direction/statistiques').then(m => m.Statistiques), title: 'Statistiques · MonEtab' },
      { path: 'enseignants', loadComponent: () => import('./pages/direction/personnes/enseignants').then(m => m.Enseignants), title: 'Enseignants · MonEtab' },
      { path: 'enseignants/nouveau', loadComponent: () => import('./pages/direction/personnes/enseignant-form').then(m => m.EnseignantForm), title: 'Nouvel enseignant · MonEtab' },
      { path: 'enseignants/:id', loadComponent: () => import('./pages/direction/personnes/enseignant-form').then(m => m.EnseignantForm), title: 'Enseignant · MonEtab' },
      { path: 'parents', loadComponent: () => import('./pages/direction/personnes/parents').then(m => m.Parents), title: 'Parents · MonEtab' },
      { path: 'parents/:id', loadComponent: () => import('./pages/direction/personnes/parent-form').then(m => m.ParentForm), title: 'Parent · MonEtab' },
      { path: 'cours', loadComponent: () => import('./pages/direction/cours/cours').then(m => m.Cours), title: 'Cours · MonEtab' },
      { path: 'cours/emploi-du-temps', loadComponent: () => import('./pages/direction/cours/emploi-du-temps').then(m => m.EmploiDuTemps), title: 'Emplois du temps · MonEtab' },
      { path: 'cours/nouveau', loadComponent: () => import('./pages/direction/cours/cours-form').then(m => m.CoursForm), title: 'Nouveau cours · MonEtab' },
      { path: 'cours/:id', loadComponent: () => import('./pages/direction/cours/cours-form').then(m => m.CoursForm), title: 'Cours · MonEtab' },
      { path: 'journal', loadComponent: () => import('./pages/direction/journal').then(m => m.Journal), title: 'Journal des actions · MonEtab' },
    ],
  },
  { path: '', pathMatch: 'full', redirectTo: 'direction' },
  { path: '**', redirectTo: 'direction' },
];
