import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Echeance, ScolariteParent, Situation } from '../../core/modeles';
import { MontantPipe, montant } from '../../core/montant';
import { Retour } from '../../core/retour';

interface APayer { eleveId: number; eleve: string; fraisId: number | null; objet: string; maximum: number; echeance: number | null; montant: number | null; canal: string; }

/** Frais de scolarité de chaque enfant : échéancier, paiement en ligne par PayDunya (Mobile Money, carte), paiements et reçus. */
@Component({
  selector: 'mt-scolarite-parent',
  imports: [DatePipe, FormsModule, MontantPipe],
  host: { '(document:keydown.escape)': 'fermer()' },
  styles: [`
    .mt-pay { max-width: 580px; }
    .mt-pay .modal-header { align-items: flex-start; }
    .mt-pay .modal-body { overflow-y: auto; }
    .mt-pay-test { display: flex; gap: .5rem; align-items: center; background: #FFF7E6; color: #8A5300; border-radius: 8px; padding: .5rem .75rem; font-size: .875rem; margin-bottom: 1rem; }
    .mt-pay-etape { display: flex; align-items: center; gap: .5rem; font-weight: 600; margin-bottom: .5rem; }
    .mt-pay-etape span { width: 1.5rem; height: 1.5rem; border-radius: 50%; background: var(--mt-pri); color: #fff; display: inline-grid; place-items: center; font-size: .8rem; }
    .mt-pay-montant { display: flex; align-items: baseline; gap: .5rem; border: 1px solid var(--bs-border-color, #D0D5DD); border-radius: 10px; padding: .5rem 1rem; }
    .mt-pay-montant:focus-within { border-color: var(--mt-pri); box-shadow: 0 0 0 3px color-mix(in srgb, var(--mt-pri) 20%, transparent); }
    .mt-pay-montant input { border: 0; outline: 0; flex: 1; min-width: 0; font-size: 1.75rem; font-weight: 700; font-variant-numeric: tabular-nums; background: transparent; }
    .mt-pay-montant b { color: #667085; }
    .mt-pay-raccourcis { display: flex; flex-wrap: wrap; gap: .5rem; margin: .5rem 0 .25rem; }
    .mt-pay-raccourcis button { border: 1px solid #D0D5DD; background: #fff; border-radius: 999px; padding: .25rem .75rem; font-size: .85rem; }
    .mt-pay-raccourcis button.on { border-color: var(--mt-pri); color: var(--mt-pri); background: color-mix(in srgb, var(--mt-pri) 8%, #fff); font-weight: 600; }
    .mt-pay-err { color: #B42318; font-size: .85rem; }
    .mt-pay-moyens { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .5rem; }
    .mt-pay-moyen { position: relative; display: flex; align-items: center; gap: .6rem; border: 1px solid #D0D5DD; border-radius: 10px; padding: .6rem .75rem; cursor: pointer; transition: border-color .15s, background .15s; }
    .mt-pay-moyen:hover { border-color: #98A2B3; }
    .mt-pay-moyen.on { border-color: var(--mt-pri); background: color-mix(in srgb, var(--mt-pri) 6%, #fff); box-shadow: 0 0 0 1px var(--mt-pri); }
    .mt-pay-moyen input { position: absolute; opacity: 0; pointer-events: none; }
    .mt-pay-moyen:has(input:focus-visible) { outline: 2px solid var(--mt-pri); outline-offset: 2px; }
    .mt-pay-moyen .logo { width: 2.25rem; height: 2.25rem; border-radius: 8px; color: #fff; display: grid; place-items: center; flex: none; }
    .mt-pay-moyen .nom { display: flex; flex-direction: column; line-height: 1.2; min-width: 0; }
    .mt-pay-moyen .nom small { color: #667085; }
    .mt-pay-moyen .coche { margin-left: auto; color: var(--mt-pri); font-size: .85rem; opacity: 0; }
    .mt-pay-moyen.on .coche { opacity: 1; }
    .mt-pay-recap { display: flex; gap: .6rem; margin-top: 1rem; padding: .75rem 1rem; border-radius: 10px; background: #F2F4F7; font-size: .9rem; }
    .mt-pay-recap > i { margin-top: .2rem; color: #1F8F5A; }
  `],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Frais de scolarité</span></div>
  @if (d(); as v) { <span class="mt-count">Année {{ v.annee }}</span> }
</div></div>
<main class="mt-page">
  @if (verification()) {
    <div class="mt-alert"><i class="fas fa-circle-notch fa-spin"></i><div>Vérification du paiement auprès de PayDunya…</div></div>
  }
  @if (bilan(); as b) {
    <div class="mt-alert" [class.ok]="b.paye" [class.warn]="!b.paye"><i class="fas" [class.fa-circle-check]="b.paye" [class.fa-triangle-exclamation]="!b.paye"></i>
      <div><b>{{ b.paye ? 'Paiement enregistré.' : 'Paiement non enregistré.' }}</b> {{ b.message }}
        @if (b.paiementId) { <a target="_blank" [href]="'/parent/scolarite/paiements/' + b.paiementId + '/recu'">Voir le reçu</a> }</div></div>
  }
  @if (d(); as v) {
    @if (!enLigne() && reste(v) > 0) {
      <div class="mt-alert"><i class="fas fa-circle-info"></i><div>Le paiement en ligne n'est pas encore activé par l'établissement. Vous pouvez régler à la caisse de l'école.</div></div>
    }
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
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tPayer" (click)="fermer()">
        <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable mt-pay" (click)="$event.stopPropagation()">
          <form class="modal-content" style="max-height: calc(100vh - 2rem)" #fp="ngForm" (ngSubmit)="payer(fp, a)">
            <div class="modal-header">
              <div><h2 class="modal-title" id="tPayer">Payer la scolarité</h2>
                <div class="mt-t2">{{ a.eleve }} · {{ a.objet }}</div></div>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="fermer()"></button></div>
            <div class="modal-body">
              @if (test()) { <div class="mt-pay-test"><i class="fas fa-flask"></i>Mode test : aucun argent réel n'est débité.</div> }

              <div class="mt-pay-etape"><span>1</span>Montant à payer</div>
              <div class="mt-pay-montant">
                <input type="number" id="pMontant" name="montant" required min="1" [max]="a.maximum" step="1" inputmode="numeric"
                       aria-label="Montant à payer" [(ngModel)]="a.montant">
                <b>{{ v.devise }}</b>
              </div>
              <div class="mt-pay-raccourcis">
                @if (a.echeance && a.echeance < a.maximum) {
                  <button type="button" [class.on]="a.montant === a.echeance" (click)="a.montant = a.echeance">Cette échéance · {{ a.echeance | montant: v.devise }}</button>
                }
                <button type="button" [class.on]="a.montant === a.maximum" (click)="a.montant = a.maximum">{{ a.fraisId ? 'Tout ce frais' : 'Tout le reste' }} · {{ a.maximum | montant: v.devise }}</button>
                @if (a.maximum >= 2000) {
                  <button type="button" [class.on]="a.montant === moitie(a)" (click)="a.montant = moitie(a)">La moitié · {{ moitie(a) | montant: v.devise }}</button>
                }
              </div>
              @if (a.montant && a.montant > a.maximum) { <div class="mt-pay-err">Le montant dépasse le reste à payer ({{ maximum(a) }}).</div> }
              @else { <div class="help">Vous pouvez payer une partie seulement : le reste restera dû.</div> }

              <div class="mt-pay-etape mt-4"><span>2</span>Moyen de paiement</div>
              <div class="mt-pay-moyens" role="radiogroup" aria-label="Moyen de paiement">
                @for (m of moyens(); track m.code) {
                  <label class="mt-pay-moyen" [class.on]="a.canal === m.code">
                    <input type="radio" name="canal" required [value]="m.code" [(ngModel)]="a.canal">
                    <span class="logo" [style.background]="couleur(m.code)"><i class="fas" [class.fa-credit-card]="m.code === 'card'" [class.fa-mobile-screen-button]="m.code !== 'card'"></i></span>
                    <span class="nom"><b>{{ m.code === 'card' ? 'Carte bancaire' : m.libelle }}</b><small>{{ m.code === 'card' ? 'Visa, Mastercard' : 'Mobile Money' }}</small></span>
                    <i class="fas fa-circle-check coche"></i>
                  </label>
                }
              </div>

              @if (erreur()) { <div class="mt-alert warn mt-3 mb-0"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }

              <div class="mt-pay-recap">
                <i class="fas fa-lock"></i>
                <div>
                  @if (a.canal && a.montant && a.montant <= a.maximum) {
                    Vous allez payer <b>{{ a.montant | montant: v.devise }}</b> par <b>{{ libelle(a.canal) }}</b> sur la page sécurisée <b>PayDunya</b>.
                  } @else { Choisissez le montant et le moyen de paiement. }
                  Votre reçu sera disponible ici dès votre retour.
                </div>
              </div>
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="fermer()">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fp.invalid || !a.canal || !a.montant || a.montant < 1 || a.montant > a.maximum || envoi()">
                @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i>Connexion à PayDunya… }
                @else { <i class="fas fa-lock"></i>Payer {{ (a.montant && a.montant <= a.maximum ? a.montant : 0) | montant: v.devise }} }</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class ScolariteParentComponent {
  /** Facture renvoyée par PayDunya dans l'adresse de retour (?token=…). */
  readonly token = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<ScolariteParent | null>(null);
  protected readonly enLigne = signal(false);
  protected readonly test = signal(false);
  protected readonly moyens = signal<{ code: string; libelle: string }[]>([]);
  protected reste(v: { comptes: { situation: { reste: number } }[] }): number { return v.comptes.reduce((t, c) => t + c.situation.reste, 0); }
  protected readonly aPayer = signal<APayer | null>(null);
  protected readonly envoi = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly verification = signal(false);
  protected readonly bilan = signal<{ paye: boolean; message: string; paiementId: number | null } | null>(null);

  constructor() {
    this.charger();
    this.http.get<{ actif: boolean; test: boolean; moyens: { code: string; libelle: string }[] }>('/web-api/parent/paiements/disponible').subscribe({
      next: r => { this.enLigne.set(r.actif); this.test.set(r.test); this.moyens.set(r.moyens); }, error: () => this.enLigne.set(false) });
    effect(() => {
      const t = this.token();
      if (t) this.verifier(t);
    });
  }

  private charger() {
    this.http.get<ScolariteParent>('/web-api/parent/scolarite').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  private async verifier(token: string) {
    this.verification.set(true);
    // Retire le token de l'adresse : un rechargement ne relance pas la vérification
    this.router.navigate([], { queryParams: {}, replaceUrl: true });
    try {
      const b = await firstValueFrom(this.http.post<{ paye: boolean; message: string; paiementId: number | null }>('/web-api/parent/paiements/paydunya/verifier', { token }));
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
    this.aPayer.set({ eleveId: s.eleveId, eleve: s.prenom + ' ' + s.nom, fraisId: null, objet: 'Reste de l\'année', maximum: s.reste, echeance: null, montant: s.reste, canal: '' });
  }

  protected payerEcheance(s: Situation, e: Echeance) {
    const maximum = s.echeances.filter(x => x.fraisId === e.fraisId).reduce((t, x) => t + x.reste, 0);
    this.aPayer.set({ eleveId: s.eleveId, eleve: s.prenom + ' ' + s.nom, fraisId: e.fraisId, objet: e.frais + ' – ' + e.tranche, maximum, echeance: e.reste, montant: e.reste, canal: '' });
  }

  protected maximum(a: APayer) { return montant(a.maximum, this.d()?.devise); }
  protected moitie(a: APayer) { return Math.ceil(a.maximum / 2); }
  protected libelle(code: string) { const m = this.moyens().find(x => x.code === code); return code === 'card' ? 'carte bancaire' : m?.libelle ?? code; }
  protected couleur(code: string) {
    return ({ 'wave-ci': '#1DC8FF', 'orange-money-ci': '#FF7900', 'mtn-ci': '#E0B000', 'moov-ci': '#0066B3', card: '#344054' } as Record<string, string>)[code] ?? '#667085';
  }
  protected fermer() { if (!this.envoi()) { this.aPayer.set(null); this.erreur.set(null); } }

  protected async payer(f: NgForm, a: APayer) {
    if (f.invalid || !a.montant) return;
    this.erreur.set(null);
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ url: string }>('/web-api/parent/paiements/paydunya', { enfantId: a.eleveId, fraisId: a.fraisId, montant: Math.round(a.montant), canal: a.canal }));
      window.location.href = r.url;
      return; // la page part vers PayDunya
    } catch (err) {
      this.erreur.set((err as { error?: { message?: string } })?.error?.message ?? 'Paiement impossible pour le moment. Réessayez dans quelques minutes.');
    }
    this.envoi.set(false);
  }
}
