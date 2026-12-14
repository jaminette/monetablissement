import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AbsencesEns } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { Session } from '../../core/session';

/** Absences et retards des classes de l'enseignant : chiffres du jour et 30 dernières absences, filtrables. */
@Component({
  selector: 'mt-absences-enseignant',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Absences de mes classes</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : nom, classe…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <a routerLink="/enseignant/appel" class="mt-btn"><i class="fas fa-clipboard-check"></i>Faire l'appel</a>
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <section class="mt-kpis" aria-label="Aujourd'hui">
      <div class="mt-kpi"><span class="ic" style="--c:#1F8F5A"><i class="fas fa-user-check"></i></span>
        <span><span class="t">Présents aujourd'hui</span><span class="v d-block">{{ v.presentsAujourdhui }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#B42318"><i class="fas fa-user-xmark"></i></span>
        <span><span class="t">Absents aujourd'hui</span><span class="v d-block">{{ v.absentsAujourdhui }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#D9822B"><i class="fas fa-clock"></i></span>
        <span><span class="t">Retards aujourd'hui</span><span class="v d-block">{{ v.retardsAujourdhui }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#7C5CD6"><i class="fas fa-circle-exclamation"></i></span>
        <span><span class="t">Non justifiées</span><span class="v d-block">{{ v.nonJustifiees }}</span>
          <span class="a">{{ v.enAttente }} justificatif(s) en attente</span></span></div>
    </section>

    @if (v.recentes.length) {
      <div class="mt-head">
        <select class="form-select" style="width:auto;min-width:200px" aria-label="Filtrer par classe" [ngModel]="classe()" (ngModelChange)="classe.set($event)">
          <option value="">Toutes mes classes</option>
          @for (c of v.classes; track c) { <option [value]="c">{{ c }}</option> }
        </select>
        <div class="mt-seg" role="group" aria-label="Filtrer par statut">
          @for (s of filtres; track s[0]) {
            <button type="button" [class.on]="statut() === s[0]" [attr.aria-pressed]="statut() === s[0]" (click)="statut.set(s[0])">{{ s[1] }}</button>
          }
        </div>
      </div>
      <section class="mt-card">
        <div class="mt-scroll">
          <table class="mt-table">
            <thead><tr><th>Date</th><th>{{ session.etat()?.libEleve ?? 'Élève' }}</th><th>Classe</th><th>Type</th><th>Motif</th><th>Statut</th></tr></thead>
            <tbody>
              @for (a of visibles(); track a.id) {
                <tr>
                  <td class="mt-num">{{ a.date ? (a.date | date: 'EEE d MMM') : '—' }}</td>
                  <td class="mt-t1">{{ a.eleve }}</td>
                  <td><span class="mt-pill info">{{ a.classe }}</span></td>
                  <td><span class="mt-pill" [class.warn]="a.type === 'LATE'" [class.late]="a.type !== 'LATE'">{{ a.typeLibelle ?? '—' }}</span></td>
                  <td class="mt-muted">{{ a.motif || '—' }}</td>
                  <td>@if (a.statut) { <span class="mt-pill" [class.ok]="a.statut === 'JUSTIFIED'" [class.warn]="a.statut === 'PENDING'"
                        [class.late]="a.statut === 'UNJUSTIFIED'">{{ a.statutLibelle }}</span> }</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (!visibles().length) { <div class="mt-empty"><p class="mb-0">Aucune absence ne correspond à ces filtres.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-circle-check"></i></div>
        <h3>Aucune absence</h3><p>Les absences et retards relevés lors de l'appel apparaîtront ici.</p></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class AbsencesEnseignant {
  protected readonly session = inject(Session);
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<AbsencesEns | null>(null);
  protected readonly q = signal('');
  protected readonly classe = signal('');
  protected readonly statut = signal('');
  protected readonly filtres: [string, string][] = [['', 'Toutes'], ['UNJUSTIFIED', 'Non justifiées'], ['PENDING', 'En attente'], ['JUSTIFIED', 'Justifiées']];

  protected readonly visibles = computed(() => {
    const q = this.q().trim().toLocaleLowerCase('fr');
    return (this.d()?.recentes ?? []).filter(a => (!this.classe() || a.classe === this.classe()) && (!this.statut() || a.statut === this.statut())
      && (!q || `${a.eleve} ${a.classe} ${a.motif ?? ''}`.toLocaleLowerCase('fr').includes(q)));
  });

  constructor() {
    this.http.get<AbsencesEns>('/web-api/enseignant/absences').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }
}
