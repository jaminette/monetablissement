import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Parent } from '../../../core/modeles';

@Component({
  selector: 'mt-parents',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="/direction/eleves/nouveau" class="mt-btn" title="Les parents sont créés avec la fiche de leur enfant"><i class="fas fa-plus"></i>Inscrire un élève</a>
  <div class="mt-crumbs"><span class="cur">Parents</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher un parent</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : nom, e-mail, enfant…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    @if (l.length) {
      <div class="mt-head"><div class="mt-seg" role="group" aria-label="Filtrer par enfants rattachés">
        <button type="button" [class.on]="seg() === ''" (click)="seg.set('')" [attr.aria-pressed]="seg() === ''">Tous <b>{{ l.length }}</b></button>
        <button type="button" [class.on]="seg() === 'oui'" (click)="seg.set('oui')" [attr.aria-pressed]="seg() === 'oui'">Avec enfant <b>{{ avecEnfant() }}</b></button>
        <button type="button" [class.on]="seg() === 'non'" (click)="seg.set('non')" [attr.aria-pressed]="seg() === 'non'">Sans enfant <b>{{ l.length - avecEnfant() }}</b></button>
      </div></div>
      <section class="mt-card"><div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Parent</th><th>Enfants</th><th>Téléphone</th><th>Ville</th><th>Compte bancaire</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
        <tbody>
          @for (p of visibles(); track p.id) {
            <tr class="click" (click)="router.navigate(['/direction/parents', p.id])">
              <td><div class="mt-who"><span class="mt-av sm" [class]="'c' + ((p.id ?? 0) % 6 + 1)">{{ (p.prenom || '').charAt(0) }}{{ (p.nom || '').charAt(0) }}</span>
                <div><div class="mt-t1">{{ p.prenom }} {{ p.nom }}</div><div class="mt-t2">{{ p.email }}</div></div></div></td>
              <td><div class="d-flex flex-wrap gap-1">@for (e of p.enfants; track e.id) { <span class="mt-pill info">{{ e.prenom }}{{ e.classe ? ' · ' + e.classe : '' }}</span> }
                @empty { <span class="mt-pill warn">Aucun enfant</span> }</div></td>
              <td class="mt-num">{{ p.telephone || '—' }}</td>
              <td>{{ p.ville || '—' }}</td>
              <td>@if (p.compteBancaireActif) { <span class="mt-pill ok"><i class="fas fa-check"></i>Actif</span> } @else { <span class="mt-pill">Non ouvert</span> }</td>
              <td class="act" (click)="$event.stopPropagation()">
                <a class="mt-ib" [routerLink]="[p.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
                <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(p)"><i class="fas fa-trash"></i></button></td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!visibles().length) { <div class="mt-empty"><div class="ic"><i class="fas fa-magnifying-glass"></i></div><h3>Aucun résultat</h3><p>Aucun parent ne correspond à cette recherche.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-people-roof"></i></div>
        <h3>Aucun parent pour l'instant</h3><p>Le compte parent est créé en même temps que l'inscription de l'enfant.</p>
        <a routerLink="/direction/eleves/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Inscrire un élève</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Parents {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly liste = signal<Parent[] | null>(null);
  protected readonly q = signal('');
  protected readonly seg = signal<'' | 'oui' | 'non'>('');
  protected readonly avecEnfant = computed(() => (this.liste() ?? []).filter(p => p.enfants.length).length);
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.liste() ?? []).filter(p => (this.seg() === '' || (this.seg() === 'oui') === p.enfants.length > 0)
      && (!t || [p.prenom, p.nom, p.email, p.telephone, p.ville, ...p.enfants.map(e => `${e.prenom} ${e.nom}`)].some(x => x?.toLowerCase().includes(t))));
  });

  constructor() { this.charger(); }

  private charger() {
    this.http.get<Parent[]>('/web-api/direction/parents').subscribe({ next: l => this.liste.set(l), error: e => { this.liste.set([]); this.retour.erreur(e); } });
  }

  protected async supprimer(p: Parent) {
    const nom = `${p.prenom} ${p.nom}`;
    if (!(await this.retour.confirmerSuppression(nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/parents/${p.id}`));
      this.retour.ok(`${nom} a été supprimé.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
