import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { PaiementFacture } from './paiement-facture';
import { Facture, Relance, StatutFacture, depuis, jour, pastilleFacture } from './modeles';

type Filtre = '' | 'IMPAYEES' | StatutFacture;

/** Factures de la plateforme, tous établissements : suivi des encaissements et des retards. */
@Component({
  selector: 'mt-plateforme-factures',
  imports: [FormsModule, RouterLink, MontantPipe, PaiementFacture],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Factures</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher une facture</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : numéro, établissement…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
  <div class="mt-actions ms-auto">
    @if (nombre('EN_RETARD')) {
      <button type="button" class="mt-btn2" [disabled]="occupe()" (click)="relancerRetards()"><i class="fas fa-paper-plane"></i>Relancer les retards</button>
    }
    <a class="mt-btn2" href="/web-api/plateforme/factures/export.csv"><i class="fas fa-file-csv"></i>Exporter</a>
  </div>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    <section class="mt-acc-kpis" aria-label="Totaux">
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Reste à encaisser</div><div class="v">{{ total('reste') | montant: 'FCFA' }}</div>
        <div class="a">{{ nombre('IMPAYEES') }} facture(s) ouverte(s)</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">En retard</div><div class="v">{{ retard() | montant: 'FCFA' }}</div>
        <div class="a">{{ nombre('EN_RETARD') }} facture(s)</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Encaissé</div><div class="v">{{ total('paye') | montant: 'FCFA' }}</div>
        <div class="a">Toutes factures</div></div></div>
    </section>
    <div class="mt-head"><div class="mt-seg" role="group" aria-label="Filtrer par état">
      @for (o of options; track o.v) {
        <button type="button" [class.on]="filtre() === o.v" (click)="filtre.set(o.v)" [attr.aria-pressed]="filtre() === o.v">{{ o.l }} <b>{{ nombre(o.v) }}</b></button>
      }
    </div></div>
    <section class="mt-card">
      @if (visibles().length) {
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Numéro</th><th>Établissement</th><th>Période</th><th class="mt-num">Montant</th><th class="mt-num">Reste</th>
            <th>Échéance</th><th>État</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
          <tbody>
            @for (f of visibles(); track f.id) {
              <tr>
                <td class="mt-t1">{{ f.numero }}</td>
                <td><a [routerLink]="['/plateforme/etablissements', f.etablissementId]">{{ f.etablissement }}</a></td>
                <td>{{ jour(f.periodeDebut) }} – {{ jour(f.periodeFin) }}</td>
                <td class="mt-num">{{ f.montant | montant: 'FCFA' }}</td>
                <td class="mt-num">{{ f.reste ? (f.reste | montant: 'FCFA') : '—' }}</td>
                <td>{{ jour(f.echeance) }}</td>
                <td><span class="mt-pill {{ pastille(f.statut) }}" [title]="f.motifAnnulation ?? ''">{{ f.statutLibelle }}{{ f.joursRetard ? ' · ' + f.joursRetard + ' j' : '' }}</span>
                  @if (f.relanceeLe && f.reste) { <div class="mt-t2"><i class="fas fa-paper-plane"></i> Relancée {{ depuis(f.relanceeLe) }}</div> }</td>
                <td class="act"><a class="mt-ib" [href]="'/web-api/plateforme/factures/' + f.id + '/pdf'" target="_blank" rel="noopener" title="Facture PDF" aria-label="Facture PDF"><i class="fas fa-file-pdf"></i></a>
                  @if (f.reste) {
                  <button type="button" class="mt-ib" title="Enregistrer un paiement" aria-label="Enregistrer un paiement" (click)="aPayer.set(f)"><i class="fas fa-money-bill-wave"></i></button>
                  <button type="button" class="mt-ib" [disabled]="occupe()" [title]="f.statut === 'EN_RETARD' ? 'Envoyer un avis de retard' : 'Envoyer un rappel'" aria-label="Relancer par e-mail" (click)="relancer(f)"><i class="fas fa-paper-plane"></i></button> }</td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-file-invoice-dollar"></i></div><h3>Aucune facture</h3>
          <p>Les factures sont émises automatiquement pour les établissements abonnés, une semaine avant chaque période.</p></div>
      }
    </section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
@if (aPayer(); as f) {
  <mt-paiement-facture [facture]="f" (ferme)="aPayer.set(null)" (enregistre)="aPayer.set(null); charger()" />
}`,
})
export class FacturesPlateforme {
  /** Filtre initial (paramètre « statut » de l'adresse). */
  readonly statut = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly liste = signal<Facture[] | null>(null);
  protected readonly q = signal('');
  protected readonly filtre = signal<Filtre>('');
  protected readonly aPayer = signal<Facture | null>(null);
  protected readonly jour = jour;
  protected readonly depuis = depuis;
  protected readonly occupe = signal(false);
  protected readonly pastille = pastilleFacture;
  protected readonly options: { v: Filtre; l: string }[] = [
    { v: '', l: 'Toutes' }, { v: 'IMPAYEES', l: 'À encaisser' }, { v: 'EN_RETARD', l: 'En retard' }, { v: 'PAYEE', l: 'Payées' }, { v: 'ANNULEE', l: 'Annulées' }];
  protected readonly retard = computed(() => (this.liste() ?? []).filter(f => f.statut === 'EN_RETARD').reduce((s, f) => s + f.reste, 0));
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.liste() ?? []).filter(f => this.garde(f, this.filtre())
      && (!t || [f.numero, f.etablissement, f.libelle].some(x => x?.toLowerCase().includes(t))));
  });

  ngOnInit() {
    const s = this.statut();
    if (s && this.options.some(o => o.v === s)) this.filtre.set(s as Filtre);
    this.charger();
  }

  protected async charger() {
    try { this.liste.set(await firstValueFrom(this.http.get<Facture[]>('/web-api/plateforme/factures'))); }
    catch (err) { this.liste.set([]); this.retour.erreur(err); }
  }

  protected async relancer(f: Facture) {
    const retard = f.statut === 'EN_RETARD';
    if (!await this.retour.confirmer(retard ? 'Avis de retard' : 'Rappel de facture',
      `Envoyer par e-mail ${retard ? 'un avis de retard' : 'un rappel'} pour la facture ${f.numero} à la direction de ${f.etablissement} ?`,
      'Envoyer', 'fa-paper-plane')) return;
    await this.envoyer(`/web-api/plateforme/factures/${f.id}/relancer`);
  }

  protected async relancerRetards() {
    const n = this.nombre('EN_RETARD');
    if (!await this.retour.confirmer('Relancer les retards',
      `Envoyer un avis de retard pour les ${n} facture(s) en retard, à la direction de chaque établissement concerné ?`, 'Envoyer', 'fa-paper-plane')) return;
    await this.envoyer('/web-api/plateforme/factures/relancer-retards');
  }

  private async envoyer(url: string) {
    this.occupe.set(true);
    try {
      const r = await firstValueFrom(this.http.post<Relance>(url, {}));
      if (r.envois) this.retour.ok(`${r.factures} facture(s) relancée(s) · ${r.envois} e-mail(s) envoyé(s).`);
      else this.retour.erreur({ error: { message: 'Aucun e-mail n\'est parti : vérifiez les adresses des établissements.' } });
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected nombre(f: Filtre) {
    return (this.liste() ?? []).filter(x => this.garde(x, f)).length;
  }

  protected total(champ: 'reste' | 'paye') {
    return (this.liste() ?? []).filter(f => f.statut !== 'ANNULEE').reduce((s, f) => s + f[champ], 0);
  }

  private garde(f: Facture, filtre: Filtre) {
    return filtre === '' || (filtre === 'IMPAYEES' ? f.reste > 0 : f.statut === filtre);
  }
}
