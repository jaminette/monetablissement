import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Cours, JOURS } from '../core/modeles';

const PALETTE = ['#0A6FC2', '#1F8F5A', '#7C5CD6', '#D9822B', '#C2410C', '#0E7490', '#B42318', '#4D7C0F', '#9333EA', '#0B1F5C'];
const HAUTEUR = 56;

/** Couleur stable par matière (même calcul que les pages du serveur). */
export function couleur(nom: string | null): string {
  let h = 0;
  for (const ch of nom ?? '') h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  return PALETTE[h % PALETTE.length];
}

function minutes(hhmm: string | null): number {
  const [h, m] = (hhmm ?? '0:0').split(':');
  return +h * 60 + (+m || 0);
}

export function hhmm(min: number): string {
  return `${String(Math.floor(min / 60)).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`;
}

/** Semaine type : une colonne par jour, cours placés à l'heure. */
@Component({
  selector: 'mt-calendrier',
  imports: [RouterLink],
  template: `
<div class="mt-cal">
  <div class="hd"></div>
  @for (j of jours; track j[0]) { <div class="hd">{{ j[1] }}<b>{{ parJour()[j[0]].length ? parJour()[j[0]].length + ' cours' : '—' }}</b></div> }
  <div class="gut" [style.height.px]="grille().total">
    @for (h of grille().heures; track h) { <span [style.top.px]="(h - grille().debut) * pm">{{ hh(h) }}</span> }
  </div>
  @for (j of jours; track j[0]) {
    <div class="col" [style.height.px]="grille().total">
      @for (c of parJour()[j[0]]; track c.id) {
        @if (liens()) {
          <a class="ev" [routerLink]="['/direction/cours', c.id]" [style.--c]="coul(c.matiere)"
             [style.top.px]="(debut(c) - grille().debut) * pm + 1" [style.height.px]="c.dureeEnMinutes * pm - 3" [title]="titre(c)">
            <b>{{ c.matiere || 'Cours' }}</b><span>{{ hh(debut(c)) }} – {{ hh(debut(c) + c.dureeEnMinutes) }}</span>
            @if (sous(c)) { <span>{{ sous(c) }}</span> }
          </a>
        } @else {
          <div class="ev" [style.--c]="coul(c.matiere)"
             [style.top.px]="(debut(c) - grille().debut) * pm + 1" [style.height.px]="c.dureeEnMinutes * pm - 3" [title]="titre(c)">
            <b>{{ c.matiere || 'Cours' }}</b><span>{{ hh(debut(c)) }} – {{ hh(debut(c) + c.dureeEnMinutes) }}</span>
            @if (sous(c)) { <span>{{ sous(c) }}</span> }
          </div>
        }
      }
    </div>
  }
</div>`,
})
export class Calendrier {
  readonly cours = input.required<Cours[]>();
  readonly afficherClasse = input(true);
  readonly afficherEnseignant = input(true);
  /** Chaque cours ouvre sa fiche (Direction) ; sinon simple affichage. */
  readonly liens = input(true);
  protected readonly jours = JOURS;
  protected readonly pm = HAUTEUR / 60;
  protected readonly coul = couleur;
  protected readonly hh = hhmm;

  protected readonly parJour = computed(() => {
    const r: Record<string, Cours[]> = {};
    for (const [j] of JOURS) r[j] = this.cours().filter(c => c.jour === j && c.heureDebut);
    return r;
  });

  protected readonly grille = computed(() => {
    let debut = 8 * 60, fin = 18 * 60;
    for (const c of this.cours()) {
      if (!c.heureDebut) continue;
      const m = minutes(c.heureDebut);
      debut = Math.min(debut, Math.floor(m / 60) * 60);
      fin = Math.max(fin, Math.ceil((m + (c.dureeEnMinutes || 60)) / 60) * 60);
    }
    const heures = [];
    for (let h = debut; h <= fin; h += 60) heures.push(h);
    return { debut, total: (fin - debut) * this.pm, heures };
  });

  protected debut(c: Cours) { return minutes(c.heureDebut); }

  protected sous(c: Cours): string {
    return [this.afficherClasse() ? c.classe : null, this.afficherEnseignant() ? c.enseignant : null, c.salle].filter(Boolean).join(' · ');
  }

  protected titre(c: Cours): string {
    const m = minutes(c.heureDebut);
    return `${c.matiere ?? 'Cours'} · ${hhmm(m)}–${hhmm(m + c.dureeEnMinutes)}${this.sous(c) ? ' · ' + this.sous(c) : ''}`;
  }
}
