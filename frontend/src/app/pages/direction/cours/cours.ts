import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Cours as LigneCours, JOURS } from '../../../core/modeles';
import { hhmm } from '../../../partage/calendrier';

@Component({
  selector: 'mt-cours',
  imports: [DecimalPipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouveau</a>
  <div class="mt-crumbs"><span class="cur">Cours</span></div>
  <a routerLink="emploi-du-temps" class="mt-btn2"><i class="fas fa-calendar-week"></i>Vue calendrier</a>
  <label class="mt-search"><span class="mt-sr">Rechercher un cours</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : matière, enseignant, salle…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    @if (l.length) {
      <section class="mt-kpis" aria-label="Indicateurs">
        <div class="mt-kpi"><span class="ic" style="--c:var(--mt-pri)"><i class="fas fa-book-open"></i></span><span><span class="t">Cours planifiés</span><span class="v d-block">{{ l.length }}</span></span></div>
        <div class="mt-kpi"><span class="ic" style="--c:#1F8F5A"><i class="fas fa-clock"></i></span><span><span class="t">Volume hebdomadaire</span><span class="v d-block">{{ heures() | number: '1.0-1' }} h</span></span></div>
        <div class="mt-kpi"><span class="ic" style="--c:#D9822B"><i class="fas fa-door-open"></i></span><span><span class="t">Classes</span><span class="v d-block">{{ classes().length }}</span></span></div>
        <div class="mt-kpi"><span class="ic" style="--c:#7C5CD6"><i class="fas fa-chalkboard-user"></i></span><span><span class="t">Enseignants</span><span class="v d-block">{{ nbEnseignants() }}</span></span></div>
      </section>
      <div class="mt-head">
        <select class="form-select" style="width:auto;min-width:190px" aria-label="Filtrer par classe" [ngModel]="classe()" (ngModelChange)="classe.set($event)">
          <option value="">Toutes les classes</option>@for (c of classes(); track c) { <option [value]="c">{{ c }}</option> }</select>
        <select class="form-select" style="width:auto;min-width:160px" aria-label="Filtrer par jour" [ngModel]="jour()" (ngModelChange)="jour.set($event)">
          <option value="">Tous les jours</option>@for (j of jours; track j[0]) { <option [value]="j[0]">{{ j[1] }}</option> }</select>
      </div>
      <section class="mt-card"><div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Matière</th><th>Classe</th><th>Enseignant</th><th>Créneau</th><th>Salle</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
        <tbody>
          @for (c of visibles(); track c.id) {
            <tr class="click" (click)="router.navigate(['/direction/cours', c.id])">
              <td><div class="mt-t1">{{ c.matiere || '—' }}</div></td>
              <td><span class="mt-pill info">{{ c.classe || '—' }}</span></td>
              <td>@if (c.enseignant) { {{ c.enseignant }} } @else { <span class="mt-pill warn">Non affecté</span> }</td>
              <td class="mt-num"><div class="mt-t1">{{ nomJour(c.jour) }}</div><div class="mt-t2">{{ creneau(c) }}</div></td>
              <td>{{ c.salle || '—' }}</td>
              <td class="act" (click)="$event.stopPropagation()">
                <a class="mt-ib" [routerLink]="[c.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
                <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(c)"><i class="fas fa-trash"></i></button></td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!visibles().length) { <div class="mt-empty"><p>Aucun cours ne correspond à ces filtres.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-book-open"></i></div><h3>Aucun cours planifié</h3>
        <p>Planifiez les cours de la semaine type pour remplir les emplois du temps.</p>
        <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Planifier un cours</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Cours {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly jours = JOURS;
  protected readonly liste = signal<LigneCours[] | null>(null);
  protected readonly q = signal('');
  protected readonly classe = signal('');
  protected readonly jour = signal('');
  protected readonly classes = computed(() => [...new Set((this.liste() ?? []).map(c => c.classe).filter((x): x is string => !!x))].sort((a, b) => a.localeCompare(b, 'fr')));
  protected readonly nbEnseignants = computed(() => new Set((this.liste() ?? []).map(c => c.enseignantId).filter(Boolean)).size);
  protected readonly heures = computed(() => (this.liste() ?? []).reduce((t, c) => t + c.dureeEnMinutes, 0) / 60);
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.liste() ?? []).filter(c => (!this.classe() || c.classe === this.classe()) && (!this.jour() || c.jour === this.jour())
      && (!t || [c.matiere, c.enseignant, c.salle, c.classe].some(x => x?.toLowerCase().includes(t))));
  });

  constructor() { this.charger(); }

  private charger() {
    this.http.get<LigneCours[]>('/web-api/direction/cours').subscribe({ next: l => this.liste.set(l), error: e => { this.liste.set([]); this.retour.erreur(e); } });
  }

  protected nomJour(j: string | null) { return JOURS.find(x => x[0] === j)?.[1] ?? '—'; }

  protected creneau(c: LigneCours) {
    if (!c.heureDebut) return '';
    const [h, m] = c.heureDebut.split(':').map(Number);
    const d = h * 60 + m;
    return `${hhmm(d)} – ${hhmm(d + c.dureeEnMinutes)} · ${c.dureeEnMinutes} min`;
  }

  protected async supprimer(c: LigneCours) {
    const nom = `${c.matiere ?? 'ce cours'}${c.classe ? ' en ' + c.classe : ''}`;
    if (!(await this.retour.confirmerSuppression(nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/cours/${c.id}`));
      this.retour.ok('Cours supprimé.');
      this.charger();
    } catch (e) { this.retour.erreur(e); }
  }
}
