import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { PaiementFacture } from './paiement-facture';
import { Abonnement, Choix, Facture, Formule, Relance, depuis, jour, pastilleFacture } from './modeles';

/** Bloc « Abonnement et factures » de la fiche d'un établissement (dans le formulaire de la fiche : pas de <form> ici). */
@Component({
  selector: 'mt-abonnement-etablissement',
  imports: [FormsModule, MontantPipe, PaiementFacture],
  template: `
<section class="mt-section"><h3><i class="fas fa-file-contract"></i>Abonnement</h3>
  @if (charge()) {
    @if (abo(); as a) {
      @if (a.actif && !edition()) {
        <div class="mt-fields">
          <div class="mt-field"><span class="mt-k">Formule</span><div class="mt-t1">{{ a.formule }}</div></div>
          <div class="mt-field"><span class="mt-k">Facturation</span><div class="mt-t1">{{ a.periodiciteLibelle }} · {{ a.montantPeriode | montant: 'FCFA' }}</div></div>
          <div class="mt-field"><span class="mt-k">Depuis le</span><div class="mt-t1">{{ jour(a.dateDebut) }}</div></div>
          <div class="mt-field"><span class="mt-k">Prochaine période</span><div class="mt-t1">{{ jour(a.prochaineFacture) }}</div></div>
        </div>
        <div class="d-flex gap-2 mt-2">
          <button type="button" class="mt-btn2 sm" (click)="editer(a)"><i class="fas fa-pen"></i>Changer de formule</button>
          <button type="button" class="mt-btn2 sm" [disabled]="occupe()" (click)="resilier()"><i class="fas fa-xmark"></i>Résilier</button>
        </div>
      } @else if (!a.actif && !edition()) {
        <p class="mt-muted mb-2">Abonnement {{ a.formule }} résilié : plus aucune facture n'est émise. Les factures déjà émises restent dues.</p>
        <button type="button" class="mt-btn2 sm" (click)="editer(null)"><i class="fas fa-rotate"></i>Nouvel abonnement</button>
      }
    } @else if (!edition()) {
      <p class="mt-muted mb-2">Aucun abonnement : aucune facture n'est émise pour cet établissement.</p>
      <button type="button" class="mt-btn sm" (click)="editer(null)"><i class="fas fa-plus"></i>Souscrire un abonnement</button>
    }
    @if (edition()) {
      <div class="mt-fields">
        <div class="mt-field"><label for="aFormule">Formule <span class="req">*</span></label>
          <select class="form-select" id="aFormule" [(ngModel)]="e.formuleId" [ngModelOptions]="{ standalone: true }">
            <option [ngValue]="null">Choisir…</option>
            @for (f of formules(); track f.id) {
              @if (f.active || f.id === e.formuleId) { <option [ngValue]="f.id">{{ f.nom }} · {{ f.prixMensuel | montant: 'FCFA' }} / mois</option> }
            }</select></div>
        <div class="mt-field"><label for="aPer">Périodicité <span class="req">*</span></label>
          <select class="form-select" id="aPer" [(ngModel)]="e.periodicite" [ngModelOptions]="{ standalone: true }">
            @for (p of periodicites(); track p.valeur) { <option [value]="p.valeur">{{ p.libelle }}</option> }</select></div>
        @if (!abo()?.actif) {
          <div class="mt-field"><label for="aDebut">Début</label>
            <input type="date" class="form-control" id="aDebut" [(ngModel)]="e.dateDebut" [ngModelOptions]="{ standalone: true }"></div>
        }
      </div>
      <p class="mt-t2 mt-1 mb-2">@if (abo()?.actif) { Le changement vaut à partir de la prochaine période ; les factures émises ne changent pas. }
        @else { La première facture couvre la période qui commence à cette date ; une date passée facture aussi les périodes écoulées. }</p>
      @if (!formules().length) { <div class="mt-alert warn mb-2"><i class="fas fa-circle-info"></i><div>Créez d'abord une formule dans « Formules ».</div></div> }
      <div class="d-flex gap-2">
        <button type="button" class="mt-btn2 sm" (click)="edition.set(false)">Annuler</button>
        <button type="button" class="mt-btn sm" [disabled]="occupe() || !e.formuleId" (click)="enregistrer()"><i class="fas fa-check"></i>Enregistrer</button>
      </div>
    }
  } @else { <span class="mt-muted">Chargement…</span> }
</section>

<section class="mt-section"><h3><i class="fas fa-file-invoice-dollar"></i>Factures</h3>
  @if (factures().length) {
    <div class="mt-scroll"><table class="mt-table">
      <thead><tr><th>Numéro</th><th>Période</th><th class="mt-num">Montant</th><th class="mt-num">Reste</th><th>Échéance</th><th>État</th>
        <th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
      <tbody>
        @for (f of factures(); track f.id) {
          <tr>
            <td class="mt-t1">{{ f.numero }}</td>
            <td>{{ jour(f.periodeDebut) }} – {{ jour(f.periodeFin) }}</td>
            <td class="mt-num">{{ f.montant | montant: 'FCFA' }}</td>
            <td class="mt-num">{{ f.reste ? (f.reste | montant: 'FCFA') : '—' }}</td>
            <td>{{ jour(f.echeance) }}</td>
            <td><span class="mt-pill {{ pastille(f.statut) }}" [title]="f.motifAnnulation ?? ''">{{ f.statutLibelle }}{{ f.joursRetard ? ' · ' + f.joursRetard + ' j' : '' }}</span>
              @if (f.relanceeLe && f.reste) { <span class="mt-t2 d-block"><i class="fas fa-paper-plane"></i> Relancée {{ depuis(f.relanceeLe) }}</span> }
              @for (p of f.paiements; track p.id) { <a class="mt-t2 d-block" [href]="'/web-api/plateforme/factures/' + f.id + '/paiements/' + p.id + '/recu'" target="_blank" rel="noopener"><i class="fas fa-receipt"></i> {{ p.recu }} · {{ p.montant | montant: 'FCFA' }} · {{ p.modeLibelle }} · {{ jour(p.date) }}</a> }</td>
            <td class="act">
              <a class="mt-ib" [href]="'/web-api/plateforme/factures/' + f.id + '/pdf'" target="_blank" rel="noopener" title="Facture PDF" aria-label="Facture PDF"><i class="fas fa-file-pdf"></i></a>
              @if (f.reste) {
                <button type="button" class="mt-ib" title="Enregistrer un paiement" aria-label="Enregistrer un paiement" (click)="aPayer.set(f)"><i class="fas fa-money-bill-wave"></i></button>
                <button type="button" class="mt-ib" [disabled]="occupe()" [title]="f.statut === 'EN_RETARD' ? 'Envoyer un avis de retard' : 'Envoyer un rappel'" aria-label="Relancer par e-mail" (click)="relancer(f)"><i class="fas fa-paper-plane"></i></button>
                @if (!f.paiements.length) {
                  <button type="button" class="mt-ib" title="Annuler la facture" aria-label="Annuler la facture" (click)="annuler(f)"><i class="fas fa-ban"></i></button>
                }
              }</td>
          </tr>
        }
      </tbody>
    </table></div>
  } @else { <span class="mt-muted">Aucune facture.</span> }
</section>
@if (aPayer(); as f) {
  <mt-paiement-facture [facture]="f" (ferme)="aPayer.set(null)" (enregistre)="aPayer.set(null); charger()" />
}`,
  styles: [':host { display: block; margin-top: 22px; }'],
})
export class AbonnementEtablissement {
  readonly etablissement = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly abo = signal<Abonnement | null>(null);
  protected readonly factures = signal<Facture[]>([]);
  protected readonly formules = signal<Formule[]>([]);
  protected readonly periodicites = signal<Choix[]>([]);
  protected readonly charge = signal(false);
  protected readonly edition = signal(false);
  protected readonly occupe = signal(false);
  protected readonly aPayer = signal<Facture | null>(null);
  protected readonly jour = jour;
  protected readonly depuis = depuis;
  protected readonly pastille = pastilleFacture;
  protected e: { formuleId: number | null; periodicite: string; dateDebut: string } = { formuleId: null, periodicite: 'MENSUEL', dateDebut: '' };

