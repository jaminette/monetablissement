import { Component, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { SuiviEleve } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { Session } from '../../core/session';
import { SuiviAVenir, SuiviJournee, SuiviNotes } from '../famille/suivi';
import { initiales } from '../famille/outils';

/** Tableau de bord de l'élève : prochain cours, moyenne, journée, dernières notes, évaluations et absences. */
@Component({
  selector: 'mt-accueil-eleve',
  imports: [DecimalPipe, RouterLink, SuiviNotes, SuiviAVenir, SuiviJournee],
  template: `
<main class="mt-home">
  @if (d(); as v) {
    <div class="mt-acc-tete">
      <div class="mt-profil-mini">
        <span class="mt-av">@if (v.eleve.photo) { <img [src]="v.eleve.photo" alt=""> } @else { {{ ini(v) }} }</span>
        <div>
          <div class="date">{{ date }}{{ v.eleve.classe ? ' · ' + v.eleve.classe : '' }}</div>
          <h1>Salut, {{ v.eleve.prenom }}</h1>
        </div>
      </div>
      <div class="mt-actions">
        <a routerLink="/eleve/emploi-du-temps" class="mt-btn2"><i class="fas fa-calendar-week"></i>Ma semaine</a>
        <a routerLink="/eleve/notes" class="mt-btn"><i class="fas fa-star-half-stroke"></i>Mes notes</a>
      </div>
    </div>

    @if (v.hero; as h) {
      <section class="mt-acc-hero"><div style="min-width:0">
        <div class="etat">{{ h.etat }}</div><div class="titre">{{ h.titre }}</div><div class="det">{{ h.detail }}</div></div></section>
    }

    <section class="mt-acc-kpis" aria-label="Indicateurs">
      <a class="mt-acc-kpi" routerLink="/eleve/notes"><div class="tx"><div class="t">Moyenne · {{ v.trimestre }}</div>
        <div class="v">{{ v.moyenne !== null ? (v.moyenne | number: '1.2-2') : '—' }}</div>
        <div class="a">{{ v.moyenne !== null ? 'sur 20' : 'Pas encore de note' }}</div></div></a>
      <a class="mt-acc-kpi" routerLink="/eleve/notes"><div class="tx"><div class="t">Évaluations à venir</div>
        <div class="v">{{ v.evaluationsAVenir.length }}</div><div class="a">Annoncées par vos enseignants</div></div></a>
      <a class="mt-acc-kpi" routerLink="/eleve/absences"><div class="tx"><div class="t">Absences et retards</div>
        <div class="v">{{ v.absencesTotal }}</div><div class="a">{{ v.aJustifier }} non justifiée(s)</div></div></a>
    </section>

    <div class="mt-acc-grille">
      <div class="mt-acc-col">
        <mt-suivi-journee [s]="v" />
        <mt-suivi-notes [s]="v" />
      </div>
      <aside class="mt-acc-col">
        <mt-suivi-avenir [s]="v" />
        <section class="mt-card">
          <div class="mt-card-h"><h2>Absences et retards</h2>
            <a class="ms-auto" style="font-weight:600" routerLink="/eleve/absences">Tout voir</a></div>
          @if (v.dernieresAbsences.length) {
            <ul class="mt-acc-dates list-unstyled m-0">
              @for (a of v.dernieresAbsences; track a.id) {
                <li>@if (a.date) { <span class="cal"><small>{{ mois(a.date) }}</small><b>{{ jour(a.date) }}</b></span> }
                  <span class="tx"><b>{{ a.typeLibelle || 'Absence' }}</b><span>{{ a.statutLibelle || '' }}</span></span></li>
              }
            </ul>
          } @else { <div class="mt-acc-calme"><b>Aucune absence</b><span>Bravo, continuez ainsi.</span></div> }
        </section>
        <section class="mt-card">
          <div class="mt-card-b mt-acc-raccourcis">
            <a routerLink="/eleve/carte"><i class="fas fa-id-card"></i><span>Ma carte</span></a>
            @if (v.eleve.classe) { <a href="/eleve/certificat" target="_blank"><i class="fas fa-file-signature"></i><span>Certificat de scolarité</span></a> }
          </div>
        </section>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class TableauDeBordEleve {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly session = inject(Session);
  protected readonly d = signal<SuiviEleve | null>(null);
  protected readonly date = (() => {
    const t = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date());
    return t.charAt(0).toUpperCase() + t.slice(1);
  })();

  constructor() {
    this.http.get<SuiviEleve>('/web-api/eleve/tableau-de-bord').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  protected ini(v: SuiviEleve) { return initiales(v.eleve.prenom, v.eleve.nom); }
  protected mois(d: string) { return new Intl.DateTimeFormat('fr-FR', { month: 'short' }).format(new Date(d + 'T00:00')); }
  protected jour(d: string) { return String(new Date(d + 'T00:00').getDate()); }
}
