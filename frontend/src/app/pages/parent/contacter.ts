import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ContactEnseignant } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { initiales } from '../famille/outils';

/** Contacter l'école : les enseignants des enfants, à qui écrire par e-mail ou demander un rendez-vous. */
@Component({
  selector: 'mt-contacter',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Contacter l'établissement</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher un enseignant…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <a routerLink="/parent/rendez-vous" class="mt-btn"><i class="fas fa-calendar-plus"></i>Demander un rendez-vous</a>
</div></div>
<main class="mt-page">
  <div class="mt-alert"><i class="fas fa-circle-info"></i><div>Écrivez directement à un enseignant par e-mail, ou demandez un rendez-vous pour le rencontrer.</div></div>
  @if (l(); as v) {
    @if (v.length) {
      <section class="mt-card">
        <div class="mt-scroll">
          <table class="mt-table">
            <thead><tr><th>Enseignant</th><th>Spécialité</th><th>Enseigne à</th><th>Adresse e-mail</th><th class="act"></th></tr></thead>
            <tbody>
              @for (e of visibles(); track e.id) {
                <tr>
                  <td><div class="mt-who"><span class="mt-av sm" [class]="'mt-av sm c' + (e.id % 6 + 1)">{{ ini(e) }}</span><div class="mt-t1">{{ e.prenom }} {{ e.nom }}</div></div></td>
                  <td>{{ e.specialite || '—' }}</td>
                  <td>{{ e.enfants.length ? e.enfants.join(', ') : '—' }}</td>
                  <td>@if (e.email) { <a [href]="'mailto:' + e.email">{{ e.email }}</a> }</td>
                  <td class="act">@if (e.email) { <a class="mt-btn2 sm" [href]="'mailto:' + e.email"><i class="fas fa-envelope"></i>Écrire</a> }</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        @if (!visibles().length) { <div class="mt-empty"><p class="mb-0">Aucun enseignant ne correspond.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-envelope"></i></div><h3>Aucun enseignant</h3>
        <p>L'établissement n'a pas encore enregistré d'enseignant.</p></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class ContacterParent {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly l = signal<ContactEnseignant[] | null>(null);
  protected readonly q = signal('');
  protected readonly visibles = computed(() => {
    const q = this.q().trim().toLocaleLowerCase('fr');
    return (this.l() ?? []).filter(e => !q || `${e.prenom} ${e.nom} ${e.specialite ?? ''} ${e.email ?? ''}`.toLocaleLowerCase('fr').includes(q));
  });

  constructor() {
    this.http.get<ContactEnseignant[]>('/web-api/parent/contacts').subscribe({ next: v => this.l.set(v), error: e => this.retour.erreur(e) });
  }

  protected ini(e: ContactEnseignant) { return initiales(e.prenom, e.nom); }
}
