import { Component, computed, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { AbonnementEtablissement } from './abonnement-etablissement';
import { PaydunyaEtablissement } from './paydunya-etablissement';
import { Choix, Creation, DetailEtablissement, Formule, MotDePasse, SaisieEtablissement, depuis, jour } from './modeles';

type Onglet = 'apercu' | 'identite' | 'abonnement' | 'paiement' | 'direction' | 'notes';

/** Fiche d'un établissement client : création (avec le compte du chef d'établissement), modification, suspension. */
@Component({
  selector: 'mt-plateforme-etablissement',
  imports: [FormsModule, RouterLink, DecimalPipe, MontantPipe, AbonnementEtablissement, PaydunyaEtablissement],
  template: `
<form (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/plateforme/etablissements">Établissements</a><span class="sep">/</span><span class="cur">{{ titre() }}</span></div>
  <div class="mt-actions ms-auto">
    @if (detail(); as d) {
      @if (d.etablissement.statut === 'ACTIF') {
        <button type="button" class="mt-btn2" [disabled]="occupe()" (click)="suspendre()"><i class="fas fa-ban"></i>Suspendre</button>
      } @else {
        <button type="button" class="mt-btn2" [disabled]="occupe()" (click)="reactiver()"><i class="fas fa-circle-check"></i>Réactiver</button>
      }
    }
    <a routerLink="/plateforme/etablissements" class="mt-btn2">{{ !id() || onglet() === 'identite' ? 'Annuler' : 'Fermer' }}</a>
    @if (!id() || onglet() === 'identite') {
      <button type="submit" class="mt-btn" [disabled]="occupe() || !s()"><i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : 'Créer l\\'établissement' }}</button>
    }</div>
</div></div>
<main class="mt-page">
  @if (s(); as s) {
    <div class="mt-sheet">
      <div class="mt-sheet-title"><span class="mt-av" style="background:var(--mt-pri)"><i class="fas fa-building-columns"></i></span>
        <div><div class="mt-k">Établissement client</div><h1>{{ titre() }}</h1>
          @if (detail(); as d) { <a class="mt-t2" [href]="'/e/' + d.etablissement.code" target="_blank" rel="noopener"><i class="fas fa-globe"></i> Vitrine : {{ origine }}/e/{{ d.etablissement.code }}</a> }</div>
        @if (detail(); as d) { <span class="mt-pill ms-auto" [class.ok]="d.etablissement.statut === 'ACTIF'" [class.late]="d.etablissement.statut === 'SUSPENDU'">{{ d.etablissement.statutLibelle }}</span> }</div>

      @if (detail(); as d) {
        @if (d.etablissement.statut === 'SUSPENDU') {
          <div class="mt-alert late mb-3" role="status"><i class="fas fa-ban"></i>
            <div><b>Accès suspendu depuis le {{ jour(d.etablissement.suspenduLe) }}.</b>
              Personne ne peut se connecter à cet établissement ; ses données sont conservées.
              @if (d.etablissement.motifSuspension) { <br>Motif : {{ d.etablissement.motifSuspension }} }</div></div>
        }
        <nav class="mt-onglets" role="tablist" aria-label="Rubriques de la fiche">
          @for (o of onglets; track o.v) {
            <button type="button" role="tab" [class.on]="onglet() === o.v" [attr.aria-selected]="onglet() === o.v" (click)="onglet.set(o.v)">
              <i class="fas" [class]="o.i"></i>{{ o.l }}
              @if (o.v === 'direction') { <span class="nb">{{ d.direction.length }}</span> }
              @if (o.v === 'abonnement' && d.etablissement.enRetard) { <span class="nb late">!</span> }
              @if (o.v === 'notes' && d.notes) { <span class="nb">•</span> }
            </button>
          }
        </nav>

        @switch (onglet()) {
          @case ('apercu') {
            <div class="mt-resume-etab">
              <div><div class="k">Élèves</div><div class="v">{{ d.etablissement.eleves | number }}</div></div>
              <div><div class="k">Enseignants</div><div class="v">{{ d.etablissement.enseignants | number }}</div></div>
              <div><div class="k">Parents</div><div class="v">{{ d.etablissement.parents | number }}</div></div>
              <div><div class="k">Personnel administratif</div><div class="v">{{ d.etablissement.personnel | number }}</div></div>
              <div><div class="k">Encaissé (scolarité)</div><div class="v" [title]="d.etablissement.encaisse | montant: 'FCFA'">{{ d.etablissement.encaisse | montant }}</div></div>
              <div><div class="k">Dû à la plateforme</div><div class="v" [class.late]="d.etablissement.enRetard > 0">{{ d.etablissement.du | montant }}</div></div>
            </div>
            <section class="mt-section"><h3><i class="fas fa-circle-info"></i>En bref</h3>
              <div class="mt-fields">
                <div class="mt-field"><span class="mt-k">Abonnement</span><div class="mt-t1">
                  @if (d.etablissement.formule) { {{ d.etablissement.formule }} · {{ d.etablissement.periodicite }} } @else { <span class="mt-pill warn">Aucun</span> }</div></div>
                <div class="mt-field"><span class="mt-k">Paiements</span><div class="mt-t1">
                  @if (d.etablissement.enRetard) { <span class="mt-pill late">{{ d.etablissement.enRetard | montant: 'FCFA' }} en retard · {{ d.etablissement.joursRetard }} j</span> }
                  @else if (d.etablissement.du) { À jour · {{ d.etablissement.du | montant: 'FCFA' }} à venir } @else { À jour }</div></div>
                <div class="mt-field"><span class="mt-k">Chef d'établissement</span><div class="mt-t1">{{ d.etablissement.dirigeant || '—' }}</div>
                  @if (d.etablissement.dirigeantEmail) { <div class="mt-t2">{{ d.etablissement.dirigeantEmail }}</div> }</div>
                <div class="mt-field"><span class="mt-k">Contact</span><div class="mt-t1">{{ d.etablissement.telephone || '—' }}</div>
                  @if (d.etablissement.email) { <div class="mt-t2"><a [href]="'mailto:' + d.etablissement.email">{{ d.etablissement.email }}</a></div> }</div>
                <div class="mt-field"><span class="mt-k">Ville</span><div class="mt-t1">{{ d.etablissement.ville || '—' }}{{ d.etablissement.pays ? ', ' + d.etablissement.pays : '' }}</div></div>
                <div class="mt-field"><span class="mt-k">Dernière activité</span><div class="mt-t1">{{ depuis(d.etablissement.derniereActivite) }}</div></div>
                <div class="mt-field"><span class="mt-k">Client depuis le</span><div class="mt-t1">{{ jour(d.etablissement.creeLe) }}</div></div>
              </div></section>
            @if (d.notes) {
              <section class="mt-section"><h3><i class="fas fa-note-sticky"></i>Notes internes</h3>
                <p class="mb-0" style="white-space:pre-line">{{ d.notes }}</p></section>
            }
          }
          @case ('identite') {
            <section class="mt-section"><h3><i class="fas fa-id-card"></i>Identité</h3>
              <div class="mt-fields">
                <div class="mt-field"><label for="nom">Nom de l'établissement <span class="req">*</span></label>
                  <input class="form-control" id="nom" name="nom" required maxlength="150" [(ngModel)]="s.nom"></div>
                <div class="mt-field"><label for="code">Code</label>
                  <input class="form-control" id="code" name="code" maxlength="60" pattern="[a-z0-9]+(-[a-z0-9]+)*"
                         [placeholder]="id() ? '' : 'Tiré du nom si vide'" [(ngModel)]="s.code">
                  <small class="mt-muted">Lettres minuscules, chiffres et tirets ; unique sur la plateforme.</small></div>
                @if (!id()) {
                  <div class="mt-field"><label for="type">Type</label>
                    <select class="form-select" id="type" name="type" [(ngModel)]="s.type">
                      @for (t of types(); track t.valeur) { <option [value]="t.valeur">{{ t.libelle }}</option> }</select></div>
                }
                <div class="mt-field"><label for="ville">Ville</label>
                  <input class="form-control" id="ville" name="ville" [(ngModel)]="s.ville"></div>
                <div class="mt-field"><label for="pays">Pays</label>
                  <input class="form-control" id="pays" name="pays" [(ngModel)]="s.pays"></div>
                <div class="mt-field"><label for="telephone">Téléphone</label>
                  <input type="tel" class="form-control" id="telephone" name="telephone" placeholder="+225 07 00 00 00 00" [(ngModel)]="s.telephone"></div>
                <div class="mt-field"><label for="email">E-mail de l'établissement</label>
                  <input type="email" class="form-control" id="email" name="email" [(ngModel)]="s.email"></div>
              </div></section>

          }
          @case ('abonnement') { <mt-abonnement-etablissement [etablissement]="d.etablissement.id + ''" /> }
          @case ('paiement') { <mt-paydunya-etablissement [etablissement]="d.etablissement.id + ''" /> }
          @case ('direction') {
            <section class="mt-section mb-4"><h3><i class="fas fa-user-tie"></i>Comptes de direction</h3>
              <p class="mt-muted">Ces comptes ouvrent l'espace Direction de l'établissement. La plateforme ne voit pas ses données ; elle peut seulement créer un compte ou donner un mot de passe provisoire.</p>
              @for (c of d.direction; track c.id) {
                <div class="d-flex align-items-center gap-3 mb-2">
                  <span class="mt-av" style="background:var(--mt-pri)">{{ initiales(c.nom) }}</span>
                  <div class="grow"><div class="mt-t1">{{ c.nom }}</div><div class="mt-t2">{{ c.email }}</div></div>
                  <button type="button" class="mt-btn2 sm ms-auto" [disabled]="occupe()" (click)="nouveauMotDePasse(c.id, c.nom)"><i class="fas fa-key"></i>Nouveau mot de passe</button>
                </div>
              } @empty { <div class="mt-alert warn mb-2"><i class="fas fa-triangle-exclamation"></i><div>Aucun compte de direction : personne ne peut administrer cet établissement.</div></div> }
            </section>
            <section class="mt-section"><h3><i class="fas fa-user-plus"></i>Ajouter un compte de direction</h3>
              <div class="mt-fields">
                <div class="mt-field"><label for="nPrenom">Prénom <span class="req">*</span></label>
                  <input class="form-control" id="nPrenom" maxlength="100" [(ngModel)]="nouveau.prenom" [ngModelOptions]="{ standalone: true }"></div>
                <div class="mt-field"><label for="nNom">Nom <span class="req">*</span></label>
                  <input class="form-control" id="nNom" maxlength="100" [(ngModel)]="nouveau.nom" [ngModelOptions]="{ standalone: true }"></div>
                <div class="mt-field"><label for="nEmail">E-mail de connexion <span class="req">*</span></label>
                  <input type="email" class="form-control" id="nEmail" [(ngModel)]="nouveau.email" [ngModelOptions]="{ standalone: true }"></div>
              </div>
              <button type="button" class="mt-btn sm mt-2" [disabled]="occupe() || !nouveau.prenom.trim() || !nouveau.nom.trim() || !nouveau.email.trim()" (click)="ajouterDirection()">
                <i class="fas fa-plus"></i>Créer le compte</button>
            </section>
          }
          @case ('notes') {
            <section class="mt-section"><h3><i class="fas fa-note-sticky"></i>Notes internes</h3>
              <p class="mt-muted">Suivi commercial, contacts, engagements : visibles seulement par les administrateurs de la plateforme.</p>
              <textarea class="form-control" rows="10" maxlength="4000" [(ngModel)]="notes" [ngModelOptions]="{ standalone: true }"
                        placeholder="Ex. : contrat signé le 12/09, interlocuteur comptable M. Koné, relance prévue fin du mois…"></textarea>
              <div class="d-flex align-items-center gap-2 mt-2">
                <span class="mt-t2">{{ notes.length }} / 4 000</span>
                <button type="button" class="mt-btn sm ms-auto" [disabled]="occupe() || notes === (d.notes ?? '')" (click)="enregistrerNotes()"><i class="fas fa-floppy-disk"></i>Enregistrer les notes</button>
              </div>
            </section>
          }
        }
      } @else {
      <section class="mt-section"><h3><i class="fas fa-id-card"></i>Identité</h3>
        <div class="mt-fields">
          <div class="mt-field"><label for="nom">Nom de l'établissement <span class="req">*</span></label>
            <input class="form-control" id="nom" name="nom" required maxlength="150" [(ngModel)]="s.nom"></div>
          <div class="mt-field"><label for="code">Code</label>
            <input class="form-control" id="code" name="code" maxlength="60" pattern="[a-z0-9]+(-[a-z0-9]+)*"
                   [placeholder]="id() ? '' : 'Tiré du nom si vide'" [(ngModel)]="s.code">
            <small class="mt-muted">Lettres minuscules, chiffres et tirets ; unique sur la plateforme.</small></div>
          @if (!id()) {
            <div class="mt-field"><label for="type">Type</label>
              <select class="form-select" id="type" name="type" [(ngModel)]="s.type">
                @for (t of types(); track t.valeur) { <option [value]="t.valeur">{{ t.libelle }}</option> }</select></div>
          }
          <div class="mt-field"><label for="ville">Ville</label>
            <input class="form-control" id="ville" name="ville" [(ngModel)]="s.ville"></div>
          <div class="mt-field"><label for="pays">Pays</label>
            <input class="form-control" id="pays" name="pays" [(ngModel)]="s.pays"></div>
          <div class="mt-field"><label for="telephone">Téléphone</label>
            <input type="tel" class="form-control" id="telephone" name="telephone" placeholder="+225 07 00 00 00 00" [(ngModel)]="s.telephone"></div>
          <div class="mt-field"><label for="email">E-mail de l'établissement</label>
            <input type="email" class="form-control" id="email" name="email" [(ngModel)]="s.email"></div>
        </div></section>

      @if (!id()) {
        <section class="mt-section"><h3><i class="fas fa-user-tie"></i>Chef d'établissement</h3>
          <p class="mt-muted">Son compte Dirigeant est créé avec un mot de passe provisoire, affiché une seule fois après la création.</p>
          <div class="mt-fields">
            <div class="mt-field"><label for="dPrenom">Prénom <span class="req">*</span></label>
              <input class="form-control" id="dPrenom" name="dirigeantPrenom" required maxlength="100" [(ngModel)]="s.dirigeantPrenom"></div>
            <div class="mt-field"><label for="dNom">Nom <span class="req">*</span></label>
              <input class="form-control" id="dNom" name="dirigeantNom" required maxlength="100" [(ngModel)]="s.dirigeantNom"></div>
            <div class="mt-field"><label for="dEmail">E-mail de connexion <span class="req">*</span></label>
              <input type="email" class="form-control" id="dEmail" name="dirigeantEmail" required [(ngModel)]="s.dirigeantEmail"></div>
          </div></section>
        <section class="mt-section"><h3><i class="fas fa-file-contract"></i>Abonnement</h3>
          <p class="mt-muted">Facultatif : la première facture est émise dès la création. Vous pourrez aussi souscrire plus tard depuis la fiche.</p>
          <div class="mt-fields">
            <div class="mt-field"><label for="formule">Formule</label>
              <select class="form-select" id="formule" name="formuleId" [(ngModel)]="s.formuleId">
                <option [ngValue]="null">Pas encore d'abonnement</option>
                @for (f of formules(); track f.id) { @if (f.active) { <option [ngValue]="f.id">{{ f.nom }} · {{ f.prixMensuel | montant: 'FCFA' }} / mois</option> } }
              </select></div>
            @if (s.formuleId) {
              <div class="mt-field"><label for="periodicite">Périodicité</label>
                <select class="form-select" id="periodicite" name="periodicite" [(ngModel)]="s.periodicite">
                  <option value="MENSUEL">Mensuel</option><option value="TRIMESTRIEL">Trimestriel</option><option value="ANNUEL">Annuel</option></select></div>
            }
          </div></section>
      }
      }
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
</form>
@if (mdp(); as r) {
  <div class="mt-mdp-provisoire" role="alertdialog" aria-labelledby="mtMdpTitre">
    <div class="mt-alert ok"><i class="fas fa-key"></i>
      <div><b id="mtMdpTitre">Mot de passe provisoire de {{ r.nom }}</b><br>
        Identifiant : <b>{{ r.email }}</b><br>
        Mot de passe : <code style="font-size:16px">{{ r.motDePasse }}</code><br>
        <small>Notez-le et transmettez-le maintenant : il ne sera plus affiché. La personne pourra le changer depuis son profil.</small></div>
      <button type="button" class="btn-close ms-auto" aria-label="Fermer" (click)="mdp.set(null)"></button></div>
  </div>
}`,
  styles: [`.mt-mdp-provisoire { position: fixed; top: 76px; left: 50%; transform: translateX(-50%); z-index: 1080; width: min(560px, calc(100vw - 24px));
    box-shadow: 0 18px 48px rgba(16,24,40,.22); border-radius: 12px; }
    .mt-mdp-provisoire .mt-alert { margin: 0; align-items: flex-start; }
    .grow { flex: 1; min-width: 0; }`],
})
export class EtablissementPlateforme {
  readonly id = input<string>();
  /** Rubrique ouverte d'emblée (paramètre « onglet » de l'adresse). */
  readonly ongletInitial = input<string>(undefined, { alias: 'onglet' });
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly s = signal<SaisieEtablissement | null>(null);
  protected readonly detail = signal<DetailEtablissement | null>(null);
  protected readonly types = signal<Choix[]>([]);
  protected readonly formules = signal<Formule[]>([]);
  protected readonly occupe = signal(false);
  protected readonly mdp = signal<MotDePasse | null>(null);
  protected readonly titre = computed(() => this.detail()?.etablissement.nom ?? (this.id() ? 'Établissement' : 'Nouvel établissement'));
  protected readonly jour = jour;
  protected readonly depuis = depuis;
  protected readonly origine = location.origin;
  protected readonly onglet = signal<Onglet>('apercu');
  protected readonly onglets: { v: Onglet; l: string; i: string }[] = [
    { v: 'apercu', l: 'Aperçu', i: 'fa-gauge' }, { v: 'identite', l: 'Identité', i: 'fa-id-card' },
    { v: 'abonnement', l: 'Abonnement et factures', i: 'fa-file-invoice-dollar' }, { v: 'paiement', l: 'Paiement en ligne', i: 'fa-credit-card' },
    { v: 'direction', l: 'Direction', i: 'fa-user-tie' }, { v: 'notes', l: 'Notes internes', i: 'fa-note-sticky' }];
  protected nouveau = { prenom: '', nom: '', email: '' };
  protected notes = '';

  async ngOnInit() {
    const o = this.ongletInitial();
    if (o && this.onglets.some(x => x.v === o)) this.onglet.set(o as Onglet);
    const passe = (history.state as { mdp?: MotDePasse } | null)?.mdp;
    if (passe) {
      this.mdp.set(passe);
      history.replaceState({ ...history.state, mdp: undefined }, '');
    }
    try {
      this.types.set(await firstValueFrom(this.http.get<Choix[]>('/web-api/plateforme/types')));
      if (this.id()) {
        await this.charger();
      } else {
        this.formules.set(await firstValueFrom(this.http.get<Formule[]>('/web-api/plateforme/formules')));
        this.s.set({ nom: '', code: '', ville: '', pays: 'Côte d\'Ivoire', telephone: '', email: '', type: 'SECONDAIRE',
          dirigeantPrenom: '', dirigeantNom: '', dirigeantEmail: '', formuleId: null, periodicite: 'MENSUEL' });
      }
    } catch (err) {
      this.retour.erreur(err);
      this.router.navigateByUrl('/plateforme/etablissements');
    }
  }

  private async charger() {
    const d = await firstValueFrom(this.http.get<DetailEtablissement>(`/web-api/plateforme/etablissements/${this.id()}`));
    this.detail.set(d);
    this.notes = d.notes ?? '';
    const e = d.etablissement;
    this.s.set({ nom: e.nom, code: e.code, ville: e.ville ?? '', pays: e.pays ?? '', telephone: e.telephone ?? '', email: e.email ?? '',
      type: null, dirigeantPrenom: '', dirigeantNom: '', dirigeantEmail: '', formuleId: null, periodicite: null });
  }

  protected async enregistrer() {
    const saisie = this.s();
    if (!saisie) return;
    this.occupe.set(true);
    try {
      if (this.id()) {
        await firstValueFrom(this.http.put(`/web-api/plateforme/etablissements/${this.id()}`, saisie));
        this.retour.ok('Établissement enregistré.');
        await this.charger();
      } else {
        const c = await firstValueFrom(this.http.post<Creation>('/web-api/plateforme/etablissements', saisie));
        this.retour.ok(`${c.etablissement.nom} est créé.`);
        // Le mot de passe provisoire s'affiche sur la fiche du nouvel établissement (passé par l'état de navigation)
        await this.router.navigate(['/plateforme/etablissements', c.etablissement.id], { state: { mdp: c.dirigeant } });
      }
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async suspendre() {
    const nom = this.detail()?.etablissement.nom ?? 'cet établissement';
    const motif = await this.retour.demanderTexte('Suspendre l\'établissement',
      `Plus personne ne pourra se connecter à ${nom} (direction, enseignants, parents, élèves) ; les sessions ouvertes seront fermées. Les données sont conservées.`,
      'Motif (facultatif)', 'Suspendre', true);
    if (motif === null) return;
    await this.action(`/web-api/plateforme/etablissements/${this.id()}/suspendre`, { motif }, `${nom} est suspendu.`);
  }

  protected async reactiver() {
    const nom = this.detail()?.etablissement.nom ?? 'cet établissement';
    if (!await this.retour.confirmer('Réactiver l\'établissement', `Rouvrir l'accès à ${nom} ?`, 'Réactiver', 'fa-circle-check')) return;
    await this.action(`/web-api/plateforme/etablissements/${this.id()}/reactiver`, {}, `${nom} est réactivé.`);
  }

  protected async nouveauMotDePasse(compte: number, nom: string) {
    if (!await this.retour.confirmer('Nouveau mot de passe', `Créer un mot de passe provisoire pour ${nom} ? L'ancien ne fonctionnera plus.`, 'Créer', 'fa-key')) return;
    this.occupe.set(true);
    try {
      this.mdp.set(await firstValueFrom(this.http.post<MotDePasse>(`/web-api/plateforme/etablissements/${this.id()}/direction/${compte}/mot-de-passe`, {})));
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async ajouterDirection() {
    this.occupe.set(true);
    try {
      this.mdp.set(await firstValueFrom(this.http.post<MotDePasse>(`/web-api/plateforme/etablissements/${this.id()}/direction`, this.nouveau)));
      this.nouveau = { prenom: '', nom: '', email: '' };
      this.retour.ok('Compte de direction créé.');
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async enregistrerNotes() {
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.put(`/web-api/plateforme/etablissements/${this.id()}/notes`, { notes: this.notes }));
      this.retour.ok('Notes enregistrées.');
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected initiales(nom: string) {
    return nom.split(/\s+/).filter(Boolean).slice(0, 2).map(x => x[0].toUpperCase()).join('');
  }

  private async action(url: string, corps: object, message: string) {
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.post(url, corps));
      this.retour.ok(message);
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }
}
