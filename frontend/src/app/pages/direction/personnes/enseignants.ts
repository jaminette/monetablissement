import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Enseignant } from '../../../core/modeles';

@Component({
  selector: 'mt-enseignants',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouveau</a>
  <div class="mt-crumbs"><span class="cur">Enseignants</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher un enseignant</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : nom, matière, classe…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    @if (l.length) {
      <div class="mt-head"><div class="mt-seg" role="group" aria-label="Filtrer par compte bancaire">
        <button type="button" [class.on]="seg() === ''" (click)="seg.set('')" [attr.aria-pressed]="seg() === ''">Tous <b>{{ l.length }}</b></button>
        <button type="button" [class.on]="seg() === 'oui'" (click)="seg.set('oui')" [attr.aria-pressed]="seg() === 'oui'">Compte actif <b>{{ avecCompte() }}</b></button>
        <button type="button" [class.on]="seg() === 'non'" (click)="seg.set('non')" [attr.aria-pressed]="seg() === 'non'">Sans compte <b>{{ l.length - avecCompte() }}</b></button>
      </div></div>
      <section class="mt-card"><div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Enseignant</th><th>Spécialité</th><th>Matières</th><th>Classes</th><th>Téléphone</th><th>Compte bancaire</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
        <tbody>
          @for (e of visibles(); track e.id) {
            <tr class="click" (click)="router.navigate(['/direction/enseignants', e.id])">
              <td><div class="mt-who"><span class="mt-av sm" [class]="'c' + ((e.id ?? 0) % 6 + 1)">
                @if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ (e.prenom || '').charAt(0) }}{{ (e.nom || '').charAt(0) }} }</span>
                <div><div class="mt-t1">{{ e.prenom }} {{ e.nom }}</div><div class="mt-t2">{{ e.email }}</div></div></div></td>
              <td>{{ e.specialite || '—' }}</td>
              <td><div class="d-flex flex-wrap gap-1">@for (m of e.matieres; track m.id) { <span class="mt-pill violet">{{ m.nom }}</span> } @empty { <span class="mt-muted">—</span> }</div></td>
              <td><div class="d-flex flex-wrap gap-1">@for (c of e.classes; track c.id) { <span class="mt-pill info">{{ c.nom }}</span> } @empty { <span class="mt-muted">—</span> }</div></td>
              <td class="mt-num">{{ e.telephone || '—' }}</td>
              <td>@if (e.compteBancaireActif) { <span class="mt-pill ok"><i class="fas fa-check"></i>Actif</span> } @else { <span class="mt-pill">Non ouvert</span> }</td>
              <td class="act" (click)="$event.stopPropagation()">
                <a class="mt-ib" [routerLink]="[e.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
                <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(e)"><i class="fas fa-trash"></i></button></td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!visibles().length) { <div class="mt-empty"><div class="ic"><i class="fas fa-magnifying-glass"></i></div><h3>Aucun résultat</h3><p>Aucun enseignant ne correspond à cette recherche.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-chalkboard-user"></i></div>
        <h3>Aucun enseignant pour l'instant</h3><p>Ajoutez vos enseignants pour leur attribuer des classes, des matières et un compte salaire.</p>
        <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel enseignant</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Enseignants {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly liste = signal<Enseignant[] | null>(null);
  protected readonly q = signal('');
  protected readonly seg = signal<'' | 'oui' | 'non'>('');
  protected readonly avecCompte = computed(() => (this.liste() ?? []).filter(e => e.compteBancaireActif).length);
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.liste() ?? []).filter(e => (this.seg() === '' || (this.seg() === 'oui') === !!e.compteBancaireActif)
      && (!t || [e.prenom, e.nom, e.email, e.specialite, ...e.matieres.map(m => m.nom), ...e.classes.map(c => c.nom)].some(x => x?.toLowerCase().includes(t))));
  });

  constructor() { this.charger(); }

  private charger() {
    this.http.get<Enseignant[]>('/web-api/direction/enseignants').subscribe({ next: l => this.liste.set(l), error: e => { this.liste.set([]); this.retour.erreur(e); } });
  }

  protected async supprimer(e: Enseignant) {
    const nom = `${e.prenom} ${e.nom}`;
    if (!(await this.retour.confirmerSuppression(nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/enseignants/${e.id}`));
      this.retour.ok(`${nom} a été supprimé.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
