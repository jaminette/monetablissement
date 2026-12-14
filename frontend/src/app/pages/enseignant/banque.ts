import { Component, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { BanqueEns, SalaireRecu, SoldeEns } from '../../core/modeles';
import { Retour } from '../../core/retour';

type Etat<T> = { charge: boolean; v?: T | null; erreur?: string | null };

/** Compte salaire de l'enseignant : ouverture, solde, salaires reçus et versement du salaire en attente. */
@Component({
  selector: 'mt-banque-enseignant',
  imports: [DatePipe, DecimalPipe, FormsModule],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Mon compte salaire</span></div></div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (v.salaireEnAttente; as s) {
      <section class="mt-alert ok d-flex align-items-center gap-3 flex-wrap">
        <i class="fas fa-sack-dollar"></i>
        <div class="flex-grow-1">Salaire du mois en attente : <b>{{ s.montant | number: '1.0-0' }} {{ s.devise }}</b>.
          @if (!v.compte) { Ouvrez d'abord votre compte salaire pour le recevoir. }
          @else if (!v.compteEtablissement) { Le compte de l'établissement n'est pas encore configuré. }</div>
        <button type="button" class="mt-btn" [disabled]="!v.compte || !v.compteEtablissement || envoi()" (click)="recevoir()">
          @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-download"></i> }Recevoir mon salaire</button>
      </section>
    }

    @if (v.compte) {
      <div class="mt-acc-grille">
        <section class="mt-card mt-acc-col">
          <div class="mt-card-h"><h2>Mon compte</h2></div>
          <div class="mt-card-b">
            @if (solde(); as s) {
              @if (s.charge) { <p class="mt-muted mb-0"><i class="fas fa-circle-notch fa-spin"></i> Interrogation de la banque…</p> }
              @else if (s.v; as b) {
                <div class="mt-t2">Solde disponible</div>
                <div style="font-size:30px;font-weight:700" class="mt-num">{{ b.solde == null ? '—' : (b.solde | number: '1.0-0') }} {{ b.devise ?? 'XOF' }}</div>
                <div class="mt-t2 mt-2">Compte n° <b class="mt-num">{{ b.numero }}</b>{{ b.maj ? ' · mis à jour le ' + (b.maj | date: 'd MMM à HH:mm') : '' }}</div>
              } @else {
                <p class="mb-1">Compte n° <b class="mt-num">{{ v.compte }}</b></p>
                <p class="mt-muted mb-0">{{ s.erreur }}</p>
              }
            }
          </div>
        </section>
        <section class="mt-card mt-acc-col" style="min-width:0">
          <div class="mt-card-h"><h2>Salaires reçus</h2></div>
          @if (salaires(); as s) {
            @if (s.charge) { <div class="mt-card-b mt-muted"><i class="fas fa-circle-notch fa-spin"></i> Chargement…</div> }
            @else if (s.erreur) { <div class="mt-empty" style="padding:24px"><p class="mb-0">{{ s.erreur }}</p></div> }
            @else {
              <div class="mt-scroll"><table class="mt-table">
                <thead><tr><th>Date</th><th>Libellé</th><th>Statut</th><th class="text-end">Montant</th></tr></thead>
                <tbody>
                  @for (t of s.v ?? []; track $index) {
                    <tr><td>{{ t.date ? (t.date | date: 'dd/MM/yyyy') : '—' }}</td><td>{{ t.libelle }}</td>
                      <td>@if (t.statut) { <span class="mt-pill" [class.ok]="t.statut === 'SUCCESS' || t.statut === 'COMPLETED'">{{ t.statut }}</span> }</td>
                      <td class="text-end mt-num">{{ t.montant == null ? '—' : (t.montant | number: '1.0-0') }} {{ t.devise }}</td></tr>
                  }
                </tbody>
              </table></div>
              @if (!s.v?.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun salaire reçu pour l'instant.</p></div> }
            }
          }
        </section>
      </div>
    } @else {
      <form class="mt-card" style="max-width:760px" #f="ngForm" (ngSubmit)="ouvrir(f)">
        <div class="mt-card-h"><h2>Ouvrir mon compte salaire</h2></div>
        <div class="mt-card-b">
          <p class="mt-muted">Votre salaire est versé sur un compte ouvert auprès de la banque partenaire de l'établissement. Vérifiez vos informations.</p>
          <div class="row g-3">
            <div class="col-sm-6 mt-field mb-0"><label for="bPrenom">Prénom</label><input class="form-control" id="bPrenom" name="prenom" required [(ngModel)]="o.prenom"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bNom">Nom</label><input class="form-control" id="bNom" name="nom" required [(ngModel)]="o.nom"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bEmail">E-mail</label><input class="form-control" type="email" id="bEmail" name="email" required email [(ngModel)]="o.email"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bTel">Téléphone</label><input class="form-control" id="bTel" name="telephone" required [(ngModel)]="o.telephone"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bMat">Matière enseignée</label><input class="form-control" id="bMat" name="matiere" required [(ngModel)]="o.matiere"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bType">Type de compte</label>
              <select class="form-select" id="bType" name="typeCompte" required [(ngModel)]="o.typeCompte">
                <option [ngValue]="null">Choisir…</option>
                @for (t of types(); track t.id) { <option [ngValue]="t.id">{{ t.nom }}</option> }
              </select></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bSal">Salaire mensuel (XOF)</label>
              <input class="form-control mt-num" type="number" min="0" step="1000" id="bSal" name="salaire" required [(ngModel)]="o.salaire"></div>
            <div class="col-sm-6 mt-field mb-0"><label for="bDep">Dépôt initial (XOF)</label>
              <input class="form-control mt-num" type="number" min="0" step="1000" id="bDep" name="depotInitial" [(ngModel)]="o.depotInitial"></div>
          </div>
        </div>
        <div class="mt-card-b d-flex justify-content-end" style="border-top:1px solid var(--mt-line)">
          <button class="mt-btn" type="submit" [disabled]="f.invalid || envoi()">
            @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-building-columns"></i> }Ouvrir le compte</button></div>
      </form>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class BanqueEnseignant {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<BanqueEns | null>(null);
  protected readonly solde = signal<Etat<SoldeEns>>({ charge: true });
  protected readonly salaires = signal<Etat<SalaireRecu[]>>({ charge: true });
  protected readonly types = signal<{ id: number; nom: string }[]>([]);
  protected readonly envoi = signal(false);
  protected o = { prenom: '', nom: '', email: '', telephone: '', matiere: '', salaire: null as number | null, depotInitial: 0, typeCompte: null as number | null };

  constructor() {
    this.http.get<BanqueEns>('/web-api/enseignant/banque').subscribe({ next: v => this.afficher(v), error: e => this.retour.erreur(e) });
  }

  private afficher(v: BanqueEns) {
    this.d.set(v);
    if (v.compte) {
      this.solde.set({ charge: true });
      this.salaires.set({ charge: true });
      this.http.get<SoldeEns>('/web-api/enseignant/banque/solde').subscribe({
        next: s => this.solde.set({ charge: false, v: s, erreur: null }),
        error: e => this.solde.set({ charge: false, v: null, erreur: e?.error?.message ?? 'Solde indisponible.' }),
      });
      this.http.get<SalaireRecu[]>('/web-api/enseignant/banque/salaires').subscribe({
        next: s => this.salaires.set({ charge: false, v: s, erreur: null }),
        error: e => this.salaires.set({ charge: false, v: null, erreur: e?.error?.message ?? 'Historique indisponible.' }),
      });
    } else {
      const f = v.fiche;
      this.o = { prenom: f.prenom ?? '', nom: f.nom ?? '', email: f.email ?? '', telephone: f.telephone ?? '', matiere: f.specialite ?? '',
        salaire: f.salaire, depotInitial: 0, typeCompte: null };
      if (!this.types().length) this.http.get<{ id: number; nom: string }[]>('/web-api/enseignant/banque/types-comptes').subscribe(t => this.types.set(t));
    }
  }

  protected async ouvrir(f: NgForm) {
    if (f.invalid) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ message: string; page: BanqueEns }>('/web-api/enseignant/banque/ouvrir', this.o));
      this.retour.ok(r.message);
      this.afficher(r.page);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async recevoir() {
    const s = this.d()?.salaireEnAttente;
    if (!s) return;
    const ok = await this.retour.confirmer('Recevoir mon salaire', `Le salaire du mois (${s.montant.toLocaleString('fr-FR')} ${s.devise}) sera viré du compte de l'établissement vers le vôtre.`, 'Recevoir', 'fa-download');
    if (!ok) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ message: string; page: BanqueEns }>('/web-api/enseignant/banque/recevoir-salaire', null));
      this.retour.ok(r.message);
      this.afficher(r.page);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
