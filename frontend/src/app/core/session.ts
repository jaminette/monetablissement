import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Etat } from './modeles';

/** Session partagée avec les pages du serveur (même cookie) : état, connexion, code, déconnexion. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  readonly etat = signal<Etat | null>(null);
  readonly moi = computed(() => this.etat()?.utilisateur ?? null);

  async charger(): Promise<Etat> {
    const e = await firstValueFrom(this.http.get<Etat>('/web-api/session'));
    this.etat.set(e);
    return e;
  }

  async etatCourant(): Promise<Etat> {
    return this.etat() ?? this.charger();
  }

  async connecter(email: string, motDePasse: string): Promise<Etat> {
    await this.etatCourant(); // jeton CSRF
    const e = await firstValueFrom(this.http.post<Etat>('/web-api/session', { email, motDePasse }));
    this.etat.set(e);
    return e;
  }

  async verifierCode(code: string): Promise<Etat> {
    const e = await firstValueFrom(this.http.post<Etat>('/web-api/session/code', { code }));
    this.etat.set(e);
    return e;
  }

  async deconnecter(): Promise<void> {
    await firstValueFrom(this.http.delete<Etat>('/web-api/session'));
    await this.charger(); // nouveau jeton CSRF pour la session suivante
  }

  /** Espaces déjà passés en Angular : adresse de leur page d'accueil dans l'application. */
  static readonly ESPACES_ANGULAR: Record<string, string> = { direction: '/direction', enseignant: '/enseignant', parent: '/parent', eleve: '/eleve', plateforme: '/plateforme' };

  /** Adresse de l'espace du rôle, pour ceux qui ne sont pas encore passés en Angular. */
  static espaceServeur(espace: string): string {
    return ({ parent: '/parent/dashboard', eleve: '/eleve/dashboard' } as Record<string, string>)[espace] ?? '/';
  }
}
