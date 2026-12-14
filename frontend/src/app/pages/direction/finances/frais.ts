import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { Frais } from '../../../core/modeles';

/** Grille des frais de l'année (scolarité, inscription, services) et leurs tranches. */
@Component({
  selector: 'mt-frais',
  imports: [DatePipe, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouveau frais</a>
  <div class="mt-crumbs"><a routerLink="/direction/scolarite">Scolarité</a><span class="sep">/</span><span class="cur">Frais de l'année</span></div>
  @if (annee()) { <span class="mt-count">{{ annee() }}</span> }
  @if (liste()?.length === 0) {
    <div class="mt-actions" style="margin-left:auto"><button type="button" class="mt-btn2" [disabled]="envoi()" (click)="copier()"><i class="fas fa-copy"></i>Reprendre l'année précédente</button></div>
  }
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    <section class="mt-card">
      <div class="mt-card-h"><h2>Grille des frais</h2>
        <span class="mt-t2 ms-auto">Un frais « pour tous » s'applique à chaque élève inscrit ; un frais facultatif (cantine, transport…) seulement aux élèves abonnés depuis leur fiche.</span></div>
      @if (l.length) {
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Frais</th><th>Type</th><th>Classe</th><th>Concerne</th><th class="r">Montant</th><th>Tranches</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
          <tbody>@for (f of l; track f.id) {
            <tr>
              <td class="mt-t1"><a [routerLink]="[f.id]">{{ f.libelle }}</a></td><td>{{ f.typeLibelle }}</td><td>{{ f.classe || 'Toutes' }}</td>
              <td><span class="mt-pill" [class.info]="f.obligatoire">{{ f.obligatoire ? 'Tous les élèves' : 'Abonnés seulement' }}</span></td>
              <td class="r mt-num mt-t1">{{ f.montant | montant }}</td>
              <td class="mt-t2">@for (t of f.tranches; track $index) { {{ t.libelle }} : {{ t.montant | montant }} avant le {{ t.dateLimite | date: 'dd/MM/yyyy' }}@if (!$last) { · } }</td>
              <td class="act" style="white-space:nowrap">
                <a class="mt-ib" [routerLink]="[f.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
                <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(f)"><i class="fas fa-trash"></i></button></td>
            </tr>
          }</tbody>
        </table></div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-coins"></i></div><h3>Aucun frais défini</h3>
          <p>Commencez par la scolarité et l'inscription, en une ou plusieurs tranches.</p>
          <a routerLink="nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouveau frais</a></div>
      }
    </section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class FraisListe {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly liste = signal<Frais[] | null>(null);
  protected readonly annee = signal('');
  protected readonly envoi = signal(false);

  constructor() { this.charger(); }

  private charger() {
    this.http.get<{ annee: string; frais: Frais[] }>('/web-api/direction/scolarite/frais').subscribe({
      next: d => { this.annee.set(d.annee); this.liste.set(d.frais); },
      error: e => { this.liste.set([]); this.retour.erreur(e); },
    });
  }

  protected async copier() {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ n: number }>('/web-api/direction/scolarite/frais/copier', {}));
      this.retour.ok(`${r.n} frais repris de l'année précédente. Vérifiez les montants et les dates.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async supprimer(f: Frais) {
    if (!(await this.retour.confirmerSuppression(f.libelle, 'Les échéances de ce frais disparaissent des situations des familles.'))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/scolarite/frais/${f.id}`));
      this.retour.ok(`Le frais « ${f.libelle} » a été supprimé.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
