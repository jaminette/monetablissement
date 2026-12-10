import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Matieres as Donnees } from '../../../core/modeles';

type Etat = { texte: string; classe: string };

@Component({
  selector: 'mt-matieres',
  imports: [FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <button type="button" class="mt-btn" (click)="ouvrir(null)"><i class="fas fa-plus"></i>Nouvelle</button>
  <div class="mt-crumbs"><span class="cur">Matières et coefficients</span></div>
  <label class="mt-search"><span class="mt-sr">Rechercher une matière</span><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Rechercher une matière…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
  <span class="mt-count">{{ visibles().length }}</span>
</div></div>
<main class="mt-page">
  @if (d(); as d) {
    @if (d.matieres.length) {
      <section class="mt-card">
        <div class="mt-card-h">
          <div><h2><i class="fas fa-table-cells"></i>Coefficients par classe</h2>
            <p class="ds">Modifiez une case puis quittez-la : le coefficient est enregistré aussitôt. Sans valeur, le coefficient vaut 1.</p></div>
          <div class="mt-actions"><span class="mt-pill" [class]="etat().classe" aria-live="polite">{{ etat().texte }}</span></div>
        </div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Matière</th>@for (c of d.classes; track c.id) { <th class="c">{{ c.nom }}</th> }<th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
          <tbody>
            @for (m of visibles(); track m.id) {
              <tr>
                <td><div class="mt-t1">{{ m.nom }}</div></td>
                @for (c of d.classes; track c.id) {
                  <td class="c"><input type="number" class="form-control mt-num text-center mx-auto" style="width:72px;min-height:32px;padding:4px 6px"
                    min="0" max="20" step="0.5" [value]="coef(m.id, c.id)" [attr.aria-label]="'Coefficient ' + m.nom + ' en ' + c.nom"
                    (change)="changer(m.id, c.id, $event)"></td>
                }
                <td class="act">
                  <button type="button" class="mt-ib" title="Renommer" aria-label="Renommer" (click)="ouvrir(m)"><i class="fas fa-pen"></i></button>
                  <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(m)"><i class="fas fa-trash"></i></button>
                </td>
              </tr>
            }
          </tbody>
        </table></div>
        @if (!visibles().length) { <div class="mt-empty"><p>Aucune matière ne correspond à cette recherche.</p></div> }
      </section>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-layer-group"></i></div>
        <h3>Aucune matière pour l'instant</h3><p>Ajoutez les matières enseignées, puis fixez leur coefficient dans chaque classe.</p>
        <button type="button" class="mt-btn" (click)="ouvrir(null)"><i class="fas fa-plus"></i>Nouvelle matière</button></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>

@if (edition(); as e) {
  <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="mtMatTitre">
    <div class="modal-dialog modal-dialog-centered"><form class="modal-content" (ngSubmit)="enregistrer()">
      <div class="modal-header"><h2 class="modal-title" id="mtMatTitre">{{ e.id ? 'Renommer la matière' : 'Nouvelle matière' }}</h2>
        <button type="button" class="btn-close" aria-label="Fermer" (click)="edition.set(null)"></button></div>
      <div class="modal-body"><div class="mt-field mb-0"><label for="nomMat">Nom <span class="req">*</span></label>
        <input class="form-control" id="nomMat" name="nom" required maxlength="100" placeholder="Mathématiques, Français…" [(ngModel)]="nom" autofocus></div></div>
      <div class="modal-footer"><button type="button" class="mt-btn2" (click)="edition.set(null)">Annuler</button>
        <button type="submit" class="mt-btn"><i class="fas fa-floppy-disk"></i>Enregistrer</button></div>
    </form></div>
  </div>
  <div class="modal-backdrop show"></div>
}`,
})
export class Matieres {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly q = signal('');
  protected readonly etat = signal<Etat>({ texte: 'Tout est enregistré', classe: '' });
  protected readonly edition = signal<{ id: number | null } | null>(null);
  protected nom = '';
  protected readonly visibles = computed(() => {
    const t = this.q().trim().toLowerCase();
    return (this.d()?.matieres ?? []).filter(m => !t || m.nom.toLowerCase().includes(t));
  });

  constructor() { this.charger(); }

  private charger() {
    this.http.get<Donnees>('/web-api/direction/matieres').subscribe({ next: d => this.d.set(d), error: e => this.retour.erreur(e) });
  }

  protected coef(m: number, c: number): number {
    return this.d()?.coefficients[`${m}-${c}`] ?? 1;
  }

  protected async changer(m: number, c: number, ev: Event) {
    const champ = ev.target as HTMLInputElement;
    const valeur = parseFloat(champ.value);
    if (isNaN(valeur) || valeur < 0 || valeur > 20) { champ.value = String(this.coef(m, c)); return; }
    this.etat.set({ texte: 'Enregistrement…', classe: 'info' });
    try {
      await firstValueFrom(this.http.put(`/web-api/direction/matieres/${m}/classes/${c}/coefficient`, { coefficient: valeur }));
      this.d.update(d => d && { ...d, coefficients: { ...d.coefficients, [`${m}-${c}`]: valeur } });
      this.etat.set({ texte: 'Enregistré', classe: 'ok' });
    } catch (e) {
      champ.value = String(this.coef(m, c));
      this.etat.set({ texte: "Échec de l'enregistrement", classe: 'late' });
      this.retour.erreur(e);
    }
  }

  protected ouvrir(m: { id: number; nom: string } | null) {
    this.nom = m?.nom ?? '';
    this.edition.set({ id: m?.id ?? null });
  }

  protected async enregistrer() {
    const id = this.edition()?.id;
    try {
      await firstValueFrom(id ? this.http.put(`/web-api/direction/matieres/${id}`, { nom: this.nom }) : this.http.post('/web-api/direction/matieres', { nom: this.nom }));
      this.retour.ok(id ? 'Matière renommée.' : 'Matière créée.');
      this.edition.set(null);
      this.charger();
    } catch (e) { this.retour.erreur(e); }
  }

  protected async supprimer(m: { id: number; nom: string }) {
    if (!(await this.retour.confirmerSuppression(m.nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/matieres/${m.id}`));
      this.retour.ok(`Matière « ${m.nom} » supprimée.`);
      this.charger();
    } catch (e) { this.retour.erreur(e); }
  }
}
