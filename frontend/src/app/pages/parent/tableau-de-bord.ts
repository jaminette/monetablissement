import { Component, effect, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { AccueilParent, EleveCourt } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { SuiviAVenir, SuiviJournee, SuiviNotes } from '../famille/suivi';
import { initiales } from '../famille/outils';

/** Tableau de bord du parent : un onglet par enfant, moyenne, absences, journée, notes, évaluations, échanges avec l'école. */
@Component({
  selector: 'mt-accueil-parent',
  imports: [DecimalPipe, RouterLink, SuiviNotes, SuiviAVenir, SuiviJournee],
  template: `
<main class="mt-home">
  @if (d(); as v) {
    <div class="mt-acc-tete">
      <div><div class="date">{{ date }}</div><h1>Bonjour, {{ v.prenom }}</h1></div>
      @if (v.enfants.length > 1) {
        <nav class="mt-enfants-onglets" aria-label="Choisir un enfant">
          @for (e of v.enfants; track e.id) {
            <a [routerLink]="[]" [queryParams]="{ enfant: e.id }" [class.on]="v.suivi?.eleve?.id === e.id" [attr.aria-current]="v.suivi?.eleve?.id === e.id ? 'page' : null">
              <span class="mt-av">@if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ ini(e) }} }</span>
              <span>{{ e.prenom }}{{ e.classe ? ' · ' + e.classe : '' }}</span></a>
          }
        </nav>
      }
    </div>

    @if (!v.enfants.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-children"></i></div>
        <h3>Aucun enfant rattaché</h3><p>Contactez l'établissement pour rattacher vos enfants à votre compte.</p></div></section>
    }

    @if (v.suivi; as s) {
      @if (v.paiementEnAttente; as p) {
        <div class="mt-alert warn"><i class="fas fa-hourglass-half"></i>
          <div><b>Paiement reçu, en cours de validation.</b> Frais d'inscription de {{ s.eleve.prenom }}{{ p.montant !== null ? ' · ' + (p.montant | number: '1.0-0') + ' ' + (p.devise || '') : '' }}.</div></div>
      }
      @if (s.aJustifier > 0) {
        <div class="mt-alert late"><i class="fas fa-user-clock"></i>
          <div><b>{{ s.aJustifier }} absence(s) à justifier.</b>&nbsp;<a [routerLink]="'/parent/enfants/' + s.eleve.id + '/absences'">Indiquer le motif</a></div></div>
      }

      <section class="mt-acc-kpis" aria-label="Indicateurs">
        <a class="mt-acc-kpi" [routerLink]="'/parent/enfants/' + s.eleve.id + '/notes'"><div class="tx"><div class="t">Moyenne · {{ s.trimestre }}</div>
          <div class="v">{{ s.moyenne !== null ? (s.moyenne | number: '1.2-2') : '—' }}@if (s.moyenne !== null) { <small style="font-size:14px;color:var(--mt-muted);font-weight:500"> / 20</small> }</div>
          <div class="a">{{ s.moyenne !== null ? 'Voir le bulletin' : 'Pas encore de note ce trimestre' }}</div></div></a>
        <a class="mt-acc-kpi" [routerLink]="'/parent/enfants/' + s.eleve.id + '/absences'"><div class="tx"><div class="t">Absences ce trimestre</div>
          <div class="v">{{ s.absTrimestre }}</div><div class="a">{{ s.retardsTrimestre }} retard(s) · {{ s.aJustifier }} à justifier</div></div></a>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Aujourd'hui</div>
          <div class="v" style="font-size:24px">{{ s.absentAujourdhui ? 'Absent(e)' : s.retardAujourdhui ? 'En retard' : 'Rien à signaler' }}</div>
          <div class="a">{{ s.absentAujourdhui || s.retardAujourdhui ? 'Signalé par l\\'enseignant' : 'Aucune absence signalée' }}</div></div></div>
      </section>

      <div class="mt-acc-grille">
        <div class="mt-acc-col">
          <mt-suivi-notes [s]="s" [parent]="true" />
          <mt-suivi-journee [s]="s" [parent]="true" />
          <section class="mt-card">
            <div class="mt-card-h"><h2>Suivi</h2></div>
            <div class="mt-card-b mt-acc-raccourcis">
              <a [routerLink]="'/parent/enfants/' + s.eleve.id + '/emploi-du-temps'"><i class="fas fa-calendar-week"></i><span>Emploi du temps</span></a>
              <a [routerLink]="'/parent/enfants/' + s.eleve.id + '/absences'"><i class="fas fa-user-clock"></i><span>Absences</span></a>
              <a routerLink="/parent/cartes"><i class="fas fa-id-card"></i><span>Carte scolaire</span></a>
              @if (s.eleve.classe) { <a [href]="'/parent/enfant/' + s.eleve.id + '/certificat'" target="_blank"><i class="fas fa-file-signature"></i><span>Certificat de scolarité</span></a> }
              <a routerLink="/parent/scolarite"><i class="fas fa-coins"></i><span>Frais de scolarité</span></a>
            </div>
          </section>
        </div>
        <aside class="mt-acc-col">
          <section class="mt-card"><div class="mt-card-b mt-profil-mini">
            <span class="mt-av">@if (s.eleve.photo) { <img [src]="s.eleve.photo" alt=""> } @else { {{ ini(s.eleve) }} }</span>
            <div><div class="mt-t1" style="font-size:17px">{{ s.eleve.prenom }} {{ s.eleve.nom }}</div>
              <div class="mt-t2">{{ s.eleve.classe ? 'Classe de ' + s.eleve.classe : 'Classe non attribuée' }}</div></div>
          </div></section>
          <mt-suivi-avenir [s]="s" [parent]="true" />
          <section class="mt-card"><div class="mt-card-b">
            <h2 class="mt-notes-h2" style="margin-bottom:6px">Échanger avec l'école</h2>
            <p class="mt-t2" style="margin:0 0 14px">Écrivez à un enseignant ou demandez un rendez-vous.</p>
            <div class="d-flex gap-2 flex-wrap">
              <a class="mt-btn flex-fill" routerLink="/parent/contacter">Écrire</a>
              <a class="mt-btn2 flex-fill" routerLink="/parent/rendez-vous">Rendez-vous</a>
            </div>
          </div></section>
        </aside>
      </div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class TableauDeBordParent {
  /** Enfant choisi (paramètre « enfant » de l'adresse). */
  readonly enfant = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly d = signal<AccueilParent | null>(null);
  protected readonly date = (() => {
    const t = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date());
    return t.charAt(0).toUpperCase() + t.slice(1);
  })();

  constructor() {
    effect(() => {
      const e = this.enfant();
      this.http.get<AccueilParent>('/web-api/parent/tableau-de-bord', { params: e ? { enfant: e } : {} })
        .subscribe({ next: v => this.d.set(v), error: err => this.retour.erreur(err) });
    });
  }

  protected ini(e: EleveCourt) { return initiales(e.prenom, e.nom); }
}
