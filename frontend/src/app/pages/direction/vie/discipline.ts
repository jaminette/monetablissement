import { RouterLink } from '@angular/router';
import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Discipline as Donnees, Incident } from '../../../core/modeles';

/** Discipline : incidents à traiter (décision envoyée à la famille), décisions récentes, signalement par la direction. */
@Component({
  selector: 'mt-discipline',
  imports: [RouterLink, DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Discipline</span></div>
  @if (d(); as v) { <span class="mt-count">{{ v.aTraiter.length }} à traiter</span> }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-acc-grille">
      <div class="mt-acc-col" style="min-width:0">
        <section class="mt-card">
          <div class="mt-card-h"><h2>Incidents à traiter</h2></div>
          <ul class="mt-devoirs" style="padding:0 20px 8px">@for (i of v.aTraiter; track i.id) {
            <li>
              <div class="qd">{{ i.date | date: 'dd/MM/yyyy' }} · {{ i.natureLibelle }}{{ i.signalePar ? ' · signalé par ' + i.signalePar : '' }}</div>
              <div class="mat"><a [routerLink]="['/direction/eleves', i.eleveId]">{{ i.eleve }}</a> @if (i.classe) { <span class="mt-t2">({{ i.classe }})</span> }</div>
              <div class="txt">{{ i.description }}</div>
              <form class="d-flex flex-wrap gap-2 mt-2" (ngSubmit)="traiter(i)">
                <select class="form-select form-select-sm" style="width:auto" [name]="'s' + i.id" [(ngModel)]="choix[i.id].sanction" [attr.aria-label]="'Suite pour ' + i.eleve">
                  @for (s of v.sanctions; track s.code) { <option [value]="s.code">{{ s.libelle }}</option> }</select>
                <input class="form-control form-control-sm" style="width:220px" maxlength="120" placeholder="Précision (durée, heures…)" [name]="'p' + i.id" [(ngModel)]="choix[i.id].detail" aria-label="Précision">
                <button class="mt-btn sm" type="submit" [disabled]="envoi()">Décider</button>
              </form>
            </li>
          }</ul>
          @if (!v.aTraiter.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun incident en attente.</p></div> }
        </section>
        <section class="mt-card">
          <div class="mt-card-h"><h2>Décisions des 60 derniers jours</h2></div>
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Date</th><th>Élève</th><th>Nature</th><th>Décision</th></tr></thead>
            <tbody>@for (i of v.recents; track i.id) {
              <tr><td>{{ i.date | date: 'dd/MM/yyyy' }}</td><td><span class="mt-t1">{{ i.eleve }}</span>@if (i.classe) { <div class="mt-t2">{{ i.classe }}</div> }</td><td>{{ i.natureLibelle }}</td>
                <td><span class="mt-pill" [class.late]="i.sanction !== 'SANS_SUITE'">{{ i.sanctionLibelle }}{{ i.detailSanction ? ' · ' + i.detailSanction : '' }}</span></td></tr>
            }</tbody>
          </table>
          @if (!v.recents.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune décision récente.</p></div> }</div>
        </section>
      </div>
      <aside class="mt-acc-col">
        <form class="mt-card" #fs="ngForm" (ngSubmit)="signaler(fs)">
          <div class="mt-card-h"><h2>Signaler un incident</h2></div>
          <div class="mt-card-b">
            <div class="mt-field"><label for="sEleve">Élève</label>
              <select class="form-select" id="sEleve" name="eleveId" required [(ngModel)]="n.eleveId"><option [ngValue]="null">Choisir…</option>
                @for (e of v.eleves; track e.id) { <option [ngValue]="e.id">{{ e.nom }} ({{ e.classe }})</option> }</select></div>
            <div class="row g-2">
              <div class="col-7 mt-field"><label for="sNature">Nature</label>
                <select class="form-select" id="sNature" name="nature" [(ngModel)]="n.nature">@for (x of v.natures; track x.code) { <option [value]="x.code">{{ x.libelle }}</option> }</select></div>
              <div class="col-5 mt-field"><label for="sDate">Date</label><input class="form-control" type="date" id="sDate" name="date" required [max]="v.aujourdhui" [(ngModel)]="n.date"></div>
            </div>
            <div class="mt-field"><label for="sDesc">Faits</label>
              <textarea class="form-control" id="sDesc" name="description" rows="3" maxlength="1000" required placeholder="Ce qui s'est passé, en quelques lignes" [(ngModel)]="n.description"></textarea></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="fs.invalid || envoi()"><i class="fas fa-paper-plane"></i>Transmettre</button>
          </div>
        </form>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Discipline {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);
  protected choix: Record<number, { sanction: string; detail: string }> = {};
  protected n = { eleveId: null as number | null, nature: 'COMPORTEMENT', date: '', description: '' };

  constructor() { this.charger(); }

  private charger() {
    this.http.get<Donnees>('/web-api/direction/discipline').subscribe({
      next: v => {
        v.aTraiter.forEach(i => this.choix[i.id] ??= { sanction: v.sanctions[0]?.code ?? '', detail: '' });
        if (!this.n.date) this.n.date = v.aujourdhui;
        this.d.set(v);
      },
      error: e => this.retour.erreur(e),
    });
  }

  protected async traiter(i: Incident) {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<Incident>(`/web-api/direction/discipline/${i.id}/traiter`, this.choix[i.id]));
      this.retour.ok(r.sanction === 'SANS_SUITE' ? 'Incident classé sans suite.' : 'Décision enregistrée ; la famille est prévenue.');
      this.charger();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async signaler(f: NgForm) {
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.post('/web-api/direction/discipline', this.n));
      this.retour.ok('Incident enregistré : décidez de la suite à lui donner.');
      const date = this.n.date;
      f.resetForm({ eleveId: null, nature: 'COMPORTEMENT', date, description: '' });
      this.charger();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
