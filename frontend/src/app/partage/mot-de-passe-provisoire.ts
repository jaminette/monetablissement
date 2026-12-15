import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../core/retour';
import { Session } from '../core/session';

interface Provisoire { nom: string; email: string; motDePasse: string; }

/**
 * Bouton « Nouveau mot de passe » d'une fiche (parent, enseignant, élève), réservé au chef d'établissement.
 * Le mot de passe provisoire n'est affiché qu'une fois, dans un encadré à refermer.
 */
@Component({
  selector: 'mt-mot-de-passe-provisoire',
  template: `
  @if (session.moi()?.admin) {
    <button type="button" class="mt-btn2" [disabled]="envoi()" (click)="creer()"><i class="fas fa-key"></i>Nouveau mot de passe</button>
  }
  @if (resultat(); as r) {
    <div class="mt-mdp-provisoire" role="alertdialog" aria-labelledby="mtMdpTitre">
      <div class="mt-alert ok"><i class="fas fa-key"></i>
        <div><b id="mtMdpTitre">Mot de passe provisoire de {{ r.nom }}</b><br>
          Identifiant : <b>{{ r.email }}</b><br>
          Mot de passe : <code style="font-size:16px">{{ r.motDePasse }}</code><br>
          <small>Notez-le et transmettez-le maintenant : il ne sera plus affiché. La personne pourra le changer depuis son profil.</small></div>
        <button type="button" class="btn-close ms-auto" aria-label="Fermer" (click)="resultat.set(null)"></button></div>
    </div>
  }`,
  styles: [`.mt-mdp-provisoire { position: fixed; top: 76px; left: 50%; transform: translateX(-50%); z-index: 1080; width: min(560px, calc(100vw - 24px));
    box-shadow: 0 18px 48px rgba(16,24,40,.22); border-radius: 12px; }
    .mt-mdp-provisoire .mt-alert { margin: 0; align-items: flex-start; }`],
})
export class MotDePasseProvisoire {
  /** Identifiant du compte (même identifiant que la fiche). */
  readonly compte = input.required<number | string>();
  /** Nom affiché dans la confirmation. */
  readonly nom = input('');

  protected readonly session = inject(Session);
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly envoi = signal(false);
  protected readonly resultat = signal<Provisoire | null>(null);

  protected async creer() {
    if (!await this.retour.confirmer('Nouveau mot de passe',
      `Créer un mot de passe provisoire pour ${this.nom() || 'ce compte'} ? L'ancien ne fonctionnera plus.`, 'Créer', 'fa-key')) return;
    this.envoi.set(true);
    try {
      this.resultat.set(await firstValueFrom(this.http.post<Provisoire>(`/web-api/direction/comptes/${this.compte()}/mot-de-passe`, {})));
    } catch (e) {
      this.retour.erreur(e);
    } finally {
      this.envoi.set(false);
    }
  }
}
