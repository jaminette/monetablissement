import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EleveCourt } from '../../core/modeles';

/** Adresse de l'API d'un élève : l'élève lui-même, ou l'enfant choisi par le parent. */
export function apiEleve(espace: string | undefined, id: string | undefined, page: string): string {
  return espace === 'parent' ? `/web-api/parent/enfants/${id}/${page}` : `/web-api/eleve/${page}`;
}

export function initiales(prenom: string | null | undefined, nom: string | null | undefined): string {
  return ((prenom ?? ' ').charAt(0) + (nom ?? ' ').charAt(0)).trim().toUpperCase();
}

/** Fil d'Ariane et raccourcis d'une page d'enfant (espace parent) ; titre seul pour l'élève. */
@Component({
  selector: 'mt-fil-enfant',
  imports: [RouterLink],
  template: `
<div class="mt-crumbs">
  @if (espace() === 'parent') {
    <a routerLink="/parent/enfants">Mes enfants</a><span class="sep">/</span>
    <span class="cur">{{ eleve() ? eleve()!.prenom + ' ' + eleve()!.nom : 'Enfant' }}</span><span class="sep">/</span>
  }
  <span class="cur">{{ titre() }}</span>
</div>
@if (espace() === 'parent' && eleve()) {
  <div class="mt-actions" style="margin-left:auto">
    @for (l of liens(); track l[0]) {
      <a class="mt-btn2" [routerLink]="'/parent/enfants/' + eleve()!.id + '/' + l[0]"><i class="fas" [class]="l[2]"></i>{{ l[1] }}</a>
    }
    <ng-content />
  </div>
} @else {
  <div class="mt-actions" style="margin-left:auto"><ng-content /></div>
}`,
  host: { style: 'display:contents' },
})
export class FilEnfant {
  readonly espace = input<string>();
  readonly eleve = input<EleveCourt | null>(null);
  readonly titre = input.required<string>();
  /** Page courante, retirée des raccourcis. */
  readonly page = input.required<string>();
  protected readonly liens = computed(() => ([
    ['notes', 'Notes', 'fa-star-half-stroke'], ['absences', 'Absences', 'fa-user-clock'], ['emploi-du-temps', 'Emploi du temps', 'fa-calendar-week'],
  ] as [string, string, string][]).filter(l => l[0] !== this.page()));
}
