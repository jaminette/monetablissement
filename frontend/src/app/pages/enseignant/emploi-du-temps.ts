import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Cours } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { Calendrier, couleur } from '../../partage/calendrier';

/** Mon emploi du temps : semaine type de l'enseignant, imprimable. */
@Component({
  selector: 'mt-mon-emploi-du-temps',
  imports: [DecimalPipe, Calendrier],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Mon emploi du temps</span></div>
  <div class="mt-actions" style="margin-left:auto">
    <button type="button" class="mt-btn2" (click)="imprimer()"><i class="fas fa-print"></i>Imprimer</button>
  </div>
</div></div>
<main class="mt-page">
  @if (cours(); as l) {
    @if (l.length) {
      <section class="mt-card">
        <div class="mt-card-h">
          <div><h2><i class="fas fa-calendar-week"></i>Semaine type</h2><p class="ds">{{ l.length }} cours · {{ heures() | number: '1.0-1' }} h par semaine</p></div>
          <div class="mt-actions"><div class="mt-legend">@for (m of matieres(); track m) { <span><i [style.--c]="coul(m)"></i>{{ m }}</span> }</div></div>
        </div>
        <div class="mt-scroll"><mt-calendrier [cours]="l" [afficherEnseignant]="false" [liens]="false" /></div>
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-calendar-week"></i></div>
        <h3>Aucun cours attribué</h3><p>La direction ne vous a pas encore attribué de cours.</p></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class MonEmploiDuTemps {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly cours = signal<Cours[] | null>(null);
  protected readonly coul = couleur;
  protected readonly heures = computed(() => (this.cours() ?? []).reduce((t, c) => t + c.dureeEnMinutes, 0) / 60);
  protected readonly matieres = computed(() => [...new Set((this.cours() ?? []).map(c => c.matiere ?? 'Cours'))].sort((a, b) => a.localeCompare(b, 'fr')));

  constructor() {
    this.http.get<Cours[]>('/web-api/enseignant/emploi-du-temps').subscribe({
      next: l => this.cours.set(l),
      error: e => { this.cours.set([]); this.retour.erreur(e); },
    });
  }

  protected imprimer() { window.print(); }
}
