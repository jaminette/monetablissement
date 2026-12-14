import { RouterLink } from '@angular/router';
import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { ClasseEnseignant } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { Session } from '../../core/session';

/** Mes classes : une classe à la fois, avec la liste et les coordonnées des élèves. */
@Component({
  selector: 'mt-mes-classes',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Mes classes</span></div>
  @if (liste(); as l) { <span class="mt-count">{{ l.length }} {{ l.length > 1 ? 'classes' : 'classe' }}</span> }
  <label class="mt-search"><span class="mt-sr">Rechercher</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" [placeholder]="'Rechercher ' + libEleve() + '…'" [ngModel]="recherche()" (ngModelChange)="recherche.set($event)"></label>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    @if (!l.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-door-open"></i></div>
        <h3>Aucune classe attribuée</h3><p>La direction ne vous a pas encore attribué de classe.</p></div></section>
    } @else {
      <div class="mt-grid" style="grid-template-columns: 300px minmax(0,1fr)">
        <aside class="mt-stack" style="gap:8px">
          @for (c of l; track c.id) {
            <button type="button" class="mt-kcard text-start" [class.on]="c.id === active()?.id" (click)="choisie.set(c.id)"
                    style="border:1px solid var(--mt-line);cursor:pointer" [attr.aria-pressed]="c.id === active()?.id">
              <div class="top">
                <span class="mt-ico" style="--c:#D9822B"><i class="fas fa-door-open"></i></span>
                <div class="flex-grow-1">
                  <h3 style="font-size:15px">{{ c.nom }}</h3>
                  <div class="mt-t2">{{ c.eleves.length }} {{ c.eleves.length > 1 ? libEleves() : libEleve() }}</div>
                </div>
                @if (c.filiere) { <span class="mt-pill violet">{{ c.filiere }}</span> }
              </div>
            </button>
          }
        </aside>

        @if (active(); as c) {
          <section class="mt-card">
            <div class="mt-card-h">
              <div><h2><i class="fas fa-users"></i><span>{{ c.nom }}</span></h2>
                <p class="ds">{{ c.filiereNom ? c.filiereNom + ' · ' : '' }}{{ c.niveau ? c.niveau + ' · ' : '' }}{{ c.eleves.length }} inscrit(s)</p></div>
              <div class="mt-actions">
                <a class="mt-btn2 sm" routerLink="/enseignant/appel"><i class="fas fa-clipboard-check"></i>Faire l'appel</a>
                <a class="mt-btn sm" routerLink="/enseignant/notes" [queryParams]="{ classe: c.id }"><i class="fas fa-pen-to-square"></i>Notes</a>
              </div>
            </div>
            @if (c.eleves.length) {
              <div class="mt-scroll">
                <table class="mt-table">
                  <thead><tr><th>{{ session.etat()?.libEleve ?? 'Élève' }}</th><th>Adresse e-mail</th><th class="act"></th></tr></thead>
                  <tbody>
                    @for (e of eleves(); track e.id) {
                      <tr>
                        <td><div class="mt-who">
                          @if (e.photo) { <span class="mt-av sm"><img [src]="e.photo" alt=""></span> }
                          @else { <span class="mt-av sm" [class]="'c' + (e.id % 6 + 1)">{{ (e.prenom || '').charAt(0) }}{{ (e.nom || '').charAt(0) }}</span> }
                          <div class="mt-t1">{{ e.prenom }} {{ e.nom }}</div></div></td>
                        <td>@if (e.email) { <a [href]="'mailto:' + e.email">{{ e.email }}</a> }</td>
                        <td class="act">@if (e.email) { <a class="mt-ib" [href]="'mailto:' + e.email" title="Écrire" aria-label="Écrire"><i class="fas fa-envelope"></i></a> }</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              @if (!eleves().length) { <div class="mt-empty"><p class="mb-0">Aucun résultat pour « {{ recherche() }} ».</p></div> }
            } @else {
              <div class="mt-empty"><p class="mb-0">Aucun inscrit dans cette classe pour l'instant.</p></div>
            }
          </section>
        }
      </div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class MesClasses {
  /** Classe à afficher (paramètre « classe » de l'adresse). */
  readonly classe = input<string>();
  protected readonly session = inject(Session);
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly liste = signal<ClasseEnseignant[] | null>(null);
  protected readonly choisie = signal<number | null>(null);
  protected readonly recherche = signal('');
  protected readonly libEleve = computed(() => (this.session.etat()?.libEleve ?? 'Élève').toLowerCase());
  protected readonly libEleves = computed(() => this.libEleve() + 's');

  protected readonly active = computed(() => {
    const l = this.liste() ?? [];
    const id = this.choisie() ?? (this.classe() ? +this.classe()! : null);
    return l.find(c => c.id === id) ?? l[0] ?? null;
  });

  protected readonly eleves = computed(() => {
    const q = this.recherche().trim().toLocaleLowerCase('fr');
    const l = this.active()?.eleves ?? [];
    return q ? l.filter(e => `${e.prenom ?? ''} ${e.nom ?? ''} ${e.email ?? ''}`.toLocaleLowerCase('fr').includes(q)) : l;
  });

  constructor() {
    this.http.get<ClasseEnseignant[]>('/web-api/enseignant/classes').subscribe({
      next: l => this.liste.set(l),
      error: e => { this.liste.set([]); this.retour.erreur(e); },
    });
  }
}