  ngOnInit() {
    this.http.get<Formule[]>('/web-api/plateforme/formules').subscribe(f => this.formules.set(f));
    this.http.get<Choix[]>('/web-api/plateforme/periodicites').subscribe(p => this.periodicites.set(p));
    this.charger();
  }

  protected async charger() {
    try {
      const base = `/web-api/plateforme/etablissements/${this.etablissement()}`;
      const [a, f] = await Promise.all([
        firstValueFrom(this.http.get<Abonnement | null>(base + '/abonnement')),
        firstValueFrom(this.http.get<Facture[]>('/web-api/plateforme/factures', { params: { etablissement: this.etablissement() } })),
      ]);
      this.abo.set(a ?? null);
      this.factures.set(f);
      this.charge.set(true);
    } catch (err) { this.retour.erreur(err); }
  }

  protected editer(a: Abonnement | null) {
    this.e = a?.actif ? { formuleId: a.formuleId, periodicite: a.periodicite, dateDebut: '' }
      : { formuleId: null, periodicite: 'MENSUEL', dateDebut: new Date().toISOString().slice(0, 10) };
    this.edition.set(true);
  }

  protected async enregistrer() {
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.put(`/web-api/plateforme/etablissements/${this.etablissement()}/abonnement`,
        { formuleId: this.e.formuleId, periodicite: this.e.periodicite, dateDebut: this.e.dateDebut || null }));
      this.retour.ok('Abonnement enregistré.');
      this.edition.set(false);
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async resilier() {
    if (!await this.retour.confirmer('Résilier l\'abonnement', 'Plus aucune facture ne sera émise. Les factures déjà émises restent dues et l\'établissement garde son accès.', 'Résilier', 'fa-xmark')) return;
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.post(`/web-api/plateforme/etablissements/${this.etablissement()}/abonnement/resilier`, {}));
      this.retour.ok('Abonnement résilié.');
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async relancer(f: Facture) {
    const retard = f.statut === 'EN_RETARD';
    if (!await this.retour.confirmer(retard ? 'Avis de retard' : 'Rappel de facture',
      `Envoyer par e-mail ${retard ? 'un avis de retard' : 'un rappel'} pour la facture ${f.numero} à la direction de l'établissement ?`,
      'Envoyer', 'fa-paper-plane')) return;
    this.occupe.set(true);
    try {
      const r = await firstValueFrom(this.http.post<Relance>(`/web-api/plateforme/factures/${f.id}/relancer`, {}));
      this.retour.ok(`Relance envoyée · ${r.envois} e-mail(s).`);
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async annuler(f: Facture) {
    const motif = await this.retour.demanderTexte('Annuler la facture', `La facture ${f.numero} (${f.montant} FCFA) ne sera plus due.`, 'Motif', 'Annuler la facture');
    if (motif === null) return;
    try {
      await firstValueFrom(this.http.post(`/web-api/plateforme/factures/${f.id}/annuler`, { motif }));
      this.retour.ok(`Facture ${f.numero} annulée.`);
      await this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
