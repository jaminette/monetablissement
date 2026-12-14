import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { AccueilEnseignant, Cours } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { hhmm } from '../../partage/calendrier';

function minutes(h: string | null): number {
  const [a, b] = (h ?? '0:0').split(':');
  return +a * 60 + (+b || 0);
}

/** Tableau de bord de l'enseignant : cours en cours ou prochain, journée, évaluations à noter, classes. */
@Component({
  selector: 'mt-accueil-enseignant',
  imports: [DecimalPipe, RouterLink],
  template: `
<main class="mt-home">
  @if (d(); as v) {
    <div class="mt-acc-tete">
      <div>
        <div class="date">{{ date }} · {{ v.coursDuJour.length ? v.coursDuJour.length + ' cours aujourd\\'hui' : 'pas de cours aujourd\\'hui' }}</div>
        <h1>Bonjour, {{ v.prenom }}</h1>
      </div>
      @if (!v.hero) {
        <div class="mt-actions">
          <a routerLink="/enseignant/appel" class="mt-btn2"><i class="fas fa-clipboard-check"></i>Faire l'appel</a>
          <a routerLink="/enseignant/notes" class="mt-btn"><i class="fas fa-pen-to-square"></i>Saisir des notes</a>
        </div>
      }
    </div>

    @if (v.hero; as h) {
      <section class="mt-acc-hero">
        <div style="min-width:0">
          <div class="etat">{{ h.etat }}</div>
          <div class="titre">{{ h.titre }}</div>
          <div class="det">{{ h.detail }}</div>
        </div>
        <div class="mt-actions">
          <a routerLink="/enseignant/appel" [queryParams]="{ cours: h.coursId }" class="mt-btn">Faire l'appel</a>
          <a routerLink="/enseignant/notes" class="mt-btn2">Saisir des notes</a>
        </div>
      </section>
    }

    <div class="mt-acc-grille mt-acc-2">
      <section class="mt-card">
        <div class="mt-card-h"><h2>Ma journée</h2>
          <a class="ms-auto" style="font-weight:600" routerLink="/enseignant/emploi-du-temps">Semaine</a></div>
        <div class="mt-card-b">
          @if (v.coursDuJour.length) {
            <ol class="mt-frise-jour">
              @for (c of v.coursDuJour; track c.id) {
                <li [class]="etat(c)">
                  <span class="h">{{ c.heureDebut?.slice(0, 5) }}</span>
                  <span class="pt"></span>
                  <span class="tx">
                    <b>{{ c.matiere || 'Cours' }} · {{ c.classe }}</b>
                    <span>{{ c.salle ? 'Salle ' + c.salle + ' · ' : '' }}{{ etat(c) === 'passe' ? 'terminé' : etat(c) === 'avenir' ? 'jusqu\\'à ' + fin(c) : 'en cours' }}</span>
                  </span>
                  @if (etat(c) !== 'avenir') { <a class="mt-btn2 sm" routerLink="/enseignant/appel" [queryParams]="{ cours: c.id }">Appel</a> }
                </li>
              }
            </ol>
          } @else {
            <div class="mt-acc-calme">
              <b>Pas de cours aujourd'hui</b>
              <span>{{ v.aDesCours ? 'Consultez votre emploi du temps pour la suite de la semaine.' : 'Aucun cours ne vous est encore attribué.' }}</span>
            </div>
          }
        </div>
      </section>

      <section class="mt-card">
        <div class="mt-card-h"><h2>À faire</h2>
          <span class="mt-pill ms-auto" [class.warn]="v.aSaisir > 0">{{ v.aSaisir }} à noter</span></div>
        @if (v.aSaisirListe.length || v.annoncees.length) {
          <ul class="mt-acc-liste">
            @for (ev of v.aSaisirListe; track ev.id) {
              <li class="urgent"><a routerLink="/enseignant/notes" [queryParams]="ev.classeId ? { classe: ev.classeId } : {}">
                <span class="pt"></span>
                <span class="tx"><b>Notes : {{ ev.intitule }} · {{ ev.classe }}</b>
                  <span>{{ ev.saisies }} / {{ ev.total }} saisie(s){{ ev.date ? ' · passé le ' + jourCourt(ev.date) : '' }}</span></span>
                <span class="go">Saisir →</span></a></li>
            }
            @for (ev of v.annoncees; track ev.id) {
              <li><a routerLink="/enseignant/notes">
                <span class="pt"></span>
                <span class="tx"><b>{{ ev.intitule }} · {{ ev.classe }}</b>
                  <span>{{ ev.date ? 'Annoncée pour le ' + jourLong(ev.date) : 'Annoncée' }}</span></span>
                <span class="go">Voir →</span></a></li>
            }
          </ul>
        } @else {
          <div class="mt-acc-calme">
            <b>Rien en attente</b>
            <span>Annoncez votre prochaine évaluation depuis « Notes et évaluations ».</span>
          </div>
        }
      </section>
    </div>

    <section class="mt-card" style="margin-top:24px">
      <div class="mt-card-h"><h2>Mes classes</h2>
        <span class="ms-auto mt-t2">{{ v.minutesHebdo / 60 | number: '1.0-1' }} h de cours par semaine</span></div>
      <div class="mt-card-b">
        @if (v.classes.length) {
          <div class="mt-classes-cartes">
            @for (c of v.classes; track c.id) {
              <a [routerLink]="'/enseignant/classes'" [queryParams]="{ classe: c.id }">
                <b>{{ c.nom }}</b>
                <span>{{ c.eleves.length }} élève(s) · {{ c.minutesHebdo / 60 | number: '1.0-1' }} h / semaine</span>
              </a>
            }
          </div>
        } @else { <p class="mt-muted mb-0">Aucune classe attribuée.</p> }
      </div>
    </section>
  } @else if (!erreur()) { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class TableauDeBordEnseignant {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<AccueilEnseignant | null>(null);
  protected readonly erreur = signal(false);
  protected readonly date = (() => {
    const t = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date());
    return t.charAt(0).toUpperCase() + t.slice(1);
  })();
  /** Heure du serveur au chargement, pour situer les cours de la journée. */
  private readonly maintenant = computed(() => minutes(this.d()?.maintenant ?? null));

  constructor() {
    this.http.get<AccueilEnseignant>('/web-api/enseignant/tableau-de-bord').subscribe({
      next: v => this.d.set(v),
      error: e => { this.erreur.set(true); this.retour.erreur(e); },
    });
  }

  protected etat(c: Cours): 'passe' | 'avenir' | 'encours' {
    const debut = minutes(c.heureDebut);
    if (debut + c.dureeEnMinutes < this.maintenant()) return 'passe';
    return debut > this.maintenant() ? 'avenir' : 'encours';
  }

  protected fin(c: Cours): string { return hhmm(minutes(c.heureDebut) + c.dureeEnMinutes); }

  protected jourCourt(d: string): string {
    return new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short' }).format(new Date(d + 'T00:00'));
  }

  protected jourLong(d: string): string {
    return new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date(d + 'T00:00'));
  }
}
