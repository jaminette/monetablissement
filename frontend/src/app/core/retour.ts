import { Injectable, signal } from '@angular/core';

export interface Message { type: 'ok' | 'erreur'; texte: string; }
export interface Demande { titre: string; nom: string; detail?: string; bouton: string; resoudre: (ok: boolean) => void; }

/** Messages après une action et confirmation des suppressions, partagés par toutes les pages. */
@Injectable({ providedIn: 'root' })
export class Retour {
  readonly message = signal<Message | null>(null);
  readonly demande = signal<Demande | null>(null);
  private minuterie?: ReturnType<typeof setTimeout>;

  ok(texte: string) { this.afficher({ type: 'ok', texte }); }

  erreur(err: unknown) {
    const e = err as { error?: { message?: string }; status?: number };
    const texte = e?.error?.message ?? (e?.status === 0 ? 'Le serveur ne répond pas.' : e?.status === 403 ? 'Accès refusé.' : 'Une erreur est survenue.');
    this.afficher({ type: 'erreur', texte });
  }

  effacer() { this.message.set(null); }

  confirmerSuppression(nom: string, detail?: string): Promise<boolean> {
    return new Promise(resoudre => this.demande.set({ titre: 'Supprimer', nom, detail, bouton: 'Supprimer', resoudre }));
  }

  repondre(ok: boolean) {
    const d = this.demande();
    this.demande.set(null);
    d?.resoudre(ok);
  }

  private afficher(m: Message) {
    clearTimeout(this.minuterie);
    this.message.set(m);
    if (m.type === 'ok') this.minuterie = setTimeout(() => this.message.set(null), 5000);
  }
}
