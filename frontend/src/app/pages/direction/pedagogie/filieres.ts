import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Filiere } from '../../../core/modeles';

@Component({
  selector: 'mt-filieres',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="nouvelle" class="mt-btn"><i class="fas fa-plus"></i>Nouvelle</a>
  <div class="mt-crumbs"><span class="cur">Filières</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher une filière</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher : filière, sigle, faculté…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
</div></div>
<main class="mt-page">
  @if (filieres(); as fs) {
    @if (fs.length) {
      <section class="mt-card"><div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Filière</th><th>Faculté / UFR</th><th>Cycle</th><th class="r">Durée</th><th>Classes</th><th class="act"></th></tr></thead>
        <tbody>
          @for (f of visibles(); track f.id) {
            <tr class="click" (click)="router.navigate(['/direction/filieres', f.id])">
              <td><div class="mt-who"><span class="mt-ico" style="--c:#7C5CD6"><i class="fas fa-sitemap"></i></span>
                <div><div class="mt-t1">{{ f.nom }}</div><div class="mt-t2">{{ f.code }}</div></div></div></td>
              <td>{{ f.departement || '—' }}</td>
              <td>@if (f.cycle) { <span class="mt-pill violet">{{ f.cycle }}</span> } @else { <span class="mt-muted">—</span> }</td>
              <td class="r mt-num">{{ f.dureeAnnees ? f.dureeAnnees + ' an' + (f.dureeAnnees > 1 ? 's' : '') : '—' }}</td>
              <td><div class="d-flex flex-wrap gap-1">@for (c of f.classes; track c) { <span class="mt-pill info">{{ c }}</span> } @empty { <span class="mt-muted">Aucune</span> }</div></td>
              <td class="act" (click)="$event.stopPropagation()">
                <a class="mt-ib" [routerLink]="[f.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
                <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(f)"><i class="fas fa-trash"></i></button>
              </td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!visibles().length) { <div class="mt-empty"><p>Aucune filière ne correspond à cette recherche.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-sitemap"></i></div>
        <h3>Aucune filière pour l'instant</h3>
        <p>Ajoutez les filières de l'établissement (Informatique, Gestion, Droit, Série D…), puis rattachez-y vos classes.</p>
        <a routerLink="nouvelle" class="mt-btn"><i class="fas fa-plus"></i>Nouvelle filière</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Filieres {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly filieres = signal<Filiere[] | null>(null);
  protected readonly q = signal('');
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.filieres() ?? []).filter(f => !t || [f.nom, f.code, f.departement, f.cycle].some(x => x?.toLowerCase().includes(t)));
  });

  constructor() { this.charger(); }

  private charger() {
    this.http.get<Filiere[]>('/web-api/direction/filieres').subscribe({ next: f => this.filieres.set(f), error: e => { this.filieres.set([]); this.retour.erreur(e); } });
  }

  protected async supprimer(f: Filiere) {
    if (!(await this.retour.confirmerSuppression(f.nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/filieres/${f.id}`));
      this.retour.ok(`Filière « ${f.nom} » supprimée.`);
      this.charger();
    } catch (e) { this.retour.erreur(e); }
  }
}
