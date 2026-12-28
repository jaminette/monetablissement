import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { jour } from './modeles';

interface EtatPaydunya { configure: boolean; production: boolean; source: 'ETABLISSEMENT' | 'ENVIRONNEMENT' | null;
  masterFin: string | null; tokenFin: string | null; modifieLe: string | null; illisible: boolean; }

/** Bloc « Paiement en ligne » de la fiche : clés PayDunya propres à l'établissement (dans le formulaire de la fiche). */
@Component({
  selector: 'mt-paydunya-etablissement',
  imports: [FormsModule],
  template: `
<section class="mt-section"><h3><i class="fas fa-credit-card"></i>Paiement en ligne (PayDunya)</h3>
  @if (etat(); as e) {
    @if (!edition()) {
      @if (e.illisible) {
        <div class="mt-alert late mb-2" role="alert"><i class="fas fa-lock"></i>
          <div>Les clés enregistrées ne peuvent plus être déchiffrées (clé de chiffrement CHIFFREMENT_CLE ou secret JWT changé) :
            saisissez-les de nouveau. Le paiement en ligne est indisponible en attendant.</div></div>
      }
      @if (e.configure) {
        <div class="mt-fields">
          <div class="mt-field"><span class="mt-k">État</span><div class="mt-t1"><span class="mt-pill ok">Actif</span>
            <span class="mt-pill ms-1" [class.warn]="!e.production">{{ e.production ? 'Production' : 'Test (sandbox)' }}</span></div></div>
          <div class="mt-field"><span class="mt-k">Clés</span><div class="mt-t1">Principale {{ e.masterFin }} · token {{ e.tokenFin }}</div></div>
          <div class="mt-field"><span class="mt-k">Source</span><div class="mt-t1">{{ e.source === 'ETABLISSEMENT' ? 'Compte de l\\'établissement' : 'Clés du serveur (variables PAYDUNYA_*)' }}</div></div>
          @if (e.modifieLe) { <div class="mt-field"><span class="mt-k">Modifiées le</span><div class="mt-t1">{{ jour(e.modifieLe) }}</div></div> }
        </div>
      } @else {
        <p class="mt-muted mb-2">Pas de paiement en ligne : les parents règlent à la caisse de l'établissement. Saisissez les clés de son compte PayDunya
          (tableau de bord PayDunya › Intégrez notre API) pour que les paiements arrivent sur ce compte.</p>
      }
      <div class="d-flex gap-2 mt-2">
        <button type="button" class="mt-btn2 sm" (click)="editer()"><i class="fas fa-key"></i>{{ e.source === 'ETABLISSEMENT' && !e.illisible ? 'Changer les clés' : 'Saisir les clés' }}</button>
        @if (e.source === 'ETABLISSEMENT') { <button type="button" class="mt-btn2 sm" [disabled]="occupe()" (click)="retirer()"><i class="fas fa-trash"></i>Retirer</button> }
      </div>
    } @else {
      <div class="mt-fields">
        <div class="mt-field"><label for="pMaster">Clé principale</label>
          <input class="form-control" id="pMaster" autocomplete="off" [placeholder]="garder(e.masterFin)" [(ngModel)]="s.masterKey" [ngModelOptions]="{ standalone: true }"></div>
        <div class="mt-field"><label for="pPrivee">Clé privée</label>
          <input class="form-control" id="pPrivee" type="password" autocomplete="new-password" [placeholder]="e.source === 'ETABLISSEMENT' && !e.illisible ? 'Inchangée si vide' : ''" [(ngModel)]="s.privateKey" [ngModelOptions]="{ standalone: true }"></div>
        <div class="mt-field"><label for="pToken">Token</label>
          <input class="form-control" id="pToken" autocomplete="off" [placeholder]="garder(e.tokenFin)" [(ngModel)]="s.token" [ngModelOptions]="{ standalone: true }"></div>
        <div class="mt-field"><label for="pMode">Mode</label>
          <select class="form-select" id="pMode" [(ngModel)]="s.production" [ngModelOptions]="{ standalone: true }">
            <option [ngValue]="false">Test (sandbox)</option><option [ngValue]="true">Production</option></select></div>
      </div>
      <p class="mt-t2 mt-1 mb-2">Adresse de notification à déclarer chez PayDunya : <code>{{ origine }}/api/paydunya/notification</code></p>
      <div class="d-flex gap-2">
        <button type="button" class="mt-btn2 sm" (click)="edition.set(false)">Annuler</button>
        <button type="button" class="mt-btn sm" [disabled]="occupe()" (click)="enregistrer()"><i class="fas fa-check"></i>Enregistrer</button>
      </div>
    }
  } @else { <span class="mt-muted">Chargement…</span> }
</section>`,
  styles: [':host { display: block; margin-top: 22px; }'],
})
export class PaydunyaEtablissement {
  readonly etablissement = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly etat = signal<EtatPaydunya | null>(null);
  protected readonly edition = signal(false);
  protected readonly occupe = signal(false);
  protected readonly jour = jour;
  protected readonly origine = location.origin;
  protected s = { masterKey: '', privateKey: '', token: '', production: false };

  private get url() { return `/web-api/plateforme/etablissements/${this.etablissement()}/paydunya`; }

  ngOnInit() {
    this.http.get<EtatPaydunya>(this.url).subscribe({ next: e => this.etat.set(e), error: err => this.retour.erreur(err) });
  }

  protected garder(fin: string | null) {
    return this.etat()?.source === 'ETABLISSEMENT' && !this.etat()?.illisible && fin ? `Inchangée si vide (${fin})` : '';
  }

  protected editer() {
    this.s = { masterKey: '', privateKey: '', token: '', production: this.etat()?.production ?? false };
    this.edition.set(true);
  }

  protected async enregistrer() {
    this.occupe.set(true);
    try {
      this.etat.set(await firstValueFrom(this.http.put<EtatPaydunya>(this.url, this.s)));
      this.s = { masterKey: '', privateKey: '', token: '', production: false };
      this.edition.set(false);
      this.retour.ok('Clés PayDunya enregistrées.');
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async retirer() {
    if (!await this.retour.confirmer('Retirer les clés PayDunya', 'Le paiement en ligne de cet établissement sera désactivé.', 'Retirer', 'fa-trash')) return;
    this.occupe.set(true);
    try {
      this.etat.set(await firstValueFrom(this.http.delete<EtatPaydunya>(this.url)));
      this.retour.ok('Clés PayDunya retirées.');
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }
}
