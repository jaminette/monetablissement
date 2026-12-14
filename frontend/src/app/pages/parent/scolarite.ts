import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Echeance, ScolariteParent, Situation } from '../../core/modeles';
import { MontantPipe, montant } from '../../core/montant';
import { Retour } from '../../core/retour';

interface APayer { eleveId: number; eleve: string; fraisId: number | null; objet: string; maximum: number; montant: number | null; }

/** Frais de scolarité de chaque enfant : échéancier, paiement en ligne par Paystack (carte, Mobile Money), paiements et reçus. */
@Component({
  selector: 'mt-scolarite-parent',
  imports: [DatePipe, FormsModule, MontantPipe],
  host: { '(document:keydown.escape)': 'aPayer.set(null)' },
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Frais de scolarité</span></div>
  @if (d(); as v) { <span class="mt-count">Année {{ v.annee }}</span> }
</div></div>
<main class="mt-page">
  @if (verification()) {
    <div class="mt-alert"><i class="fas fa-circle-notch fa-spin"></i><div>Vérification du paiement auprès de Paystack…</div></div>
  }
  @if (bilan(); as b) {
    <div class="mt-alert" [class.ok]="b.paye" [class.warn]="!b.paye"><i class="fas" [class.fa-circle-check]="b.paye" [class.fa-triangle-exclamation]="!b.paye"></i>
      <div><b>{{ b.paye ? 'Paiement enregistré.' : 'Paiement non enregistré.' }}</b> {{ b.message }}
        @if (b.paiementId) { <a target="_blank" [href]="'/parent/scolarite/paiements/' + b.paiementId + '/recu'">Voir le reçu</a> }</div></div>
  }
  @if (d(); as v) {
    @if (!v.comptes.length) { <div class="mt-empty mt-card"><p class="mb-0">Aucun enfant rattaché à votre compte.</p></div> }
    @for (c of v.comptes; track c.situation.eleveId) {
      <section class="mt-card mb-3">
        <div class="mt-card-h"><div class="mt-who">
          <span class="mt-av">@if (c.situation.photo) { <img [src]="c.situation.photo" alt=""> } @else { {{ c.situation.prenom.charAt(0) }} }</span>
          <div><h2 class="m-0">{{ c.situation.prenom }} {{ c.situation.nom }}</h2><span class="mt-t2">{{ c.situation.classe }}</span></div></div>
          <div class="ms-auto mt-actions">
            @if (c.situation.enRetard > 0) { <span class="mt-pill late">{{ c.situation.enRetard | montant: v.devise }} en retard</span> }
            @else if (c.situation.du > 0) { <span class="mt-pill ok">{{ c.situation.reste === 0 ? 'Soldé' : 'À jour' }}</span> }
            @if (enLigne() && c.situation.reste > 0) {
              <button type="button" class="mt-btn sm" (click)="payerTout(c.situation)"><i class="fas fa-credit-card"></i>Payer le reste</button>
            }
          </div>
        </div>
        <div class="mt-card-b">
          <div class="mt-solde mb-3">
            <div><span>Total de l'année</span><b>{{ c.situation.du | montant: v.devise }}</b></div>
            <div><span>Déjà réglé</span><b>{{ c.situation.paye | montant: v.devise }}</b></div>
            <div [class.retard]="c.situation.enRetard > 0"><span>Reste à payer</span><b>{{ c.situation.reste | montant: v.devise }}</b></div>
          </div>
          @if (prochaine(c.situation); as p) {
            <p class="mb-3">Prochaine échéance : <b>{{ p.frais }} – {{ p.tranche }}, {{ p.reste | montant: v.devise }} avant le {{ p.dateLimite | date: 'dd/MM/yyyy' }}</b></p>
          }
          <div class="mt-scroll">
            <table class="mt-table">
              <thead><tr><th>Frais</th><th>Échéance</th><th>Date limite</th><th class="r">Montant</th><th class="r">Reste</th><th>État</th>@if (enLigne()) { <th class="act"></th> }</tr></thead>
              <tbody>@for (e of c.situation.echeances; track $index) {
                <tr><td class="mt-t1">{{ e.frais }}</td><td>{{ e.tranche }}</td><td>{{ e.dateLimite | date: 'dd/MM/yyyy' }}</td>
                  <td class="r mt-num">{{ e.du | montant }}</td><td class="r mt-num mt-t1">{{ e.reste | montant }}</td>
                  <td><span class="mt-pill" [class.ok]="e.reste === 0" [class.late]="e.reste > 0 && e.enRetard" [class.warn]="e.reste > 0 && !e.enRetard && e.paye > 0">{{ e.statut }}</span></td>
                  @if (enLigne()) {
                    <td class="act">@if (e.reste > 0) { <button type="button" class="mt-btn2 sm" (click)="payerEcheance(c.situation, e)">Payer</button> }</td>
                  }
                </tr>
              }</tbody>
            </table>
            @if (!c.situation.echeances.length) { <p class="mt-t2 m-0 py-2">Aucun frais pour le moment.</p> }
          </div>
          @if (c.paiements.length) {
            <h3 class="mt-t1 mt-4 mb-2" style="font-size:15px">Paiements et reçus</h3>
            <table class="mt-table"><tbody>
              @for (p of c.paiements; track p.id) {
                <tr [class.annule]="p.annule">
                  <td>{{ p.date | date: 'dd/MM/yyyy' }}</td><td class="mt-num">{{ p.numero }}</td><td>{{ p.modeLibelle }}</td>
                  <td class="r mt-num mt-t1">{{ p.montant | montant: v.devise }}</td>
                  <td class="act">@if (p.annule) { <span class="mt-pill late">Annulé</span> }
                    @else { <a class="mt-btn2 sm" target="_blank" [href]="'/parent/scolarite/paiements/' + p.id + '/recu'"><i class="fas fa-receipt"></i>Reçu</a> }</td>
                </tr>
              }
            </tbody></table>
          }
        </div>
      </section>
    }

    @if (aPayer(); as a) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tPayer" (click)="aPayer.set(null)">
        <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
          <form class="modal-content" #fp="ngForm" (ngSubmit)="payer(fp, a)">
            <div class="modal-header"><h2 class="modal-title" id="tPayer">Payer en ligne</h2>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="aPayer.set(null)"></button></div>
            <div class="modal-body">
              <p class="mb-3"><b>{{ a.eleve }}</b> · {{ a.objet }}</p>
              <div class="mt-field"><label for="pMontant">Montant ({{ v.devise }}) <span class="req">*</span></label>
                <input type="number" class="form-control mt-num" id="pMontant" name="montant" required min="1" [max]="a.maximum" step="1" [(ngModel)]="a.montant">
                <div class="help">Au plus {{ maximum(a) }}. Vous pouvez payer une partie seulement.</div></div>
              <div class="mt-alert mb-0 mt-3"><i class="fas fa-lock"></i>
                <div>Vous allez être dirigé vers la page de paiement sécurisée <b>Paystack</b> (carte bancaire, Mobile Money…). Le reçu est disponible ici dès votre retour.</div></div>
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="aPayer.set(null)">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fp.invalid || !a.montant || a.montant < 1 || a.montant > a.maximum || envoi()">
                @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-arrow-up-right-from-square"></i> }Continuer vers Paystack</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class ScolariteParentComponent {
  /** Référence renvoyée par Paystack dans l'adresse de retour (?reference=…). */
  readonly reference = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<ScolariteParent | null>(null);
  protected readonly enLigne = signal(false);
  protected readonly aPayer = signal<APayer | null>(null);
  protected readonly envoi = signal(false);
  protected readonly verification = signal(false);
  protected readonly bilan = signal<{ paye: boolean; message: string; paiementId: number | null } | null>(null);

  constructor() {
    this.charger();
    this.http.get<{ actif: boolean }>('/web-api/parent/paiements/disponible').subscribe({ next: r => this.enLigne.set(r.actif), error: () => this.enLigne.set(false) });
    effect(() => {
      const ref = this.reference();
      if (ref) this.verifier(ref);
    });
  }

  private charger() {
    this.http.get<ScolariteParent>('/web-api/parent/scolarite').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  private async verifier(reference: string) {
    this.verification.set(true);
    // Retire la référence de l'adresse : un rechargement ne relance pas la vérification
    this.router.navigate([], { queryParams: {}, replaceUrl: true });
    try {
      const b = await firstValueFrom(this.http.post<{ paye: boolean; message: string; paiementId: number | null }>('/web-api/parent/paiements/paystack/verifier', { reference }));
      this.bilan.set(b);
      if (b.paye) this.charger();
    } catch (err) {
      this.bilan.set({ paye: false, message: (err as { error?: { message?: string } })?.error?.message ?? 'Vérification impossible pour le moment.', paiementId: null });
    }
    this.verification.set(false);
  }

  protected prochaine(s: Situation): Echeance | null {
    return s.echeances.filter(e => e.reste > 0).sort((a, b) => a.dateLimite.localeCompare(b.dateLimite))[0] ?? null;
  }

  protected payerTout(s: Situation) {
    this.aPayer.set({ eleveId: s.eleveId, eleve: s.prenom + ' ' + s.nom, fraisId: null, objet: 'Reste de l\'année', maximum: s.reste, montant: s.reste });
  }

  protected payerEcheance(s: Situation, e: Echeance) {
    const maximum = s.echeances.filter(x => x.fraisId === e.fraisId).reduce((t, x) => t + x.reste, 0);
    this.aPayer.set({ eleveId: s.eleveId, eleve: s.prenom + ' ' + s.nom, fraisId: e.fraisId, objet: e.frais + ' – ' + e.tranche, maximum, montant: e.reste });
  }

  protected maximum(a: APayer) { return montant(a.maximum, this.d()?.devise); }

  protected async payer(f: NgForm, a: APayer) {
    if (f.invalid || !a.montant) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ url: string }>('/web-api/parent/paiements/paystack', { enfantId: a.eleveId, fraisId: a.fraisId, montant: Math.round(a.montant) }));
      window.location.href = r.url;
      return; // la page part vers Paystack
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
