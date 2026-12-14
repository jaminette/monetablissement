import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Profil as Donnees } from '../../../core/modeles';

/** Mon profil : identité, changement de mot de passe, double authentification. */
@Component({
  selector: 'mt-profil',
  imports: [FormsModule],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Mon profil</span></div></div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-grid2" style="max-width:1140px;margin:0 auto">
      <section class="mt-card"><div class="mt-card-b">
        <div class="mt-sheet-title" style="border:0;margin:0;padding:0 0 16px">
          <span class="mt-av c5">{{ (v.prenom || '?').charAt(0) }}{{ (v.nom || '').charAt(0) }}</span>
          <div><div class="mt-k">Direction</div><h1>{{ v.prenom }} {{ v.nom }}</h1></div></div>
        <div class="mt-def">
          <div><div class="l">Adresse e-mail</div><div class="v">{{ v.email }}</div></div>
          <div><div class="l">Rôle</div><div class="v">{{ v.role }}{{ v.fonction ? ' · ' + v.fonction : '' }}</div></div>
        </div>
      </div></section>

      <section class="mt-card">
        <div class="mt-card-h"><div><h2><i class="fas fa-key"></i>Mot de passe</h2><p class="ds">8 caractères minimum. Vous resterez connecté après le changement.</p></div></div>
        <form #fm="ngForm" class="mt-card-b mt-stack" style="gap:14px" (ngSubmit)="changer(fm)">
          <div class="mt-field"><label for="mdpActuel">Mot de passe actuel</label>
            <input type="password" class="form-control" id="mdpActuel" name="actuel" required autocomplete="current-password" [(ngModel)]="m.actuel"></div>
          <div class="mt-field"><label for="mdpNouveau">Nouveau mot de passe</label>
            <input type="password" class="form-control" id="mdpNouveau" name="nouveau" required minlength="8" autocomplete="new-password" [(ngModel)]="m.nouveau"></div>
          <div class="mt-field"><label for="mdpConfirmation">Confirmation</label>
            <input type="password" class="form-control" id="mdpConfirmation" name="confirmation" required minlength="8" autocomplete="new-password" [(ngModel)]="m.confirmation">
            @if (m.confirmation && m.nouveau !== m.confirmation) { <div class="help text-danger">La confirmation ne correspond pas.</div> }</div>
          <div><button type="submit" class="mt-btn" [disabled]="fm.invalid || m.nouveau !== m.confirmation || envoi()"><i class="fas fa-key"></i>Changer le mot de passe</button></div>
        </form>
      </section>

      <section class="mt-card">
        <div class="mt-card-h"><h2><i class="fas fa-shield-halved me-2"></i>Double authentification</h2>
          <span class="mt-pill ms-auto" [class.ok]="v.doubleAuthActive" [class.warn]="!v.doubleAuthActive">{{ v.doubleAuthActive ? 'Active' : 'Inactive' }}</span></div>
        <div class="mt-card-b">
          <p class="mt-t2">À chaque connexion, après le mot de passe, un code à 6 chiffres est envoyé par e-mail (et par SMS si configuré).
            Un mot de passe volé ne suffit plus pour entrer dans l'espace Direction.</p>
          @if (!v.emailConfigure) {
            <div class="mt-alert warn mb-3"><i class="fas fa-triangle-exclamation"></i>
              <div>Aucun serveur d'e-mail n'est configuré : les codes ne sont écrits que dans le journal du serveur. Configurez <code>spring.mail</code> avant d'activer en production.</div></div>
          }
          @if (v.activationEnCours) {
            <form class="d-flex flex-wrap gap-2 align-items-end" (ngSubmit)="confirmer()">
              <div class="mt-field mb-0"><label for="codeDA">Code envoyé à {{ v.activationEnCours }}</label>
                <input class="form-control mt-num" id="codeDA" name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="7" required
                       style="width:160px;letter-spacing:.2em" [(ngModel)]="code"></div>
              <button class="mt-btn" type="submit" [disabled]="!code.trim() || envoi()">Confirmer</button>
              <button class="mt-btn2" type="button" [disabled]="envoi()" (click)="annuler()">Annuler</button>
            </form>
          } @else if (!v.doubleAuthActive) {
            <button class="mt-btn" type="button" [disabled]="envoi()" (click)="activer()"><i class="fas fa-shield-halved"></i>Activer</button>
          } @else {
            <form class="d-flex flex-wrap gap-2 align-items-end" (ngSubmit)="desactiver()">
              <div class="mt-field mb-0"><label for="mdpDA">Mot de passe actuel</label>
                <input class="form-control" type="password" id="mdpDA" name="motDePasse" required autocomplete="current-password" [(ngModel)]="mdpDA"></div>
              <button class="mt-btn2" type="submit" [disabled]="!mdpDA || envoi()">Désactiver</button>
            </form>
          }
        </div>
      </section>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Profil {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);
  protected m = { actuel: '', nouveau: '', confirmation: '' };
  protected code = '';
  protected mdpDA = '';

  constructor() {
    this.http.get<Donnees>('/web-api/compte/profil').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  private async appel(url: string, corps: unknown, message: string | null) {
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.post<Donnees>(url, corps)));
      if (message) this.retour.ok(message);
      return true;
    } catch (err) { this.retour.erreur(err); return false; }
    finally { this.envoi.set(false); }
  }

  protected async changer(f: NgForm) {
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.post('/web-api/compte/mot-de-passe', this.m));
      this.retour.ok('Mot de passe modifié.');
      f.resetForm();
      this.m = { actuel: '', nouveau: '', confirmation: '' };
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected activer() { this.appel('/web-api/compte/double-auth/activer', null, 'Un code vient d\'être envoyé : saisissez-le pour terminer l\'activation.'); }

  protected async confirmer() {
    if (await this.appel('/web-api/compte/double-auth/confirmer', { code: this.code }, 'Double authentification activée : un code vous sera demandé à chaque connexion.')) this.code = '';
  }

  protected annuler() { this.code = ''; this.appel('/web-api/compte/double-auth/annuler', null, null); }

  protected async desactiver() {
    if (await this.appel('/web-api/compte/double-auth/desactiver', { motDePasse: this.mdpDA }, 'Double authentification désactivée.')) this.mdpDA = '';
  }
}
