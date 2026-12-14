import { Component, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe, montant } from '../../../core/montant';
import { FicheScolarite, Paiement, ServiceEleve } from '../../../core/modeles';

interface Saisie { montant: number | null; mode: string; reference: string; fraisId: number | null; payeur: string; }

/** Fiche de scolarité d'un élève : échéancier, encaissement avec reçu, remises et services, annulation. */
@Component({
  selector: 'mt-scolarite-eleve',
  imports: [DatePipe, FormsModule, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/scolarite">Scolarité</a><span class="sep">/</span>
    <span class="cur">{{ f() ? f()!.eleve.prenom + ' ' + f()!.eleve.nom : '…' }}</span></div>
  @if (f(); as d) {
    <div class="mt-actions" style="margin-left:auto">
      @if (d.situation.enRetard > 0) { <a class="mt-btn2" target="_blank" [href]="'/dirigeant/scolarite/relances/avis?eleve=' + d.eleve.id"><i class="fas fa-print"></i>Avis de relance</a> }
      <a class="mt-btn2" [href]="'/dirigeant/eleves/' + d.eleve.id + '/modifier'"><i class="fas fa-user"></i>Fiche élève</a>
    </div>
  }
</div></div>
<main class="mt-page">
  @if (f(); as d) {
    @if (recu(); as r) {
      <div class="mt-alert ok mb-3" role="status"><i class="fas fa-receipt"></i><span>Paiement enregistré : reçu {{ r.numero }}.</span>
        <a class="mt-btn sm ms-auto" target="_blank" [href]="'/dirigeant/scolarite/paiements/' + r.id + '/recu'"><i class="fas fa-print"></i>Imprimer le reçu</a></div>
    }
    <div class="mt-acc-grille">
      <div class="mt-acc-col" style="min-width:0">
        <section class="mt-card">
          <div class="mt-card-h"><div class="mt-who">
            <span class="mt-av" [class]="'c' + (d.eleve.id % 6 + 1)">@if (d.eleve.photo) { <img [src]="d.eleve.photo" alt=""> } @else { {{ d.eleve.prenom.charAt(0) }}{{ d.eleve.nom.charAt(0) }} }</span>
            <div><h2 class="m-0">{{ d.eleve.prenom }} {{ d.eleve.nom }}</h2>
              <span class="mt-t2">{{ d.eleve.classe || 'Sans classe' }}{{ d.eleve.matricule ? ' · Matricule ' + d.eleve.matricule : '' }} · {{ d.eleve.parent ? 'Parent : ' + d.eleve.parent : 'Aucun parent rattaché' }}</span></div></div></div>
          <div class="mt-card-b">
            <div class="mt-solde">
              <div><span>Total dû</span><b>{{ d.situation.du | montant: d.devise }}</b></div>
              <div><span>Réglé</span><b>{{ d.situation.paye | montant: d.devise }}</b></div>
              <div [class.retard]="d.situation.enRetard > 0"><span>{{ d.situation.enRetard > 0 ? 'Reste (dont ' + (d.situation.enRetard | montant: d.devise) + ' échus)' : 'Reste à payer' }}</span>
                <b>{{ d.situation.reste | montant: d.devise }}</b></div>
            </div>
            @if (d.situation.avance > 0) { <p class="mt-t2 mt-2 mb-0">Avance à valoir : {{ d.situation.avance | montant: d.devise }}</p> }
          </div>
        </section>

        <section class="mt-card">
          <div class="mt-card-h"><h2>Échéancier</h2></div>
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Frais</th><th>Échéance</th><th>Date limite</th><th class="r">Dû</th><th class="r">Réglé</th><th class="r">Reste</th><th>État</th></tr></thead>
            <tbody>@for (e of d.situation.echeances; track $index) {
              <tr><td class="mt-t1">{{ e.frais }}</td><td>{{ e.tranche }}</td><td>{{ e.dateLimite | date: 'dd/MM/yyyy' }}</td>
                <td class="r mt-num">{{ e.du | montant }}</td><td class="r mt-num">{{ e.paye | montant }}</td><td class="r mt-num mt-t1">{{ e.reste | montant }}</td>
                <td><span class="mt-pill" [class.ok]="e.reste === 0" [class.late]="e.enRetard" [class.warn]="e.reste > 0 && !e.enRetard && e.paye > 0">{{ e.statut }}</span></td></tr>
            }</tbody>
          </table>
          @if (!d.situation.echeances.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun frais ne concerne cet élève pour l'instant.</p></div> }</div>
        </section>

        <section class="mt-card">
          <div class="mt-card-h"><h2>Paiements</h2></div>
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Reçu</th><th>Date</th><th>Objet</th><th>Mode</th><th class="r">Montant</th><th class="etat">État</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
            <tbody>@for (p of d.paiements; track p.id) {
              <tr [class.annule]="p.annule">
                <td class="mt-num">{{ p.numero }}</td><td>{{ p.date | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td>{{ p.objet || 'Réparti sur les échéances' }}</td><td>{{ p.modeLibelle }}{{ p.reference ? ' · ' + p.reference : '' }}</td>
                <td class="r mt-num mt-t1">{{ p.montant | montant }}</td>
                <td class="etat">@if (p.annule) { <span class="mt-pill late" [title]="p.motifAnnulation || ''">Annulé</span> } @else { <span class="mt-pill ok">Valide</span> }</td>
                <td class="act" style="white-space:nowrap">
                  <a class="mt-ib" target="_blank" [href]="'/dirigeant/scolarite/paiements/' + p.id + '/recu'" title="Reçu" aria-label="Reçu"><i class="fas fa-receipt"></i></a>
                  @if (!p.annule) { <button type="button" class="mt-ib danger" title="Annuler ce paiement" aria-label="Annuler ce paiement" (click)="annuler(p)"><i class="fas fa-ban"></i></button> }
                </td>
              </tr>
            }</tbody>
          </table>
          @if (!d.paiements.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun paiement cette année.</p></div> }</div>
        </section>
      </div>

      <aside class="mt-acc-col">
        <form class="mt-card" #fe="ngForm" (ngSubmit)="encaisser()">
          <div class="mt-card-h"><h2>Encaisser un paiement</h2></div>
          <div class="mt-card-b">
            <div class="mt-field"><label for="montant">Montant ({{ d.devise }})</label>
              <input class="form-control mt-num" id="montant" name="montant" type="number" min="1" step="1" required [(ngModel)]="s.montant"
                     [placeholder]="suggestion(d) ?? ''">
              @if (suggestion(d); as m) { <button type="button" class="btn btn-link btn-sm p-0 mt-1" (click)="s.montant = m">{{ d.situation.enRetard > 0 ? 'Montant échu' : 'Prochaine échéance' }} : {{ m | montant: d.devise }}</button> }</div>
            <div class="mt-field"><label for="mode">Mode</label>
              <select class="form-select" id="mode" name="mode" [(ngModel)]="s.mode">@for (m of d.modes; track m.code) { <option [value]="m.code">{{ m.libelle }}</option> }</select></div>
            <div class="mt-field"><label for="ref">Référence @if (s.mode === 'ESPECES') { <span class="mt-t2">(facultative)</span> } @else { <span class="text-danger">*</span> }</label>
              <input class="form-control" id="ref" name="reference" maxlength="80" placeholder="N° de transaction, de chèque…" [required]="s.mode !== 'ESPECES'" [(ngModel)]="s.reference"></div>
            <div class="mt-field"><label for="objet">Imputer sur</label>
              <select class="form-select" id="objet" name="fraisId" [(ngModel)]="s.fraisId"><option [ngValue]="null">Les échéances les plus anciennes</option>
                @for (x of d.services; track x.fraisId) { <option [ngValue]="x.fraisId">{{ x.libelle }}</option> }</select></div>
            <div class="mt-field"><label for="payeur">Versé par</label>
              <input class="form-control" id="payeur" name="payeur" maxlength="120" [(ngModel)]="s.payeur"></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="fe.invalid || envoi()"><i class="fas fa-check"></i>Enregistrer et éditer le reçu</button>
          </div>
        </form>

        @if (d.services.length) {
          <section class="mt-card">
            <div class="mt-card-h"><h2>Remises et services</h2></div>
            <div class="mt-card-b">
              @for (x of d.services; track x.fraisId) {
                <form class="mb-3 pb-3" style="border-bottom:1px solid var(--mt-line)" (ngSubmit)="ajuster(x)">
                  <div class="d-flex justify-content-between"><b>{{ x.libelle }}</b><span class="mt-t2 mt-num">{{ x.montant | montant: d.devise }}</span></div>
                  @if (!x.obligatoire) {
                    <div class="form-check mt-1"><input class="form-check-input" type="checkbox" [id]="'s' + x.fraisId" [name]="'s' + x.fraisId" [(ngModel)]="x.souscrit">
                      <label class="form-check-label" [for]="'s' + x.fraisId">Abonné à ce service</label></div>
                  }
                  <div class="d-flex gap-2 mt-2">
                    <input class="form-control form-control-sm mt-num" type="number" min="0" [max]="x.montant" [name]="'r' + x.fraisId" placeholder="Remise" [(ngModel)]="x.remise" [attr.aria-label]="'Remise sur ' + x.libelle">
                    <input class="form-control form-control-sm" [name]="'m' + x.fraisId" maxlength="120" placeholder="Motif (bourse…)" [(ngModel)]="x.motif" aria-label="Motif">
                    <button class="mt-btn2 sm" type="submit">OK</button>
                  </div>
                </form>
              }
            </div>
          </section>
        }

        @if (d.relances.length) {
          <section class="mt-card">
            <div class="mt-card-h"><h2>Relances</h2></div>
            <ul class="list-unstyled m-0" style="padding:8px 20px 16px">
              @for (r of d.relances; track $index) { <li class="py-1 mt-t2">{{ r.date | date: 'dd/MM/yyyy' }} · {{ r.canal }} · {{ r.montant | montant: d.devise }}</li> }
            </ul>
          </section>
        }
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class ScolariteEleve {
  readonly id = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly f = signal<FicheScolarite | null>(null);
  protected readonly recu = signal<Paiement | null>(null);
  protected readonly envoi = signal(false);
  protected s: Saisie = { montant: null, mode: 'ESPECES', reference: '', fraisId: null, payeur: '' };

  ngOnInit() { this.charger(true); }

  private charger(initial = false) {
    this.http.get<FicheScolarite>(`/web-api/direction/scolarite/eleves/${this.id()}`).subscribe({
      next: d => { d.services.forEach(x => { if (!x.remise) (x as { remise: number | null }).remise = null; }); this.f.set(d); if (initial) this.s.payeur = d.payeurDefaut; },
      error: e => { this.retour.erreur(e); this.router.navigate(['/direction/scolarite']); },
    });
  }

  protected suggestion(d: FicheScolarite): number | null {
    return d.situation.enRetard > 0 ? d.situation.enRetard : d.situation.prochaineReste > 0 ? d.situation.prochaineReste : null;
  }

  protected async encaisser() {
    this.envoi.set(true);
    try {
      const p = await firstValueFrom(this.http.post<Paiement>(`/web-api/direction/scolarite/eleves/${this.id()}/encaisser`, this.s));
      this.recu.set(p);
      this.s = { ...this.s, montant: null, reference: '' };
      this.charger();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async ajuster(x: ServiceEleve) {
    try {
      await firstValueFrom(this.http.put(`/web-api/direction/scolarite/eleves/${this.id()}/ajustements/${x.fraisId}`,
        { remise: x.remise || 0, motif: x.motif, souscrit: x.souscrit }));
      this.retour.ok(`${x.libelle} : situation mise à jour.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }

  protected async annuler(p: Paiement) {
    const motif = await this.retour.demanderTexte('Annuler le paiement',
      `Le reçu ${p.numero} (${montant(p.montant, this.f()?.devise)}) restera visible, barré, dans l'historique et le journal de caisse.`,
      'Motif de l\'annulation', 'Annuler le paiement');
    if (!motif) return;
    try {
      await firstValueFrom(this.http.post(`/web-api/direction/scolarite/paiements/${p.id}/annuler`, { motif }));
      this.retour.ok(`Le paiement ${p.numero} a été annulé.`);
      if (this.recu()?.id === p.id) this.recu.set(null);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
