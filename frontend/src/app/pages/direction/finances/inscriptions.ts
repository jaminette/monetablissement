import { Component, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { AlerteInscription, Inscriptions as Donnees } from '../../../core/modeles';

type Onglet = 'aValider' | 'confirmees' | 'rejetees';

/** Paiements des frais d'inscription faits en ligne par les parents : vérifier puis confirmer (le reçu est créé) ou rejeter. */
@Component({
  selector: 'mt-inscriptions',
  imports: [DatePipe, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Inscriptions</span></div>
  @if (d(); as v) {
    <div class="mt-seg" role="group" aria-label="Statut des paiements">
      <button type="button" [class.on]="onglet() === 'aValider'" [attr.aria-pressed]="onglet() === 'aValider'" (click)="choisir('aValider')">À valider <b>{{ v.aValider.length }}</b></button>
      <button type="button" [class.on]="onglet() === 'confirmees'" [attr.aria-pressed]="onglet() === 'confirmees'" (click)="choisir('confirmees')">Confirmées <b>{{ v.confirmees.length }}</b></button>
      <button type="button" [class.on]="onglet() === 'rejetees'" [attr.aria-pressed]="onglet() === 'rejetees'" (click)="choisir('rejetees')">Rejetées <b>{{ v.rejetees.length }}</b></button>
    </div>
  }
  <div class="mt-actions" style="margin-left:auto"><a href="/dirigeant/banque" class="mt-btn2"><i class="fas fa-building-columns"></i>Comptes bancaires</a></div>
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-grid">
      <section class="mt-card">
        <div class="mt-card-h"><div>
          <h2>@switch (onglet()) {
            @case ('confirmees') { <i class="fas fa-circle-check"></i>Paiements confirmés }
            @case ('rejetees') { <i class="fas fa-circle-xmark"></i>Paiements rejetés }
            @default { <i class="fas fa-hourglass-half"></i>Paiements à valider } }</h2>
          @if (onglet() === 'aValider') { <p class="ds">Frais d'inscription payés par les parents depuis leur espace : vérifiez la transaction sur le relevé bancaire, puis confirmez. La confirmation crée le reçu dans la caisse.</p> }
        </div></div>
        @if (liste().length) {
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Paiement</th><th>Élève</th><th class="r">Montant</th><th>Transaction</th><th>{{ onglet() === 'aValider' ? 'Reçu le' : 'Traité le' }}</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
            <tbody>@for (a of liste(); track a.id) {
              <tr>
                <td><div class="mt-t1">{{ a.message || "Paiement d'inscription" }}</div><div class="mt-t2">Réf. #{{ a.id }}</div></td>
                <td>@if (a.eleve) { <div class="mt-t1">{{ a.eleve }}</div><div class="mt-t2">{{ a.classe || 'Sans classe' }}</div> } @else { <span class="mt-t2">—</span> }</td>
                <td class="r mt-num"><b>{{ a.montant | montant }}</b> <span class="mt-muted">{{ a.devise }}</span></td>
                <td class="mt-num"><code style="font-size:12px">{{ a.transaction || '—' }}</code></td>
                <td class="mt-num">{{ (onglet() === 'aValider' ? a.creeLe : (a.traiteLe || a.creeLe)) | date: 'dd/MM/yyyy HH:mm' }}</td>
                <td class="act" style="white-space:nowrap">
                  @switch (onglet()) {
                    @case ('aValider') {
                      <button type="button" class="mt-btn ok sm" [disabled]="envoi()" (click)="traiter(a, 'confirmer')"><i class="fas fa-check"></i>Confirmer</button>
                      <button type="button" class="mt-btn2 danger sm" [disabled]="envoi()" (click)="traiter(a, 'rejeter')">Rejeter</button>
                    }
                    @case ('confirmees') { <span class="mt-pill ok">Confirmée</span> }
                    @default { <span class="mt-pill late">Rejetée</span> }
                  }
                </td>
              </tr>
            }</tbody>
          </table></div>
        } @else {
          <div class="mt-empty"><div class="ic"><i class="fas fa-inbox"></i></div>
            <h3>{{ onglet() === 'aValider' ? 'Rien à valider' : 'Aucun paiement' }}</h3>
            @if (onglet() === 'aValider') { <p>Les paiements d'inscription des parents apparaîtront ici.</p> }</div>
        }
      </section>

      <aside class="mt-card">
        <div class="mt-card-h"><div><h2><i class="fas fa-user-check"></i>Inscriptions payées</h2><p class="ds">{{ v.payes.length }} élève(s)</p></div></div>
        @if (v.payes.length) {
          <ul class="mt-list">@for (e of v.payes; track e.id) {
            <li><span class="mt-av sm" [class]="'c' + (e.id % 6 + 1)">@if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ e.prenom.charAt(0) }}{{ e.nom.charAt(0) }} }</span>
              <div class="grow"><div class="mt-t1">{{ e.prenom }} {{ e.nom }}</div><div class="mt-t2">{{ e.classe || 'Sans classe' }}</div></div></li>
          }</ul>
        } @else { <div class="mt-empty" style="padding:28px 16px"><p class="mb-0">Aucune inscription confirmée pour l'instant.</p></div> }
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Inscriptions {
  readonly statut = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly onglet = signal<Onglet>('aValider');
  protected readonly envoi = signal(false);
  protected readonly liste = computed<AlerteInscription[]>(() => this.d()?.[this.onglet()] ?? []);

  ngOnInit() {
    const s = this.statut();
    if (s === 'confirmees' || s === 'rejetees') this.onglet.set(s);
    this.charger();
  }

  protected choisir(o: Onglet) {
    this.onglet.set(o);
    this.router.navigate([], { queryParams: { statut: o === 'aValider' ? null : o }, replaceUrl: true });
  }

  private charger() {
    this.http.get<Donnees>('/web-api/direction/inscriptions').subscribe({
      next: d => this.d.set(d),
      error: e => { this.retour.erreur(e); this.d.set({ aValider: [], confirmees: [], rejetees: [], payes: [] }); },
    });
  }

  protected async traiter(a: AlerteInscription, action: 'confirmer' | 'rejeter') {
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.post(`/web-api/direction/inscriptions/${a.id}/${action}`, {}));
      this.retour.ok(action === 'confirmer' ? `Paiement #${a.id} confirmé : le reçu est dans la caisse.` : `Paiement #${a.id} rejeté.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
