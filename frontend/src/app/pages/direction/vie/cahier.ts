import { Component, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Retour } from '../../../core/retour';
import { Cahier as Donnees } from '../../../core/modeles';

/** Cahier de textes d'une classe : séances de la semaine et travail à venir. */
@Component({
  selector: 'mt-cahier',
  imports: [DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Cahiers de textes</span></div>
  @if (d(); as v) {
    @if (v.classes.length) {
      <label class="mt-sr" for="cl">Classe</label>
      <select class="form-select" id="cl" style="width:auto;min-width:160px" [ngModel]="v.classeId" (ngModelChange)="charger($event, v.lundi)">
        @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select>
    }
    <div class="mt-seg ms-auto" role="group" aria-label="Semaine">
      <button type="button" aria-label="Semaine précédente" (click)="charger(v.classeId, decaler(v.lundi, -7))"><i class="fas fa-chevron-left"></i></button>
      <button type="button" class="on">Semaine du {{ v.lundi | date: 'dd/MM' }}</button>
      <button type="button" aria-label="Semaine suivante" (click)="charger(v.classeId, decaler(v.lundi, 7))"><i class="fas fa-chevron-right"></i></button>
    </div>
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Séances de la semaine</h2></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Date</th><th>Matière</th><th>Fait en classe</th><th>Travail à faire</th></tr></thead>
          <tbody>@for (s of v.seances; track s.id) {
            <tr><td style="white-space:nowrap">{{ s.date | date: 'dd/MM/yyyy' }}</td>
              <td><span class="mt-t1">{{ s.matiere }}</span><div class="mt-t2">{{ s.enseignant }}</div></td>
              <td style="white-space:pre-line">{{ s.contenu }}</td>
              <td style="white-space:pre-line">@if (s.pourLe) { <b>Pour le {{ s.pourLe | date: 'dd/MM' }} : </b> }{{ s.travail }}</td></tr>
          }</tbody>
        </table>
        @if (!v.seances.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune séance saisie cette semaine pour cette classe.</p></div> }</div>
      </section>
      <aside class="mt-acc-col">
        <section class="mt-card">
          <div class="mt-card-h"><h2>Travail à venir</h2></div>
          <ul class="mt-devoirs" style="padding:0 20px 8px">@for (s of v.aFaire; track s.id) {
            <li><div class="qd">Pour le {{ s.pourLe | date: 'dd/MM' }}</div><div class="mat">{{ s.matiere }}</div><div class="txt">{{ s.travail }}</div></li>
          }</ul>
          @if (!v.aFaire.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Rien à rendre.</p></div> }
        </section>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Cahier {
  readonly classeId = input<string>();
  readonly semaine = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);

  ngOnInit() { this.charger(this.classeId() ? Number(this.classeId()) : null, this.semaine() ?? null, false); }

  protected decaler(iso: string, jours: number) {
    const [a, m, j] = iso.split('-').map(Number);
    const d = new Date(Date.UTC(a, m - 1, j + jours));
    return d.toISOString().slice(0, 10);
  }

  protected charger(classeId: number | null, semaine: string | null, maj = true) {
    let p = new HttpParams();
    if (classeId !== null) p = p.set('classeId', classeId);
    if (semaine) p = p.set('semaine', semaine);
    if (maj) this.router.navigate([], { queryParams: { classeId, semaine }, replaceUrl: true });
    this.http.get<Donnees>('/web-api/direction/cahier', { params: p }).subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }
}
