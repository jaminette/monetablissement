import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { EleveCourt } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { initiales } from '../famille/outils';

/** Mes enfants : une carte par enfant avec ses raccourcis (notes, absences, emploi du temps). */
@Component({
  selector: 'mt-enfants',
  imports: [RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Mes enfants</span></div>
  @if (l()?.length) { <a routerLink="/parent/cartes" class="mt-btn2" style="margin-left:auto"><i class="fas fa-id-card"></i>Cartes scolaires</a> }
  @if (l(); as v) { <span class="mt-count">{{ v.length }} {{ v.length > 1 ? 'enfants' : 'enfant' }}</span> }
</div></div>
<main class="mt-page">
  @if (l(); as v) {
    @if (v.length) {
      <div class="mt-kanban">
        @for (e of v; track e.id) {
          <article class="mt-kcard">
            <div class="top">
              <span class="mt-av" [class]="'mt-av c' + (e.id % 6 + 1)" style="width:48px;height:48px;font-size:16px;border:0">
                @if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ ini(e) }} }</span>
              <div><h3>{{ e.prenom }} {{ e.nom }}</h3><div class="mt-t2">{{ e.classe || 'Classe non attribuée' }}</div></div>
            </div>
            <div class="mt-def" style="grid-template-columns:1fr 1fr;gap:8px">
              <div><div class="l">Matricule</div><div class="v mt-num">{{ e.matricule || '—' }}</div></div>
              <div><div class="l">E-mail</div><div class="v" style="font-size:13px">{{ e.email || '—' }}</div></div>
            </div>
            <div class="foot" style="gap:6px;flex-wrap:wrap">
              <a class="mt-btn2 sm" [routerLink]="'/parent/enfants/' + e.id + '/notes'"><i class="fas fa-star-half-stroke"></i>Notes</a>
              <a class="mt-btn2 sm" [routerLink]="'/parent/enfants/' + e.id + '/absences'"><i class="fas fa-user-clock"></i>Absences</a>
              <a class="mt-btn2 sm" [routerLink]="'/parent/enfants/' + e.id + '/emploi-du-temps'"><i class="fas fa-calendar-week"></i>Emploi du temps</a>
            </div>
          </article>
        }
      </div>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-children"></i></div>
        <h3>Aucun enfant rattaché</h3><p>Contactez l'établissement pour rattacher vos enfants à votre compte.</p></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class EnfantsParent {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly l = signal<EleveCourt[] | null>(null);

  constructor() {
    this.http.get<EleveCourt[]>('/web-api/parent/enfants').subscribe({ next: v => this.l.set(v), error: e => this.retour.erreur(e) });
  }

  protected ini(e: EleveCourt) { return initiales(e.prenom, e.nom); }
}
