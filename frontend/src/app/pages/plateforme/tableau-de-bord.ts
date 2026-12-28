import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { MontantPipe } from '../../core/montant';
import { Synthese, jour } from './modeles';

/** Accueil de la plateforme : chiffres de tous les établissements. */
@Component({
  selector: 'mt-plateforme-accueil',
  imports: [DecimalPipe, RouterLink, MontantPipe],
  template: `
<main class="mt-home">
  <div class="mt-acc-tete">
    <div>
      <div class="date">{{ date }}</div>
      <h1>Plateforme Smart Academy</h1>
      <p class="sous">Les établissements clients et leur activité.</p>
    </div>
    <div class="mt-actions">
      <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a>
    </div>
  </div>

  @if (erreur()) { <div class="mt-alert late mb-3" role="alert"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
  @if (d(); as d) {
    <section class="mt-acc-kpis" aria-label="Indicateurs">
      <a routerLink="/plateforme/etablissements" class="mt-acc-kpi"><div class="tx"><div class="t">Établissements</div>
        <div class="v">{{ d.etablissements | number }}</div>
        <div class="a">{{ d.actifs }} actif(s){{ d.suspendus ? ' · ' + d.suspendus + ' suspendu(s)' : '' }}</div></div></a>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Élèves inscrits</div>
        <div class="v">{{ d.eleves | number }}</div><div class="a">{{ d.enseignants | number }} enseignant(s) · {{ d.parents | number }} parent(s)</div></div></div>
      <a routerLink="/plateforme/factures" class="mt-acc-kpi"><div class="tx"><div class="t">Abonnements à encaisser</div>
        <div class="v">{{ d.du | montant: 'FCFA' }}</div>
        <div class="a">{{ d.enRetard ? (d.enRetard | montant: 'FCFA') + ' en retard' : 'Aucun retard' }}</div></div></a>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Encaissé par les établissements</div>
        <div class="v">{{ d.encaisse | montant: 'FCFA' }}</div><div class="a">{{ d.encaisse30j | montant: 'FCFA' }} sur 30 jours</div></div></div>
    </section>

    @if (d.etablissementsEnRetard) {
      <div class="mt-alert late mb-3" role="alert"><i class="fas fa-file-invoice-dollar"></i>
        <div><b>{{ d.etablissementsEnRetard }} établissement(s) en retard de paiement</b> ({{ d.enRetard | montant: 'FCFA' }}).
          Relancez-les ; la suspension reste votre décision, depuis leur fiche.
          <a routerLink="/plateforme/factures" [queryParams]="{ statut: 'EN_RETARD' }">Voir les factures en retard</a></div></div>
    }
    @if (d.sansAbonnement) {
      <div class="mt-alert warn mb-3"><i class="fas fa-circle-info"></i>
        <div>{{ d.sansAbonnement }} établissement(s) sans abonnement : aucune facture ne leur est émise.</div></div>
    }

    <section class="mt-card">
      <div class="mt-card-h"><div><h2><i class="fas fa-building-columns"></i>Établissements</h2>
        <p class="ds">Effectifs, abonnement, sommes dues et dernière activité.</p></div>
        <a routerLink="/plateforme/etablissements" class="mt-btn2 sm ms-auto">Tout voir</a></div>
      @if (d.liste.length) {
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Établissement</th><th>État</th><th class="mt-num">Élèves</th><th>Abonnement</th>
            <th class="mt-num">Encaissé</th><th class="mt-num">Dû à la plateforme</th><th>Dernière activité</th></tr></thead>
          <tbody>
            @for (e of d.liste; track e.id) {
              <tr class="click" (click)="router.navigate(['/plateforme/etablissements', e.id])">
                <td><div class="mt-t1">{{ e.nom }}</div><div class="mt-t2">{{ e.ville || e.code }}</div></td>
                <td><span class="mt-pill" [class.ok]="e.statut === 'ACTIF'" [class.late]="e.statut === 'SUSPENDU'">{{ e.statutLibelle }}</span></td>
                <td class="mt-num">{{ e.eleves | number }}</td>
                <td>@if (e.formule) { {{ e.formule }} <span class="mt-t2">· {{ e.periodicite }}</span> }
                  @else { <span class="mt-pill warn">Aucun</span> }</td>
                <td class="mt-num">{{ e.encaisse | montant: 'FCFA' }}</td>
                <td class="mt-num">@if (e.enRetard) { <span class="mt-pill late" [title]="'Retard de ' + e.joursRetard + ' jour(s)'">{{ e.enRetard | montant: 'FCFA' }}</span> }
                  @else if (e.du) { {{ e.du | montant: 'FCFA' }} } @else { — }</td>
                <td>{{ jour(e.derniereActivite) }}</td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-building-columns"></i></div><h3>Aucun établissement</h3>
          <p>Créez le premier établissement client et le compte de son chef d'établissement.</p>
          <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a></div>
      }
    </section>
  } @else if (!erreur()) { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class AccueilPlateforme {
  private readonly http = inject(HttpClient);
  protected readonly router = inject(Router);
  protected readonly d = signal<Synthese | null>(null);
  protected readonly erreur = signal('');
  protected readonly jour = jour;
  protected readonly date = new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });

  constructor() {
    this.http.get<Synthese>('/web-api/plateforme/synthese').subscribe({
      next: d => this.d.set(d),
      error: () => this.erreur.set('Les chiffres de la plateforme n\'ont pas pu être chargés.'),
    });
  }
}
