import { Component, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { JournalCaisse } from '../../../core/modeles';

/** Journal de caisse : encaissements d'une période, totaux par mode, export Excel. */
@Component({
  selector: 'mt-caisse',
  imports: [DatePipe, FormsModule, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/scolarite">Scolarité</a><span class="sep">/</span><span class="cur">Journal de caisse</span></div>
  <form class="d-flex gap-2 align-items-center ms-auto flex-wrap" (ngSubmit)="afficher()">
    <label for="du" class="mt-t2">Du</label><input class="form-control form-control-sm" style="width:auto" type="date" id="du" name="du" required [(ngModel)]="debut">
    <label for="au" class="mt-t2">au</label><input class="form-control form-control-sm" style="width:auto" type="date" id="au" name="au" required [(ngModel)]="fin">
    <button class="mt-btn2 sm" type="submit">Afficher</button>
    @if (j(); as d) { <a class="mt-btn2 sm" [href]="'/dirigeant/scolarite/journal.csv?du=' + d.du + '&au=' + d.au"><i class="fas fa-file-excel"></i>Excel</a> }
  </form>
</div></div>
<main class="mt-page">
  @if (j(); as d) {
    <section class="mt-acc-kpis">
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Total encaissé</div><div class="v" style="font-size:24px">{{ d.total | montant: d.devise }}</div>
        <div class="a">{{ d.du | date: 'dd/MM/yyyy' }} – {{ d.au | date: 'dd/MM/yyyy' }}</div></div></div>
      @for (m of d.parMode; track m.mode) {
        <div class="mt-acc-kpi"><div class="tx"><div class="t">{{ m.libelle }}</div><div class="v" style="font-size:24px">{{ m.montant | montant: d.devise }}</div></div></div>
      }
    </section>
    <section class="mt-card"><div class="mt-scroll">
      <table class="mt-table">
        <thead><tr><th>Date</th><th>Reçu</th><th>Élève</th><th>Objet</th><th>Mode</th><th>Encaissé par</th><th class="r">Montant</th><th class="act"><span class="mt-sr">Reçu</span></th></tr></thead>
        <tbody>@for (p of d.paiements; track p.id) {
          <tr [class.annule]="p.annule" [title]="p.annule ? 'Annulé : ' + (p.motifAnnulation || '') : ''">
            <td>{{ p.date | date: 'dd/MM/yyyy HH:mm' }}</td><td class="mt-num">{{ p.numero }}</td>
            <td><a class="mt-t1" [routerLink]="['/direction/scolarite/eleves', p.eleveId]">{{ p.eleve }}</a></td>
            <td>{{ p.objet || 'Scolarité' }}</td><td>{{ p.modeLibelle }}</td><td>{{ p.encaissePar }}</td>
            <td class="r mt-num mt-t1">{{ p.montant | montant }}</td>
            <td class="act"><a class="mt-ib" target="_blank" [href]="'/dirigeant/scolarite/paiements/' + p.id + '/recu'" title="Reçu" aria-label="Reçu"><i class="fas fa-receipt"></i></a></td>
          </tr>
        }</tbody>
      </table>
      @if (!d.paiements.length) { <div class="mt-empty"><p class="mb-0">Aucun encaissement sur cette période.</p></div> }
    </div></section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Caisse {
  readonly du = input<string>();
  readonly au = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly j = signal<JournalCaisse | null>(null);
  protected debut = '';
  protected fin = '';

  ngOnInit() { this.charger(this.du() ?? '', this.au() ?? ''); }

  protected afficher() {
    this.router.navigate([], { queryParams: { du: this.debut, au: this.fin }, replaceUrl: true });
    this.charger(this.debut, this.fin);
  }

  private charger(du: string, au: string) {
    let p = new HttpParams();
    if (du) p = p.set('du', du);
    if (au) p = p.set('au', au);
    this.http.get<JournalCaisse>('/web-api/direction/scolarite/journal', { params: p }).subscribe({
      next: d => { this.j.set(d); this.debut = d.du; this.fin = d.au; },
      error: e => { this.retour.erreur(e); if (!this.j()) this.j.set({ du, au, devise: '', total: 0, parMode: [], paiements: [] }); },
    });
  }
}
