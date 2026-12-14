import { Component, OnInit, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { MesVacations as Donnees } from '../../core/modeles';
import { MontantPipe } from '../../core/montant';
import { Retour } from '../../core/retour';
import { moisDecale } from '../direction/personnes/vacations';

/** Mes vacations : heures relevées du mois, montants à valider, validés et payés ; état PDF du mois. */
@Component({
  selector: 'mt-mes-vacations',
  imports: [DatePipe, DecimalPipe, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Mes vacations</span></div>
  @if (d(); as v) {
    @if (v.vacataire || v.lignes.length) {
      <div class="mt-seg" role="group" aria-label="Mois">
        <button type="button" (click)="aller(-1)" aria-label="Mois précédent"><i class="fas fa-chevron-left"></i></button>
        <button type="button" class="on">{{ v.libelleMois }}</button>
        <button type="button" (click)="aller(1)" aria-label="Mois suivant"><i class="fas fa-chevron-right"></i></button></div>
    }
    @if (v.lignes.length) {
      <a class="mt-btn2 ms-auto" target="_blank" [href]="'/enseignant/vacations/etat.pdf?mois=' + v.mois"><i class="fas fa-file-pdf"></i>État du mois</a>
    }
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (!v.vacataire && !v.lignes.length) {
      <div class="mt-empty mt-card"><div class="ic"><i class="fas fa-business-time"></i></div>
        <h3>Vous n'êtes pas vacataire</h3><p>Cette page concerne les enseignants payés à l'heure.</p></div>
    } @else {
      <section class="mt-acc-kpis">
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Heures du mois</div><div class="v">{{ v.etat.heures | number: '1.0-1' }} h</div>
          <div class="a">Taux : {{ v.etat.taux | montant: v.devise }} / heure</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">En attente de validation</div><div class="v" style="font-size:24px">{{ v.etat.montantAValider | montant: v.devise }}</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Validé, à payer</div><div class="v" style="font-size:24px">{{ v.etat.montantValide | montant: v.devise }}</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Payé</div><div class="v" style="font-size:24px">{{ v.etat.montantPaye | montant: v.devise }}</div></div></div>
      </section>
      <section class="mt-card">
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Date</th><th>Classe</th><th>Matière / objet</th><th class="r">Durée</th><th>État</th></tr></thead>
          <tbody>
            @for (h of v.lignes; track h.id) {
              <tr>
                <td>{{ h.date | date: 'dd/MM/yyyy' }}</td>
                <td>{{ h.classe ?? '—' }}</td>
                <td>{{ h.matiere ?? h.libelle ?? '—' }}</td>
                <td class="r mt-num">{{ duree(h.minutes) }}</td>
                <td><span class="mt-pill" [class.ok]="h.statut === 'PAYEE'" [class.info]="h.statut === 'VALIDEE'"
                          [class.warn]="h.statut !== 'PAYEE' && h.statut !== 'VALIDEE'">{{ h.statutLibelle }}</span></td>
              </tr>
            }
          </tbody>
        </table>
        @if (!v.lignes.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune séance relevée pour ce mois.</p></div> }</div>
      </section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class MesVacations implements OnInit {
  /** Mois affiché (paramètre « mois » de l'adresse, AAAA-MM). */
  readonly mois = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);

  ngOnInit() { this.charger(this.mois() ?? null); }

  private charger(mois: string | null) {
    this.http.get<Donnees>('/web-api/enseignant/vacations', { params: mois ? { mois } : {} }).subscribe({
      next: v => this.d.set(v),
      error: e => this.retour.erreur(e),
    });
  }

  protected aller(n: number) {
    const v = this.d();
    if (!v) return;
    const mois = moisDecale(v.mois, n);
    this.router.navigate([], { queryParams: { mois }, replaceUrl: true });
    this.charger(mois);
  }

  protected duree(min: number): string {
    return Math.floor(min / 60) + ' h' + (min % 60 > 0 ? ' ' + (min % 60) : '');
  }
}
