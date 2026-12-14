import { Component, computed, input } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Cours, SuiviEleve } from '../../core/modeles';

function minutes(h: string | null): number {
  const [a, b] = (h ?? '0:0').split(':');
  return +a * 60 + (+b || 0);
}

/** Blocs du tableau de bord d'un élève : dernières notes, journée, évaluations et absences (élève et parent). */
@Component({
  selector: 'mt-suivi-notes',
  imports: [DecimalPipe, RouterLink],
  template: `
<section class="mt-card">
  <div class="mt-card-h"><h2>{{ titre() }}</h2>
    <a class="ms-auto" style="font-weight:600" [routerLink]="lienNotes()">{{ parent() ? 'Bulletin complet' : 'Toutes les notes' }}</a></div>
  @if (s().dernieresNotes.length) {
    <ul class="mt-acc-notes list-unstyled m-0">
      @for (n of s().dernieresNotes; track n.id) {
        <li>
          <div class="tx"><b>{{ n.matiere || 'Matière' }}</b><span>{{ n.type }}{{ n.appreciation ? ' · ' + n.appreciation : '' }}</span></div>
          <div class="v" [class.bas]="n.valeur !== null && n.valeur < 10">{{ n.valeur !== null ? (n.valeur | number: '1.0-1') : '—' }}<small> / 20</small></div>
        </li>
      }
    </ul>
  } @else {
    <div class="mt-acc-calme"><b>Pas encore de note</b><span>Les notes apparaissent ici dès qu'un enseignant les publie.</span></div>
  }
</section>`,
})
export class SuiviNotes {
  readonly s = input.required<SuiviEleve>();
  readonly parent = input(false);
  protected readonly titre = computed(() => this.parent() ? 'Dernières notes de ' + this.s().eleve.prenom : 'Mes dernières notes');
  protected readonly lienNotes = computed(() => this.parent() ? `/parent/enfants/${this.s().eleve.id}/notes` : '/eleve/notes');
}

@Component({
  selector: 'mt-suivi-avenir',
  imports: [],
  template: `
<section class="mt-card">
  <div class="mt-card-h"><h2>{{ parent() ? 'À venir' : 'Évaluations à venir' }}</h2></div>
  @if (s().evaluationsAVenir.length) {
    <ul class="mt-acc-dates list-unstyled m-0">
      @for (ev of s().evaluationsAVenir; track ev.id) {
        <li><span class="cal"><small>{{ mois(ev.date) }}</small><b>{{ jour(ev.date) }}</b></span>
          <span class="tx"><b>{{ ev.matiere ? ev.matiere + ' · ' : '' }}{{ ev.intitule }}</b><span>{{ ev.detail || '' }}</span></span></li>
      }
    </ul>
  } @else { <div class="mt-acc-calme"><span>Aucune évaluation annoncée.</span></div> }
</section>`,
})
export class SuiviAVenir {
  readonly s = input.required<SuiviEleve>();
  readonly parent = input(false);
  protected mois(d: string) { return new Intl.DateTimeFormat('fr-FR', { month: 'short' }).format(new Date(d + 'T00:00')); }
  protected jour(d: string) { return String(new Date(d + 'T00:00').getDate()); }
}

@Component({
  selector: 'mt-suivi-journee',
  imports: [RouterLink],
  template: `
<section class="mt-card">
  <div class="mt-card-h"><h2>Aujourd'hui</h2>
    <a class="ms-auto" style="font-weight:600" [routerLink]="lienSemaine()">Semaine</a></div>
  <div class="mt-card-b">
    @if (s().coursDuJour.length) {
      <ol class="mt-frise-jour">
        @for (c of s().coursDuJour; track c.id) {
          <li [class]="etat(c)">
            <span class="h">{{ c.heureDebut?.slice(0, 5) }}</span><span class="pt"></span>
            <span class="tx"><b>{{ c.matiere || 'Cours' }}</b>
              <span>{{ c.salle ? 'Salle ' + c.salle + ' · ' : '' }}{{ c.enseignant || '' }}{{ etat(c) === 'passe' ? ' · terminé' : '' }}</span></span>
            <span></span>
          </li>
        }
      </ol>
    } @else { <div class="mt-acc-calme"><b>Pas de cours aujourd'hui</b><span>{{ parent() ? 'Rien de prévu en classe.' : 'Profitez-en pour réviser.' }}</span></div> }
  </div>
</section>`,
})
export class SuiviJournee {
  readonly s = input.required<SuiviEleve>();
  readonly parent = input(false);
  protected readonly lienSemaine = computed(() => this.parent() ? `/parent/enfants/${this.s().eleve.id}/emploi-du-temps` : '/eleve/emploi-du-temps');
  private readonly maintenant = computed(() => minutes(this.s().maintenant));

  protected etat(c: Cours): 'passe' | 'avenir' | 'encours' {
    const debut = minutes(c.heureDebut);
    if (debut + c.dureeEnMinutes < this.maintenant()) return 'passe';
    return debut > this.maintenant() ? 'avenir' : 'encours';
  }
}
