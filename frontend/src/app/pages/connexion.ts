import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Session } from '../core/session';

/** Connexion, puis code de vérification si la double authentification est active. */
@Component({
  selector: 'mt-connexion',
  imports: [FormsModule],
  template: `
<main class="mt-login">
  <section class="mt-login-side" aria-hidden="true">
    <div class="mt-brand"><span class="ic"><i class="fas fa-graduation-cap"></i></span>
      <span>{{ session.etat()?.nomEtablissement || 'MonEtab' }}<small>Gestion scolaire et bancaire</small></span></div>
    <ul class="mt-login-points">
      <li><i class="fas fa-user-graduate"></i>Élèves, classes, notes et absences</li>
      <li><i class="fas fa-calendar-week"></i>Emplois du temps et appel en ligne</li>
      <li><i class="fas fa-building-columns"></i>Salaires, bourses et frais de scolarité</li>
      <li><i class="fas fa-people-roof"></i>Suivi des parents en temps réel</li>
    </ul>
    <h1>Tout votre établissement, au même endroit.</h1>
    <p>Direction, enseignants, parents et élèves travaillent sur les mêmes informations, à jour.</p>
  </section>
  <section class="mt-login-form">
    <div class="mt-login-card">
      @if (session.etat()?.etape !== 'CODE') {
        <h2>Connexion</h2>
        <p class="mt-t2 mb-3">Accédez à votre espace.</p>
        @if (erreur()) { <div class="mt-alert late mb-3" role="alert"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
        <form (ngSubmit)="connecter()">
          <div class="mt-field"><label for="email">Adresse e-mail</label>
            <input class="form-control" id="email" name="email" type="email" autocomplete="username" required [(ngModel)]="email" autofocus></div>
          <div class="mt-field"><label for="mdp">Mot de passe</label>
            <input class="form-control" id="mdp" name="mdp" type="password" autocomplete="current-password" required [(ngModel)]="motDePasse"></div>
          <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="occupe()">
            @if (occupe()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-arrow-right-to-bracket"></i> }Se connecter</button>
        </form>
        <p class="mt-3 mb-0 d-flex justify-content-between">
          <a class="mt-lien-discret" href="/mot-de-passe-oublie">Mot de passe oublié ?</a>
          <a class="mt-lien-discret" href="/">Découvrir MonEtab</a></p>
      } @else {
        <h2>Vérification</h2>
        <p class="mt-t2 mb-3">Saisissez le code à 6 chiffres envoyé à <b>{{ session.etat()?.destination }}</b>. Il est valable 10 minutes.</p>
        @if (erreur()) { <div class="mt-alert late mb-3" role="alert"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
        <form (ngSubmit)="verifier()">
          <div class="mt-field"><label for="code">Code de vérification</label>
            <input class="form-control mt-code" id="code" name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="6" pattern="[0-9]{6}" required [(ngModel)]="code" autofocus></div>
          <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="occupe()"><i class="fas fa-shield-halved"></i>Valider</button>
        </form>
        <p class="mt-3 mb-0"><button type="button" class="btn btn-link p-0 mt-lien-discret" (click)="annuler()">Utiliser un autre compte</button></p>
      }
    </div>
  </section>
</main>`,
})
export class Connexion {
  protected readonly session = inject(Session);
  private readonly router = inject(Router);
  protected email = '';
  protected motDePasse = '';
  protected code = '';
  protected readonly erreur = signal<string | null>(null);
  protected readonly occupe = signal(false);

  protected async connecter() {
    await this.envoyer(() => this.session.connecter(this.email.trim(), this.motDePasse));
    this.motDePasse = '';
  }

  protected async verifier() {
    await this.envoyer(() => this.session.verifierCode(this.code.trim()));
    this.code = '';
  }

  protected async annuler() {
    this.erreur.set(null);
    await this.session.deconnecter();
  }

  private async envoyer(action: () => Promise<unknown>) {
    this.erreur.set(null);
    this.occupe.set(true);
    try {
      await action();
      const e = this.session.etat();
      if (e?.utilisateur && e.etape !== 'CODE') {
        const angular = Session.ESPACES_ANGULAR[e.utilisateur.espace];
        if (angular) await this.router.navigateByUrl(angular);
        else window.location.href = Session.espaceServeur(e.utilisateur.espace);
      }
    } catch (err: any) {
      const corps = err?.error;
      this.erreur.set((corps?.message ?? 'Le serveur ne répond pas.') + (corps?.essaisRestants ? ` ${corps.essaisRestants} essai(s) restant(s).` : ''));
      if (err?.status === 401 && this.session.etat()?.etape === 'CODE') await this.session.charger();
    } finally {
      this.occupe.set(false);
    }
  }
}
