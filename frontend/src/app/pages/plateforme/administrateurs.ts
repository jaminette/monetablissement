import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { Administrateur, MotDePasse, depuis } from './modeles';

/** Administrateurs de la plateforme : qui peut ouvrir le back-office. */
@Component({
  selector: 'mt-plateforme-administrateurs',
  imports: [FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Administrateurs</span></div>
  <span class="mt-count">{{ liste()?.length ?? 0 }}</span>
</div></div>
<main class="mt-page">
  <p class="mt-muted">Les administrateurs ouvrent ce back-office : établissements, abonnements, factures et sauvegardes. Ils ne voient pas les données des élèves.</p>
  <section class="mt-card mb-3">
    @if (liste(); as l) {
      <div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Administrateur</th><th>Dernière connexion</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
        <tbody>
          @for (a of l; track a.id) {
            <tr>
              <td><div class="d-flex align-items-center gap-3"><span class="mt-av" style="background:var(--mt-pri)">{{ initiales(a.nom || a.email) }}</span>
                <div><div class="mt-t1">{{ a.nom || a.email }} @if (a.moi) { <span class="mt-pill info ms-1">Vous</span> }</div><div class="mt-t2">{{ a.email }}</div></div></div></td>
              <td>{{ depuis(a.derniereConnexion) }}</td>
              <td class="act">
                @if (!a.moi) {
                  <button type="button" class="mt-ib" [disabled]="occupe()" title="Nouveau mot de passe provisoire" aria-label="Nouveau mot de passe provisoire" (click)="motDePasse(a)"><i class="fas fa-key"></i></button>
                  <button type="button" class="mt-ib" [disabled]="occupe() || l.length < 2" title="Retirer l'accès" aria-label="Retirer l'accès" (click)="retirer(a)"><i class="fas fa-user-minus"></i></button>
                }
              </td>
            </tr>
          }
        </tbody>
      </table></div>
    } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
  </section>

  <form class="mt-card" (ngSubmit)="ajouter()">
    <div class="mt-card-h"><div><h2><i class="fas fa-user-plus"></i>Ajouter un administrateur</h2>
      <p class="ds">Un mot de passe provisoire est créé et affiché une seule fois.</p></div></div>
    <div class="mt-card-b">
      <div class="mt-fields">
        <div class="mt-field"><label for="aPrenom">Prénom <span class="req">*</span></label>
          <input class="form-control" id="aPrenom" name="prenom" required maxlength="100" [(ngModel)]="n.prenom"></div>
        <div class="mt-field"><label for="aNom">Nom <span class="req">*</span></label>
          <input class="form-control" id="aNom" name="nom" required maxlength="100" [(ngModel)]="n.nom"></div>
        <div class="mt-field"><label for="aEmail">E-mail de connexion <span class="req">*</span></label>
          <input type="email" class="form-control" id="aEmail" name="email" required [(ngModel)]="n.email"></div>
      </div>
      <button type="submit" class="mt-btn mt-2" [disabled]="occupe() || !n.prenom.trim() || !n.nom.trim() || !n.email.trim()"><i class="fas fa-plus"></i>Créer l'accès</button>
    </div>
  </form>
</main>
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
    .mt-mdp-provisoire .mt-alert { margin: 0; align-items: flex-start; }`],
})
export class AdministrateursPlateforme {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly liste = signal<Administrateur[] | null>(null);
  protected readonly occupe = signal(false);
  protected readonly mdp = signal<MotDePasse | null>(null);
  protected readonly depuis = depuis;
  protected n = { prenom: '', nom: '', email: '' };

  constructor() {
    this.charger();
  }

  private async charger() {
    try { this.liste.set(await firstValueFrom(this.http.get<Administrateur[]>('/web-api/plateforme/administrateurs'))); }
    catch (err) { this.liste.set([]); this.retour.erreur(err); }
  }

  protected async ajouter() {
    this.occupe.set(true);
    try {
      this.mdp.set(await firstValueFrom(this.http.post<MotDePasse>('/web-api/plateforme/administrateurs', this.n)));
      this.n = { prenom: '', nom: '', email: '' };
      this.retour.ok('Administrateur ajouté.');
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async motDePasse(a: Administrateur) {
    if (!await this.retour.confirmer('Nouveau mot de passe', `Créer un mot de passe provisoire pour ${a.nom || a.email} ? L'ancien ne fonctionnera plus.`, 'Créer', 'fa-key')) return;
    this.occupe.set(true);
    try { this.mdp.set(await firstValueFrom(this.http.post<MotDePasse>(`/web-api/plateforme/administrateurs/${a.id}/mot-de-passe`, {}))); }
    catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected async retirer(a: Administrateur) {
    if (!await this.retour.confirmer('Retirer l\'accès', `${a.nom || a.email} ne pourra plus ouvrir le back-office.`, 'Retirer', 'fa-user-minus')) return;
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.delete(`/web-api/plateforme/administrateurs/${a.id}`));
      this.retour.ok('Accès retiré.');
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }

  protected initiales(nom: string) {
    return nom.split(/[\s@.]+/).filter(Boolean).slice(0, 2).map(x => x[0].toUpperCase()).join('');
  }
}
