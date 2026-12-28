import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { Abonnement, Facture, jour, pastilleFacture } from '../../plateforme/modeles';

interface PageAbonnement { abonnement: Abonnement | null; factures: Facture[]; du: number; enRetard: number; }

/** Abonnement de l'établissement à Smart Academy : formule, factures et reçus (lecture seule). */
@Component({
  selector: 'mt-abonnement',
  imports: [MontantPipe],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Abonnement Smart Academy</span></div></div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (v.enRetard) {
      <div class="mt-alert late mb-3" role="alert"><i class="fas fa-file-invoice-dollar"></i>
        <div><b>{{ v.enRetard | montant: 'FCFA' }} en retard de paiement.</b> Réglez auprès de l'équipe Smart Academy pour garder l'accès de votre établissement.</div></div>
    }
    <section class="mt-acc-kpis" aria-label="Abonnement">
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Formule</div><div class="v" style="font-size:22px">{{ v.abonnement?.actif ? v.abonnement!.formule : 'Aucune' }}</div>
        <div class="a">@if (v.abonnement?.actif) { {{ v.abonnement!.periodiciteLibelle }} · {{ v.abonnement!.montantPeriode | montant: 'FCFA' }} } @else { Contactez Smart Academy }</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Prochaine période</div>
        <div class="v" style="font-size:22px">{{ v.abonnement?.actif ? jour(v.abonnement!.prochaineFacture) : '—' }}</div><div class="a">Facture émise une semaine avant</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Reste à payer</div><div class="v">{{ v.du | montant: 'FCFA' }}</div>
        <div class="a">{{ v.enRetard ? (v.enRetard | montant: 'FCFA') + ' en retard' : 'Aucun retard' }}</div></div></div>
    </section>
    <section class="mt-card">
      <div class="mt-card-h"><div><h2><i class="fas fa-file-invoice-dollar"></i>Factures</h2>
        <p class="ds">Téléchargez vos factures et les reçus de vos paiements.</p></div></div>
      @if (v.factures.length) {
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Numéro</th><th>Période</th><th class="mt-num">Montant</th><th class="mt-num">Reste</th><th>Échéance</th><th>État</th><th>Reçus</th>
            <th class="act"><span class="mt-sr">Télécharger</span></th></tr></thead>
          <tbody>
            @for (f of v.factures; track f.id) {
              <tr>
                <td class="mt-t1">{{ f.numero }}</td>
                <td>{{ jour(f.periodeDebut) }} – {{ jour(f.periodeFin) }}</td>
                <td class="mt-num">{{ f.montant | montant: 'FCFA' }}</td>
                <td class="mt-num">{{ f.reste ? (f.reste | montant: 'FCFA') : '—' }}</td>
                <td>{{ jour(f.echeance) }}</td>
                <td><span class="mt-pill {{ pastille(f.statut) }}">{{ f.statutLibelle }}{{ f.joursRetard ? ' · ' + f.joursRetard + ' j' : '' }}</span></td>
                <td>@for (p of f.paiements; track p.id) {
                  <a class="mt-t2 d-block" [href]="base + f.id + '/paiements/' + p.id + '/recu'" target="_blank" rel="noopener"><i class="fas fa-receipt"></i> {{ p.recu }} · {{ p.montant | montant: 'FCFA' }}</a>
                } @empty { <span class="mt-t2">—</span> }</td>
                <td class="act"><a class="mt-ib" [href]="base + f.id + '/pdf'" target="_blank" rel="noopener" title="Facture PDF" aria-label="Facture PDF"><i class="fas fa-file-pdf"></i></a></td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-file-invoice-dollar"></i></div><h3>Aucune facture</h3><p>Les factures de votre abonnement apparaîtront ici.</p></div>
      }
    </section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class AbonnementDirection {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageAbonnement | null>(null);
  protected readonly jour = jour;
  protected readonly pastille = pastilleFacture;
  protected readonly base = '/web-api/direction/abonnement/factures/';

  constructor() {
    this.http.get<PageAbonnement>('/web-api/direction/abonnement').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }
}
