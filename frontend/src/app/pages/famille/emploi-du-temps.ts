import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { EdtFamille } from '../../core/modeles';
import { Calendrier } from '../../partage/calendrier';
import { FilEnfant, apiEleve } from './outils';

/** Semaine type de la classe (élève, ou enfant du parent). */
@Component({
  selector: 'mt-edt-famille',
  imports: [DecimalPipe, Calendrier, FilEnfant],
  template: `
<div class="mt-control"><div class="in">
  <mt-fil-enfant [espace]="espace()" [eleve]="d()?.eleve ?? null" [titre]="espace() === 'parent' ? 'Emploi du temps' : 'Mon emploi du temps'" page="emploi-du-temps">
    <button type="button" class="mt-btn2" (click)="imprimer()"><i class="fas fa-print"></i>Imprimer</button>
  </mt-fil-enfant>
  @if (d(); as v) { <span class="mt-pill">{{ v.eleve.classe ? 'Classe de ' + v.eleve.classe : 'Classe non attribuée' }}</span> }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (v.cours.length) {
      <section class="mt-card">
        <div class="mt-card-h">
          <div><h2><i class="fas fa-calendar-week"></i>Semaine type</h2>
            <p class="ds">{{ v.cours.length }} cours · {{ heures() | number: '1.0-1' }} h par semaine</p></div>
        </div>
        <div class="mt-scroll"><mt-calendrier [cours]="v.cours" [afficherClasse]="false" [liens]="false" /></div>
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-calendar-week"></i></div>
        <h3>Emploi du temps pas encore publié</h3><p>Les cours apparaîtront ici dès que l'établissement les aura planifiés.</p></div></section>
    }
  } @else if (erreur()) {
    <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-lock"></i></div><h3>Page indisponible</h3><p>{{ erreur() }}</p></div></section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class EdtFamilleComponent {
  readonly espace = input<string>();
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  protected readonly d = signal<EdtFamille | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly heures = computed(() => (this.d()?.cours ?? []).reduce((s, c) => s + c.dureeEnMinutes, 0) / 60);

  constructor() {
    effect(() => {
      const url = apiEleve(this.espace(), this.id(), 'emploi-du-temps');
      this.d.set(null);
      this.erreur.set(null);
      this.http.get<EdtFamille>(url).subscribe({ next: v => this.d.set(v), error: e => this.erreur.set(e?.error?.message ?? 'Impossible de charger cette page.') });
    });
  }

  protected imprimer() { window.print(); }
}
