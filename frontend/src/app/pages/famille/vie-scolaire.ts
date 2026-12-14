import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { VieScolaireFamille } from '../../core/modeles';
import { Retour } from '../../core/retour';

/** Travail à faire, cahier de textes des deux dernières semaines et décisions de la vie scolaire (élève, ou chaque enfant du parent). */
@Component({
  selector: 'mt-vie-scolaire-famille',
  imports: [DatePipe],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Devoirs et vie scolaire</span></div></div></div>
<main class="mt-page">
  @if (fiches(); as l) {
    @if (!l.length) { <div class="mt-empty mt-card"><p class="mb-0">Aucun élève rattaché à ce compte.</p></div> }
    @for (f of l; track f.eleve.id) {
      @if (l.length > 1) { <h2 class="mt-t1 mb-3" style="font-size:18px">{{ f.eleve.prenom }} {{ f.eleve.nom }}{{ f.eleve.classe ? ' · ' + f.eleve.classe : '' }}</h2> }
      <div class="mt-acc-grille mb-4">
        <section class="mt-card mt-acc-col" style="min-width:0">
          <div class="mt-card-h"><h2>Travail à faire</h2></div>
          <ul class="mt-devoirs" style="padding:0 20px 8px">
            @for (s of f.aFaire; track $index) {
              <li><div class="qd">Pour le {{ s.pourLe | date: 'EEEE d MMMM' }}</div><div class="mat">{{ s.matiere }}</div><div class="txt">{{ s.travail }}</div></li>
            }
          </ul>
          @if (!f.aFaire.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun travail à rendre pour le moment.</p></div> }
        </section>
        <aside class="mt-acc-col">
          <section class="mt-card">
            <div class="mt-card-h"><h2>Vie scolaire</h2></div>
            <ul class="mt-devoirs" style="padding:0 20px 8px">
              @for (i of f.remarques; track $index) {
                <li><div class="qd" style="color:#9A2F08">{{ i.date | date: 'dd/MM/yyyy' }} · {{ i.sanction }}</div><div class="mat">{{ i.nature }}</div>
                  @if (i.detail) { <div class="txt">{{ i.detail }}</div> }</li>
              }
            </ul>
            @if (!f.remarques.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune remarque de la vie scolaire.</p></div> }
          </section>
        </aside>
      </div>
      <section class="mt-card mb-4">
        <div class="mt-card-h"><h2>Cahier de textes (15 derniers jours)</h2></div>
        @if (f.recentes.length) {
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Date</th><th>Matière</th><th>Fait en classe</th></tr></thead>
            <tbody>@for (s of f.recentes; track $index) {
              <tr><td style="white-space:nowrap">{{ s.date | date: 'dd/MM' }}</td><td class="mt-t1">{{ s.matiere }}</td><td style="white-space:pre-line">{{ s.contenu }}</td></tr>
            }</tbody>
          </table></div>
        } @else { <div class="mt-empty" style="padding:24px"><p class="mb-0">Rien de noté ces deux dernières semaines.</p></div> }
      </section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class VieScolaireFamilleComponent {
  readonly espace = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly fiches = signal<VieScolaireFamille[] | null>(null);

  constructor() {
    effect(() => {
      const url = this.espace() === 'parent' ? '/web-api/parent/vie-scolaire' : '/web-api/eleve/vie-scolaire';
      this.http.get<VieScolaireFamille[]>(url).subscribe({ next: v => this.fiches.set(v), error: e => this.retour.erreur(e) });
    });
  }
}
