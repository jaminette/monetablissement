import { Component, inject, input, output, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { Choix, Facture } from './modeles';

/** Dialogue « Enregistrer un paiement » d'une facture de la plateforme (paiement reçu hors ligne). */
@Component({
  selector: 'mt-paiement-facture',
  imports: [FormsModule, MontantPipe],
  template: `
<div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tPaiement" (click)="ferme.emit()">
  <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
    <form class="modal-content" #fp="ngForm" (ngSubmit)="enregistrer()">
      <div class="modal-header"><h2 class="modal-title" id="tPaiement">Enregistrer un paiement</h2>
        <button type="button" class="btn-close" aria-label="Fermer" (click)="ferme.emit()"></button></div>
      <div class="modal-body mt-stack" style="gap:6px">
        <p class="mb-1"><b>{{ facture().numero }}</b> · {{ facture().etablissement }}<br>
          <span class="mt-t2">Reste à payer : {{ facture().reste | montant: 'FCFA' }}</span></p>
        <div class="mt-field"><label for="pMontant">Montant reçu (FCFA) <span class="req">*</span></label>
          <input type="number" class="form-control mt-num" id="pMontant" name="montant" required min="1" [max]="facture().reste" [(ngModel)]="p.montant"></div>
        <div class="mt-field"><label for="pDate">Date <span class="req">*</span></label>
          <input type="date" class="form-control" id="pDate" name="date" required [max]="aujourdhui" [(ngModel)]="p.date"></div>
        <div class="mt-field"><label for="pMode">Mode <span class="req">*</span></label>
          <select class="form-select" id="pMode" name="mode" required [(ngModel)]="p.mode">
            @for (m of modes(); track m.valeur) { <option [value]="m.valeur">{{ m.libelle }}</option> }</select></div>
        <div class="mt-field"><label for="pRef">Référence</label>
          <input class="form-control" id="pRef" name="reference" maxlength="100" placeholder="N° de virement, de transaction…" [(ngModel)]="p.reference"></div>
        <div class="mt-field"><label for="pNote">Note</label>
          <input class="form-control" id="pNote" name="note" maxlength="300" [(ngModel)]="p.note"></div>
        <p class="mt-t2 mb-0 mt-2">Un reçu numéroté est créé ; la facture passe à « Payée » quand elle est soldée.</p>
      </div>
      <div class="modal-footer"><button type="button" class="mt-btn2" (click)="ferme.emit()">Annuler</button>
        <button type="submit" class="mt-btn" [disabled]="fp.invalid || envoi()"><i class="fas fa-check"></i>Enregistrer</button></div>
    </form>
  </div>
</div>
<div class="modal-backdrop show"></div>`,
})
export class PaiementFacture {
  readonly facture = input.required<Facture>();
  /** Paiement enregistré : facture à jour. */
  readonly enregistre = output<Facture>();
  readonly ferme = output<void>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly modes = signal<Choix[]>([]);
  protected readonly envoi = signal(false);
  protected readonly aujourdhui = new Date().toISOString().slice(0, 10);
  protected p = { montant: 0, date: this.aujourdhui, mode: 'VIREMENT', reference: '', note: '' };

  ngOnInit() {
    this.p.montant = this.facture().reste;
    this.http.get<Choix[]>('/web-api/plateforme/modes-paiement').subscribe(m => this.modes.set(m));
  }

  protected async enregistrer() {
    this.envoi.set(true);
    try {
      const f = await firstValueFrom(this.http.post<Facture>(`/web-api/plateforme/factures/${this.facture().id}/paiements`, this.p));
      const recu = f.paiements[f.paiements.length - 1]?.recu;
      this.retour.ok(`Paiement enregistré${recu ? ' (reçu ' + recu + ')' : ''}.`);
      this.enregistre.emit(f);
    } catch (e) { this.retour.erreur(e); } finally { this.envoi.set(false); }
  }
}
