import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { EtablissementLigne, Synthese, depuis, jour } from './modeles';

@Component({
  selector: 'mt-plateforme-etablissements',
  imports: [FormsModule, RouterLink, DecimalPipe, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a>
  <div class="mt-crumbs"><span class="cur">Établissements</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher un établissement</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : nom, ville, code, chef d'établissement…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
  <a class="mt-btn2 ms-auto" href="/web-api/plateforme/etablissements/export.csv"><i class="fas fa-file-csv"></i>Exporter</a>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    @if (l.length) {
      <div class="mt-head"><div class="mt-seg" role="group" aria-label="Filtrer par état">
        <button type="button" [class.on]="seg() === ''" (click)="seg.set('')" [attr.aria-pressed]="seg() === ''">Tous <b>{{ l.length }}</b></button>
        <button type="button" [class.on]="seg() === 'ACTIF'" (click)="seg.set('ACTIF')" [attr.aria-pressed]="seg() === 'ACTIF'">Actifs <b>{{ nombre('ACTIF') }}</b></button>
        <button type="button" [class.on]="seg() === 'SUSPENDU'" (click)="seg.set('SUSPENDU')" [attr.aria-pressed]="seg() === 'SUSPENDU'">Suspendus <b>{{ nombre('SUSPENDU') }}</b></button>
        <button type="button" [class.on]="seg() === 'RETARD'" (click)="seg.set('RETARD')" [attr.aria-pressed]="seg() === 'RETARD'">En retard de paiement <b>{{ nombre('RETARD') }}</b></button>
        <button type="button" [class.on]="seg() === 'SANS'" (click)="seg.set('SANS')" [attr.aria-pressed]="seg() === 'SANS'">Sans abonnement <b>{{ nombre('SANS') }}</b></button>
      </div>
      <label class="d-flex align-items-center gap-2 ms-auto mt-t2"><span>Trier par</span>
        <select class="form-select form-select-sm" style="width:auto" [ngModel]="tri()" (ngModelChange)="tri.set($event)">
          <option value="nom">Nom</option><option value="eleves">Effectif</option><option value="du">Montant dû</option>
          <option value="creeLe">Plus récents</option><option value="activite">Dernière activité</option></select></label>
      </div>
      <section class="mt-card"><div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Établissement</th><th>Chef d'établissement</th><th>État</th><th class="mt-num">Élèves</th>
          <th>Abonnement</th><th class="mt-num">Dû à la plateforme</th><th>Créé le</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
        <tbody>
          @for (e of visibles(); track e.id) {
            <tr class="click" (click)="router.navigate(['/plateforme/etablissements', e.id])">
              <td><div class="mt-t1">{{ e.nom }}</div><div class="mt-t2">{{ e.code }}{{ e.ville ? ' · ' + e.ville : '' }}</div></td>
              <td>@if (e.dirigeant) { <div class="mt-t1">{{ e.dirigeant }}</div><div class="mt-t2">{{ e.dirigeantEmail }}</div> }
                @else { <span class="mt-pill warn">Aucun compte</span> }</td>
              <td><span class="mt-pill" [class.ok]="e.statut === 'ACTIF'" [class.late]="e.statut === 'SUSPENDU'">{{ e.statutLibelle }}</span></td>
              <td class="mt-num">{{ e.eleves | number }}</td>
              <td>@if (e.formule) { {{ e.formule }} <span class="mt-t2">· {{ e.periodicite }}</span> }
                @else { <span class="mt-pill warn">Aucun</span> }</td>
              <td class="mt-num">@if (e.enRetard) { <span class="mt-pill late" [title]="'Retard de ' + e.joursRetard + ' jour(s)'">{{ e.enRetard | montant: 'FCFA' }} en retard</span> }
                @else if (e.du) { {{ e.du | montant: 'FCFA' }} } @else { — }</td>
              <td>{{ jour(e.creeLe) }}<div class="mt-t2">Actif {{ depuis(e.derniereActivite) }}</div></td>
              <td class="act" (click)="$event.stopPropagation()">
                <a class="mt-ib" [routerLink]="[e.id]" title="Ouvrir" aria-label="Ouvrir"><i class="fas fa-pen"></i></a></td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!visibles().length) { <div class="mt-empty"><div class="ic"><i class="fas fa-magnifying-glass"></i></div><h3>Aucun résultat</h3><p>Aucun établissement ne correspond à cette recherche.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-building-columns"></i></div>
        <h3>Aucun établissement</h3><p>Créez le premier établissement client et le compte de son chef d'établissement.</p>
        <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class EtablissementsPlateforme {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly liste = signal<EtablissementLigne[] | null>(null);
  protected readonly q = signal('');
  protected readonly seg = signal<'' | 'ACTIF' | 'SUSPENDU' | 'RETARD' | 'SANS'>('');
  protected readonly tri = signal<'nom' | 'eleves' | 'du' | 'creeLe' | 'activite'>('nom');
  protected readonly jour = jour;
  protected readonly depuis = depuis;
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    const l = (this.liste() ?? []).filter(e => this.garde(e, this.seg())
      && (!t || [e.nom, e.code, e.ville, e.dirigeant, e.dirigeantEmail, e.email].some(x => x?.toLowerCase().includes(t))));
    const tri = this.tri();
    const cle = (e: EtablissementLigne) => tri === 'eleves' ? -e.eleves : tri === 'du' ? -(e.enRetard * 1e6 + e.du)
      : tri === 'creeLe' ? -(e.creeLe ? Date.parse(e.creeLe) : 0) : tri === 'activite' ? -(e.derniereActivite ? Date.parse(e.derniereActivite) : 0) : 0;
    return [...l].sort((a, b) => cle(a) - cle(b) || a.nom.localeCompare(b.nom));
  });

  constructor() {
    this.http.get<Synthese>('/web-api/plateforme/synthese').subscribe({
      next: s => this.liste.set(s.liste),
      error: e => { this.liste.set([]); this.retour.erreur(e); },
    });
  }

  protected nombre(seg: string) {
    return (this.liste() ?? []).filter(e => this.garde(e, seg)).length;
  }

  private garde(e: EtablissementLigne, seg: string) {
    return seg === '' || (seg === 'RETARD' ? e.enRetard > 0 : seg === 'SANS' ? !e.formule : e.statut === seg);
  }
}
