import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Session } from '../../core/session';
import { Retour } from '../../core/retour';

interface Barre { nom: string; valeur: number; }
interface Stats {
  eleves: number; elevesSansClasse: number; enseignants: number; classes: number; parents: number; coursHebdo: number; heuresHebdo: number;
  notes: number; absences: number; parClasse: Barre[]; heuresParMatiere: Barre[];
}

@Component({
  selector: 'mt-statistiques',
  imports: [DecimalPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Statistiques</span></div>
  <span class="mt-pill">Au {{ date }}</span>
  <div class="mt-actions ms-auto"><button type="button" class="mt-btn2" (click)="imprimer()"><i class="fas fa-print"></i>Imprimer</button></div>
</div></div>
<main class="mt-page">
  @if (s(); as s) {
    <section class="mt-kpis" aria-label="Effectifs">
      <div class="mt-kpi"><span class="ic" style="--c:var(--mt-pri)"><i class="fas fa-user-graduate"></i></span>
        <span><span class="t">{{ libEleves() }}</span><span class="v d-block">{{ s.eleves | number }}</span>
          <span class="a">{{ s.elevesSansClasse > 0 ? s.elevesSansClasse + ' sans classe' : 'Tous affectés' }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#1F8F5A"><i class="fas fa-chalkboard-user"></i></span>
        <span><span class="t">Enseignants</span><span class="v d-block">{{ s.enseignants | number }}</span>
          <span class="a">{{ ratio(s.eleves, s.enseignants) | number: '1.1-1' }} par enseignant</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#D9822B"><i class="fas fa-door-open"></i></span>
        <span><span class="t">Classes</span><span class="v d-block">{{ s.classes | number }}</span>
          <span class="a">{{ ratio(s.eleves, s.classes) | number: '1.1-1' }} en moyenne</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#7C5CD6"><i class="fas fa-people-roof"></i></span>
        <span><span class="t">Parents</span><span class="v d-block">{{ s.parents | number }}</span><span class="a">Comptes famille</span></span></div>
    </section>
    <section class="mt-kpis" aria-label="Activité pédagogique">
      <div class="mt-kpi"><span class="ic" style="--c:#0E7490"><i class="fas fa-calendar-week"></i></span>
        <span><span class="t">Cours par semaine</span><span class="v d-block">{{ s.coursHebdo | number }}</span><span class="a">{{ s.heuresHebdo | number: '1.1-1' }} h de cours</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:var(--mt-pri)"><i class="fas fa-star-half-stroke"></i></span>
        <span><span class="t">Notes saisies</span><span class="v d-block">{{ s.notes | number }}</span><span class="a">Toutes périodes</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#B42318"><i class="fas fa-user-clock"></i></span>
        <span><span class="t">Absences</span><span class="v d-block">{{ s.absences | number }}</span><span class="a">{{ ratio(s.absences, s.eleves) | number: '1.1-1' }} par {{ libEleve() }}</span></span></div>
    </section>
    <div class="mt-grid2">
      <section class="mt-card">
        <div class="mt-card-h"><div><h2><i class="fas fa-chart-bar"></i>{{ libEleves() }} par classe</h2><p class="ds">Effectif de chaque classe</p></div></div>
        <div class="mt-card-b">
          @for (b of s.parClasse; track b.nom) {
            <div class="mt-bar"><span class="nm">{{ b.nom }}</span><span class="tr"><i [style.width.%]="b.valeur * 100 / max(s.parClasse)"></i></span><span class="vv">{{ b.valeur }}</span></div>
          } @empty { <p class="mt-muted mb-0">Aucune classe.</p> }
        </div>
      </section>
      <section class="mt-card">
        <div class="mt-card-h"><div><h2><i class="fas fa-book-open"></i>Heures de cours par matière</h2><p class="ds">Volume hebdomadaire planifié</p></div></div>
        <div class="mt-card-b">
          @for (b of s.heuresParMatiere; track b.nom) {
            <div class="mt-bar"><span class="nm">{{ b.nom }}</span><span class="tr"><i [style.width.%]="b.valeur * 100 / max(s.heuresParMatiere)" style="background:#1F8F5A"></i></span>
              <span class="vv">{{ b.valeur | number: '1.0-1' }} h</span></div>
          } @empty {
            <div class="mt-empty" style="padding:24px 10px"><p>Aucun cours planifié pour l'instant.</p>
              <a href="/dirigeant/cours/nouveau" class="mt-btn2 sm"><i class="fas fa-plus"></i>Planifier un cours</a></div>
          }
        </div>
      </section>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Statistiques {
  private readonly session = inject(Session);
  protected readonly s = signal<Stats | null>(null);
  protected readonly date = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long', year: 'numeric' }).format(new Date());
  protected readonly libEleve = computed(() => (this.session.etat()?.libEleve ?? 'Élève').toLowerCase());
  protected readonly libEleves = computed(() => (this.session.etat()?.libEleve ?? 'Élève') + 's');

  constructor() {
    const retour = inject(Retour);
    inject(HttpClient).get<Stats>('/web-api/direction/statistiques').subscribe({ next: s => this.s.set(s), error: e => retour.erreur(e) });
  }

  protected ratio(a: number, b: number) { return b ? a / b : 0; }
  protected max(l: Barre[]) { return Math.max(1, ...l.map(b => b.valeur)); }
  protected imprimer() { window.print(); }
}
