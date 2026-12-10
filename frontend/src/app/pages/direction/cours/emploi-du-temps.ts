import { Component, computed, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Retour } from '../../../core/retour';
import { Cours, Ref } from '../../../core/modeles';
import { Calendrier, couleur } from '../../../partage/calendrier';

@Component({
  selector: 'mt-emploi-du-temps',
  imports: [DecimalPipe, FormsModule, RouterLink, Calendrier],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="/direction/cours/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouveau cours</a>
  <div class="mt-crumbs"><a routerLink="/direction/cours">Cours</a><span class="sep">/</span>
    <span class="cur">Emploi du temps · {{ nomClasse() || 'toutes les classes' }}</span></div>
  <div class="mt-actions ms-auto">
    <label class="mt-sr" for="classeId">Classe</label>
    <select class="form-select" id="classeId" style="width:auto;min-width:190px" [ngModel]="choix()" (ngModelChange)="changer($event)">
      <option [ngValue]="null">Toutes les classes</option>@for (c of classes(); track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select>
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
        <div class="mt-scroll"><mt-calendrier [cours]="l" [afficherClasse]="choix() === null" /></div>
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-calendar-week"></i></div>
        <h3>{{ nomClasse() ? 'Aucun cours pour ' + nomClasse() : 'Aucun cours planifié' }}</h3><p>Planifiez des cours pour remplir l'emploi du temps.</p>
        <a routerLink="/direction/cours/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Planifier un cours</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class EmploiDuTemps {
  readonly classeId = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly coul = couleur;
  protected readonly classes = signal<Ref[]>([]);
  protected readonly cours = signal<Cours[] | null>(null);
  protected readonly choix = signal<number | null>(null);
  protected readonly nomClasse = computed(() => this.classes().find(c => c.id === this.choix())?.nom ?? null);
  protected readonly heures = computed(() => (this.cours() ?? []).reduce((t, c) => t + c.dureeEnMinutes, 0) / 60);
  protected readonly matieres = computed(() => [...new Set((this.cours() ?? []).map(c => c.matiere ?? 'Cours'))].sort((a, b) => a.localeCompare(b, 'fr')));

  ngOnInit() {
    this.http.get<{ classes: Ref[] }>('/web-api/direction/cours/choix').subscribe(c => this.classes.set(c.classes));
    this.choix.set(this.classeId() ? Number(this.classeId()) : null);
    this.charger();
  }

  protected changer(id: number | null) {
    this.choix.set(id);
    this.router.navigate([], { queryParams: { classeId: id }, replaceUrl: true });
    this.charger();
  }

  private charger() {
    this.cours.set(null);
    const p = this.choix() === null ? new HttpParams() : new HttpParams().set('classeId', this.choix()!);
    this.http.get<Cours[]>('/web-api/direction/cours', { params: p }).subscribe({ next: l => this.cours.set(l), error: e => { this.cours.set([]); this.retour.erreur(e); } });
  }

  protected imprimer() { window.print(); }
}
