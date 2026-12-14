import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { PageBanque, ResultatPaie, SoldeBanque, TransactionBanque } from '../../../core/modeles';

type Fenetre = 'paie' | 'bourse' | 'virement' | 'compte' | 'associer';

/** Champs saisis dans les fenêtres (chaque action n'en utilise qu'une partie). */
interface SaisieBanque {
  etablissementId?: string; mois?: string; eleveId?: string; type?: string; compteDebite?: string; compteCredite?: string; montant?: number | null;
  libelle?: string; nomEtablissement?: string; directeur?: string; email?: string; contact?: string; adresse?: string; typeCompte?: number | null;
  banque?: string | null; depotInitial?: number | null; compteId?: string;
}

const MOIS = ['Janvier', 'Février', 'Mars', 'Avril', 'Mai', 'Juin', 'Juillet', 'Août', 'Septembre', 'Octobre', 'Novembre', 'Décembre'];

function ilYa30Jours() {
  const d = new Date();
  d.setDate(d.getDate() - 30);
  return d.toISOString().slice(0, 10);
}

/** Banque partenaire : compte de l'établissement, solde, relevé, paie des enseignants, bourses, virements. */
@Component({
  selector: 'mt-banque',
  imports: [DatePipe, FormsModule, RouterLink, MontantPipe],
  host: { '(document:keydown.escape)': 'fermer()' },
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Banque</span></div>
  <div class="mt-actions ms-auto">
    <button type="button" class="mt-btn" (click)="ouvrir('paie')"><i class="fas fa-money-check-dollar"></i>Lancer la paie</button>
    <button type="button" class="mt-btn2" (click)="ouvrir('bourse')"><i class="fas fa-graduation-cap"></i>Verser une bourse</button>
    <button type="button" class="mt-btn2" (click)="ouvrir('virement')"><i class="fas fa-right-left"></i>Virement</button>
    <div class="dropdown">
      <button type="button" class="mt-btn2" aria-label="Autres actions" [attr.aria-expanded]="menu()" (click)="menu.set(!menu())"><i class="fas fa-ellipsis"></i></button>
      @if (menu()) {
        <ul class="dropdown-menu dropdown-menu-end show" style="right:0;left:auto">
          <li><button type="button" class="dropdown-item" (click)="ouvrir('compte')"><i class="fas fa-building-columns me-2"></i>Ouvrir le compte de l'établissement</button></li>
          <li><button type="button" class="dropdown-item" (click)="ouvrir('associer')"><i class="fas fa-link me-2"></i>Associer un compte existant</button></li>
          <li><a class="dropdown-item" routerLink="/direction/inscriptions"><i class="fas fa-file-signature me-2"></i>Paiements d'inscription</a></li>
        </ul>
      }
    </div>
  </div>
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <section class="mt-card mb-3">
      <div class="mt-card-b d-flex flex-wrap align-items-center gap-4">
        <span class="mt-ico" style="--c:var(--mt-pri);width:52px;height:52px;font-size:20px;border-radius:14px"><i class="fas fa-building-columns"></i></span>
        <div style="min-width:220px">
          <div class="mt-k">Compte de l'établissement</div>
          <div class="mt-t1 mt-num" style="font-size:15px">{{ v.compteId || 'Aucun compte associé' }}</div>
          @if (v.etablissementId) { <div class="mt-t2">Établissement {{ v.etablissementId }}</div> }
        </div>
        <div style="min-width:200px">
          <div class="mt-k">Solde disponible</div>
          @if (solde(); as s) {
            <div class="mt-num" style="font-size:26px;font-weight:800;color:var(--mt-ink)">{{ s.solde | montant }} <small style="font-size:13px;color:var(--mt-faint)">{{ s.devise }}</small></div>
            @if (s.majLe) { <div class="mt-t2">Mis à jour le {{ s.majLe | date: "dd/MM/yyyy 'à' HH:mm" }}</div> }
          } @else { <div class="mt-t2">Non consulté</div> }
        </div>
        <div class="mt-actions ms-auto">
          @if (v.compteId) {
            <button type="button" class="mt-btn2" [disabled]="charge()" (click)="consulterSolde(v.compteId)"><i class="fas fa-rotate"></i>Consulter le solde</button>
            <button type="button" class="mt-btn2" [disabled]="charge()" (click)="releve()"><i class="fas fa-list"></i>Relevé</button>
          } @else {
            <button type="button" class="mt-btn" (click)="ouvrir('associer')"><i class="fas fa-link"></i>Associer un compte</button>
          }
        </div>
      </div>
    </section>

    @if (paieFaite(); as r) {
      <section class="mt-card mb-3">
        <div class="mt-card-h"><div><h2><i class="fas fa-money-check-dollar"></i>Paie de {{ r.mois }}</h2>
          @if (r.execution) { <p class="ds">Exécutée le {{ r.execution | date: "dd/MM/yyyy 'à' HH:mm" }}</p> }</div>
          <div class="mt-actions"><span class="mt-pill ok"><i class="fas fa-check"></i>Terminée</span></div></div>
        <div class="mt-card-b">
          <div class="mt-def mb-3">
            <div><div class="l">Établissement</div><div class="v">{{ r.etablissement }}</div></div>
            <div><div class="l">Enseignants payés</div><div class="v mt-num">{{ r.enseignantsPayes }}</div></div>
            <div><div class="l">Montant total</div><div class="v mt-num">{{ r.total | montant }} XOF</div></div>
            <div><div class="l">Nouveau solde</div><div class="v mt-num">{{ r.nouveauSolde | montant }} XOF</div></div>
          </div>
          @if (r.paiements.length) {
            <div class="mt-scroll"><table class="mt-table">
              <thead><tr><th>Enseignant</th><th>Compte</th><th class="r">Salaire</th><th class="r">Prime</th><th class="r">Versé</th></tr></thead>
              <tbody>@for (p of r.paiements; track p.enseignantId) {
                <tr><td><div class="mt-t1">{{ p.enseignant }}</div><div class="mt-t2">{{ p.enseignantId }}</div></td><td class="mt-num">{{ p.compte }}</td>
                  <td class="r mt-num">{{ p.salaire | montant }}</td><td class="r mt-num">{{ p.prime | montant }}</td><td class="r mt-num"><b>{{ p.verse | montant }}</b></td></tr>
              }</tbody></table></div>
          }
        </div>
      </section>
    }

    <div class="mt-grid">
      <section class="mt-card">
        <div class="mt-card-h"><div><h2><i class="fas fa-list"></i>Transactions</h2>
          @if (transactions() === null) { <p class="ds">Choisissez une période puis cliquez sur « Afficher ».</p> }</div></div>
        <div class="mt-card-b" style="border-bottom:1px solid var(--mt-line)">
          <form class="d-flex flex-wrap gap-2 align-items-end" (ngSubmit)="releve()">
            <div class="mt-field" style="flex:1 1 200px"><label for="txCompte">Compte</label><input class="form-control mt-num" id="txCompte" name="compte" required [(ngModel)]="tx.compte"></div>
            <div class="mt-field"><label for="txDebut">Du</label><input type="date" class="form-control" id="txDebut" name="du" [(ngModel)]="tx.du"></div>
            <div class="mt-field"><label for="txFin">Au</label><input type="date" class="form-control" id="txFin" name="au" [(ngModel)]="tx.au"></div>
            <div class="mt-field"><label for="txType">Type</label>
              <select class="form-select" id="txType" name="type" [(ngModel)]="tx.type"><option value="">Tous</option><option value="VIREMENT">Virements</option>
                <option value="DEPOT">Dépôts</option><option value="RETRAIT">Retraits</option></select></div>
            <button type="submit" class="mt-btn2" [disabled]="!tx.compte || charge()"><i class="fas fa-filter"></i>Afficher</button>
          </form>
        </div>
        @if (transactions(); as l) {
          @if (l.length) {
            <div class="mt-scroll"><table class="mt-table">
              <thead><tr><th>Date</th><th>Libellé</th><th>Type</th><th class="r">Montant</th></tr></thead>
              <tbody>@for (t of l; track t.id) {
                <tr><td class="mt-num">{{ t.date ? (t.date | date: 'dd/MM/yyyy HH:mm') : '—' }}</td>
                  <td><div class="mt-t1">{{ t.libelle || 'Transaction' }}</div><div class="mt-t2 mt-num">{{ t.id }}</div></td>
                  <td><span class="mt-pill" [class.ok]="t.type === 'DEPOT'" [class.late]="t.type === 'RETRAIT'" [class.info]="t.type !== 'DEPOT' && t.type !== 'RETRAIT'">{{ typeTx(t.type) }}</span></td>
                  <td class="r mt-num"><b>{{ t.montant !== null ? (t.montant | montant) : '—' }}</b> <span class="mt-muted">{{ t.devise }}</span></td></tr>
              }</tbody></table></div>
          } @else { <div class="mt-empty" style="padding:28px 16px"><p class="mb-0">Aucune transaction sur cette période.</p></div> }
        }
      </section>
      <aside class="mt-card">
        <div class="mt-card-h"><h2><i class="fas fa-landmark"></i>Banques partenaires</h2></div>
        @if (v.banques.length) {
          <ul class="mt-list">@for (b of v.banques; track b.id) {
            <li><span class="mt-ico" style="--c:var(--mt-pri)"><i class="fas fa-landmark"></i></span>
              <div class="grow"><div class="mt-t1">{{ b.nom }}</div><div class="mt-t2 mt-num">{{ b.bic ? 'BIC ' + b.bic : '' }}{{ b.swift ? ' · SWIFT ' + b.swift : '' }}</div></div>
              @if (b.pays) { <span class="mt-pill">{{ b.pays }}</span> }</li>
          }</ul>
        } @else { <div class="mt-empty" style="padding:24px 16px"><p class="mb-0">Liste indisponible : l'API bancaire ne répond pas.</p></div> }
      </aside>
    </div>

    @if (fenetre(); as w) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tFenetre" (click)="fermer()">
        <div class="modal-dialog modal-dialog-centered" [class.modal-lg]="w === 'compte'" (click)="$event.stopPropagation()">
          <form class="modal-content" #fw="ngForm" (ngSubmit)="valider(w)">
            <div class="modal-header"><h2 class="modal-title" id="tFenetre">{{ titres[w] }}</h2>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="fermer()"></button></div>
            <div class="modal-body mt-stack" style="gap:14px">
              @switch (w) {
                @case ('paie') {
                  <p class="mt-muted mb-0">Verse le salaire du mois à tous les enseignants ayant un compte actif, depuis le compte de l'établissement.</p>
                  <div class="mt-field"><label for="pEtab">Établissement <span class="req">*</span></label>
                    <input class="form-control mt-num" id="pEtab" name="etab" required placeholder="EST-2025-001" [(ngModel)]="f.etablissementId"></div>
                  <div class="mt-field"><label for="pMois">Mois <span class="req">*</span></label>
                    <select class="form-select" id="pMois" name="mois" required [(ngModel)]="f.mois"><option value="">Choisir…</option>
                      @for (m of mois; track m) { <option [value]="m">{{ m }}</option> }</select></div>
                  <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>Les virements sont exécutés immédiatement et ne peuvent pas être annulés.</div></div>
                }
                @case ('bourse') {
                  <div class="mt-field"><label for="bEtab">Établissement <span class="req">*</span></label>
                    <input class="form-control mt-num" id="bEtab" name="etab" required placeholder="EST-2025-001" [(ngModel)]="f.etablissementId"></div>
                  <div class="mt-field"><label for="bEleve">Identifiant bancaire de l'élève <span class="req">*</span></label>
                    <input class="form-control mt-num" id="bEleve" name="eleve" required placeholder="ETU-2025-001" [(ngModel)]="f.eleveId">
                    <div class="help">Identifiant attribué par la banque à l'ouverture du compte élève.</div></div>
                  <div class="mt-field"><label for="bMois">Mois <span class="req">*</span></label>
                    <input class="form-control" id="bMois" name="mois" required placeholder="Janvier 2027" [(ngModel)]="f.mois"></div>
                  <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>Le versement est immédiat et ne peut pas être annulé.</div></div>
                }
                @case ('virement') {
                  <div class="mt-field"><label for="vType">Nature <span class="req">*</span></label>
                    <select class="form-select" id="vType" name="type" required [(ngModel)]="f.type"><option value="TRANSFER">Transfert</option><option value="SALARY">Salaire</option>
                      <option value="SCHOLARSHIP">Bourse</option><option value="TUITION">Scolarité</option></select></div>
                  <div class="mt-field"><label for="vDebit">Compte débité <span class="req">*</span></label>
                    <input class="form-control mt-num" id="vDebit" name="debit" required [(ngModel)]="f.compteDebite"></div>
                    <div class="mt-field"><label for="vCredit">Compte crédité <span class="req">*</span></label><input class="form-control mt-num" id="vCredit" name="credit" required [(ngModel)]="f.compteCredite"></div>
                  <div class="mt-field"><label for="vMontant">Montant (XOF) <span class="req">*</span></label><input type="number" class="form-control mt-num" id="vMontant" name="montant" required min="1" step="1" [(ngModel)]="f.montant"></div>
                  <div class="mt-field"><label for="vLibelle">Libellé</label><input class="form-control" id="vLibelle" name="libelle" maxlength="120" placeholder="Remboursement, prime…" [(ngModel)]="f.libelle"></div>
                  <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>Le virement est transmis immédiatement à la banque.</div></div>
                }
                @case ('compte') {
                  <div class="mt-fields">
                    <div class="mt-field"><label for="cEtab">Identifiant établissement <span class="req">*</span></label><input class="form-control mt-num" id="cEtab" name="etab" required placeholder="EST-2025-001" [(ngModel)]="f.etablissementId"></div>
                    <div class="mt-field"><label for="cNom">Nom de l'établissement <span class="req">*</span></label><input class="form-control" id="cNom" name="nom" required [(ngModel)]="f.nomEtablissement"></div>
                    <div class="mt-field"><label for="cDir">Directeur <span class="req">*</span></label><input class="form-control" id="cDir" name="dir" required [(ngModel)]="f.directeur"></div>
                    <div class="mt-field"><label for="cMail">Adresse e-mail <span class="req">*</span></label><input type="email" email class="form-control" id="cMail" name="mail" required [(ngModel)]="f.email"></div>
                    <div class="mt-field"><label for="cTel">Téléphone <span class="req">*</span></label><input class="form-control" id="cTel" name="tel" required placeholder="+225 01 23 45 67" [(ngModel)]="f.contact"></div>
                    <div class="mt-field"><label for="cAdr">Adresse <span class="req">*</span></label><input class="form-control" id="cAdr" name="adr" required [(ngModel)]="f.adresse"></div>
                    <div class="mt-field"><label for="cType">Type de compte <span class="req">*</span></label>
                      <select class="form-select" id="cType" name="typeCompte" required [(ngModel)]="f.typeCompte"><option [ngValue]="null">Choisir…</option>
                        @for (t of v.typesComptes; track t.id) { <option [ngValue]="t.id">{{ t.nom || 'Type n° ' + t.id }}</option> }</select></div>
                    <div class="mt-field"><label for="cBanque">Banque <span class="req">*</span></label>
                      <select class="form-select" id="cBanque" name="banque" required [(ngModel)]="f.banque"><option [ngValue]="null">Choisir…</option>
                        @for (b of v.banques; track b.id) { <option [ngValue]="b.id">{{ b.nom }}{{ b.pays ? ' (' + b.pays + ')' : '' }}</option> }</select></div>
                    <div class="mt-field"><label for="cDepot">Dépôt initial (XOF) <span class="req">*</span></label><input type="number" class="form-control mt-num" id="cDepot" name="depot" required min="0" step="1" [(ngModel)]="f.depotInitial"></div>
                  </div>
                  @if (!v.banquesDisponibles) { <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>La banque ne répond pas : la liste des banques est vide pour l'instant.</div></div> }
                }
                @case ('associer') {
                  <div class="mt-field"><label for="aCompte">Identifiant du compte <span class="req">*</span></label>
                    <input class="form-control mt-num" id="aCompte" name="compte" required [(ngModel)]="f.compteId">
                    <div class="help">Le compte est vérifié auprès de la banque, puis enregistré dans les paramètres.</div></div>
                }
              }
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="fermer()">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fw.invalid || charge()">
                @if (charge()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas" [class]="icones[w]"></i> }{{ boutons[w] }}</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Banque {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageBanque | null>(null);
  protected readonly solde = signal<SoldeBanque | null>(null);
  protected readonly transactions = signal<TransactionBanque[] | null>(null);
  protected readonly paieFaite = signal<ResultatPaie | null>(null);
  protected readonly fenetre = signal<Fenetre | null>(null);
  protected readonly menu = signal(false);
  protected readonly charge = signal(false);
  protected readonly mois = MOIS;
  protected tx = { compte: '', du: ilYa30Jours(), au: new Date().toISOString().slice(0, 10), type: '' };
  // Saisie de la fenêtre ouverte (champs selon l'action)
  protected f: SaisieBanque = {};
  protected readonly titres: Record<Fenetre, string> = { paie: 'Lancer la paie des enseignants', bourse: 'Verser une bourse', virement: 'Nouveau virement',
    compte: "Ouvrir le compte de l'établissement", associer: 'Associer un compte existant' };
  protected readonly boutons: Record<Fenetre, string> = { paie: 'Verser les salaires', bourse: 'Verser', virement: 'Effectuer le virement',
    compte: 'Ouvrir le compte', associer: 'Associer' };
  protected readonly icones: Record<Fenetre, string> = { paie: 'fa-paper-plane', bourse: 'fa-paper-plane', virement: 'fa-paper-plane',
    compte: 'fa-building-columns', associer: 'fa-link' };

  constructor() { this.charger(); }

  private charger() {
    this.http.get<PageBanque>('/web-api/direction/banque').subscribe({
      next: v => { this.d.set(v); if (!this.tx.compte) this.tx.compte = v.compteId ?? ''; },
      error: e => this.retour.erreur(e),
    });
  }

  protected typeTx(t: string | null) {
    return t === 'DEPOT' ? 'Dépôt' : t === 'RETRAIT' ? 'Retrait' : t === 'VIREMENT' ? 'Virement' : (t ?? '—');
  }

  protected ouvrir(w: Fenetre) {
    const v = this.d();
    this.menu.set(false);
    this.f = w === 'virement' ? { type: 'TRANSFER', compteDebite: v?.compteId ?? '', compteCredite: '', montant: null, libelle: '' }
      : w === 'compte' ? { etablissementId: v?.etablissementId ?? '', nomEtablissement: v?.nomEtablissement ?? '', directeur: '', email: '', contact: '',
          adresse: '', typeCompte: null, banque: null, depotInitial: null }
      : w === 'associer' ? { compteId: v?.compteId ?? '' }
      : { etablissementId: v?.etablissementId ?? '', mois: '', eleveId: '' };
    this.fenetre.set(w);
  }

  protected fermer() { if (!this.charge()) { this.fenetre.set(null); this.menu.set(false); } }

  protected async consulterSolde(compte: string) {
    this.charge.set(true);
    try { this.solde.set(await firstValueFrom(this.http.get<SoldeBanque>('/web-api/direction/banque/solde', { params: { compte } }))); }
    catch (err) { this.retour.erreur(err); }
    this.charge.set(false);
  }

  protected async releve() {
    if (!this.tx.compte) return;
    this.charge.set(true);
    let p = new HttpParams().set('compte', this.tx.compte);
    if (this.tx.du) p = p.set('du', this.tx.du);
    if (this.tx.au) p = p.set('au', this.tx.au);
    if (this.tx.type) p = p.set('type', this.tx.type);
    try { this.transactions.set(await firstValueFrom(this.http.get<TransactionBanque[]>('/web-api/direction/banque/transactions', { params: p }))); }
    catch (err) { this.retour.erreur(err); }
    this.charge.set(false);
  }

  protected async valider(w: Fenetre) {
    const url = { paie: 'paie', bourse: 'bourse', virement: 'virement', compte: 'compte-etablissement', associer: 'associer' }[w];
    this.charge.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ message: string; donnees: any }>(`/web-api/direction/banque/${url}`, this.f));
      if (w === 'paie' && r.donnees) this.paieFaite.set(r.donnees as ResultatPaie);
      if ((w === 'compte' || w === 'associer') && r.donnees) { this.d.set(r.donnees as PageBanque); this.tx.compte = (r.donnees as PageBanque).compteId ?? ''; this.solde.set(null); }
      this.charge.set(false);
      this.fermer();
      this.retour.ok(r.message);
    } catch (err) { this.retour.erreur(err); this.charge.set(false); }
  }
}
