import { Injectable, signal } from '@angular/core';

export interface Message { type: 'ok' | 'erreur'; texte: string; }
export interface Demande { titre: string; nom: string; detail?: string; bouton: string; texte?: string; icone?: string; resoudre: (ok: boolean) => void; }
export interface Saisie { titre: string; question: string; libelle: string; bouton: string; resoudre: (texte: string | null) => void; }

/** Messages après une action et confirmation des suppressions, partagés par toutes les pages. */
@Injectable({ providedIn: 'root' })
export class Retour {
  readonly message = signal<Message | null>(null);
  readonly demande = signal<Demande | null>(null);
  readonly saisie = signal<Saisie | null>(null);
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

  /** Demande un texte obligatoire (motif d'annulation…) ; null si l'utilisateur renonce. */
  demanderTexte(titre: string, question: string, libelle: string, bouton: string): Promise<string | null> {
    return new Promise(resoudre => this.saisie.set({ titre, question, libelle, bouton, resoudre }));
  }

  repondreSaisie(texte: string | null) {
    const d = this.saisie();
    this.saisie.set(null);
    d?.resoudre(texte && texte.trim() ? texte.trim() : null);
  }

  /** Confirmation d'une action importante autre qu'une suppression (clôture…). */
  confirmer(titre: string, texte: string, bouton: string, icone = 'fa-check'): Promise<boolean> {
    return new Promise(resoudre => this.demande.set({ titre, nom: '', texte, bouton, icone, resoudre }));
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
