import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { MontantPipe } from '../../core/montant';
import { Formule } from './modeles';

/** Formules d'abonnement à prix fixe (prix mensuel ; trimestriel = 3 mois, annuel = 12 mois). */
@Component({
  selector: 'mt-plateforme-formules',
  imports: [FormsModule, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <button type="button" class="mt-btn" (click)="editer(null)"><i class="fas fa-plus"></i>Nouvelle formule</button>
  <div class="mt-crumbs"><span class="cur">Formules d'abonnement</span></div>
</div></div>
<main class="mt-page">
  @if (liste(); as l) {
    <section class="mt-card">
      @if (l.length) {
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Formule</th><th class="mt-num">Mensuel</th><th class="mt-num">Trimestriel</th><th class="mt-num">Annuel</th>
            <th class="mt-num">Abonnés</th><th>État</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
          <tbody>
            @for (f of l; track f.id) {
              <tr class="click" (click)="editer(f)">
                <td><div class="mt-t1">{{ f.nom }}</div>@if (f.description) { <div class="mt-t2">{{ f.description }}</div> }</td>
                <td class="mt-num">{{ f.prixMensuel | montant: 'FCFA' }}</td>
                <td class="mt-num">{{ f.prixMensuel * 3 | montant: 'FCFA' }}</td>
                <td class="mt-num">{{ f.prixMensuel * 12 | montant: 'FCFA' }}</td>
                <td class="mt-num">{{ f.abonnes }}</td>
                <td><span class="mt-pill" [class.ok]="f.active">{{ f.active ? 'Proposée' : 'Retirée' }}</span></td>
                <td class="act"><button type="button" class="mt-ib" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></button></td>
              </tr>
            }
          </tbody>
        </table></div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-tags"></i></div><h3>Aucune formule</h3>
          <p>Créez vos formules à prix fixe (par exemple Essentiel, Standard, Premium) pour abonner les établissements.</p>
          <button type="button" class="mt-btn" (click)="editer(null)"><i class="fas fa-plus"></i>Nouvelle formule</button></div>
      }
    </section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
@if (saisie(); as s) {
  <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tFormule" (click)="saisie.set(null)">
    <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
      <form class="modal-content" #ff="ngForm" (ngSubmit)="enregistrer()">
        <div class="modal-header"><h2 class="modal-title" id="tFormule">{{ s.id ? 'Modifier la formule' : 'Nouvelle formule' }}</h2>
          <button type="button" class="btn-close" aria-label="Fermer" (click)="saisie.set(null)"></button></div>
        <div class="modal-body mt-stack" style="gap:6px">
          <div class="mt-field"><label for="fNom">Nom <span class="req">*</span></label>
            <input class="form-control" id="fNom" name="nom" required maxlength="80" placeholder="Standard" [(ngModel)]="s.nom"></div>
          <div class="mt-field"><label for="fPrix">Prix par mois (FCFA) <span class="req">*</span></label>
            <input type="number" class="form-control mt-num" id="fPrix" name="prixMensuel" required min="0" step="500" [(ngModel)]="s.prixMensuel"></div>
          <div class="mt-field"><label for="fDesc">Description</label>
            <input class="form-control" id="fDesc" name="description" maxlength="500" placeholder="Jusqu'à 500 élèves, support par e-mail…" [(ngModel)]="s.description"></div>
          <div class="form-check mt-2"><input class="form-check-input" type="checkbox" id="fActive" name="active" [(ngModel)]="s.active">
            <label class="form-check-label" for="fActive">Proposée pour les nouveaux abonnements</label></div>
          <p class="mt-t2 mb-0 mt-2">Un changement de prix vaut pour les prochaines factures ; les factures déjà émises ne changent pas.</p>
        </div>
        <div class="modal-footer"><button type="button" class="mt-btn2" (click)="saisie.set(null)">Annuler</button>
          <button type="submit" class="mt-btn" [disabled]="ff.invalid || envoi()"><i class="fas fa-check"></i>Enregistrer</button></div>
      </form>
    </div>
  </div>
  <div class="modal-backdrop show"></div>
}`,
})
export class FormulesPlateforme {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly liste = signal<Formule[] | null>(null);
  protected readonly saisie = signal<{ id: number | null; nom: string; prixMensuel: number | null; description: string; active: boolean } | null>(null);
  protected readonly envoi = signal(false);

  constructor() { this.charger(); }

  private async charger() {
    try { this.liste.set(await firstValueFrom(this.http.get<Formule[]>('/web-api/plateforme/formules'))); }
    catch (err) { this.liste.set([]); this.retour.erreur(err); }
  }

  protected editer(f: Formule | null) {
    this.saisie.set(f ? { id: f.id, nom: f.nom, prixMensuel: f.prixMensuel, description: f.description ?? '', active: f.active }
      : { id: null, nom: '', prixMensuel: null, description: '', active: true });
  }

  protected async enregistrer() {
    const s = this.saisie();
    if (!s) return;
    this.envoi.set(true);
    try {
      const corps = { nom: s.nom, prixMensuel: s.prixMensuel, description: s.description, active: s.active };
      await firstValueFrom(s.id ? this.http.put(`/web-api/plateforme/formules/${s.id}`, corps) : this.http.post('/web-api/plateforme/formules', corps));
      this.retour.ok(`Formule « ${s.nom} » enregistrée.`);
      this.saisie.set(null);
      await this.charger();
    } catch (err) { this.retour.erreur(err); } finally { this.envoi.set(false); }
  }
}
