import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Filiere } from '../../../core/modeles';

const CYCLES = ['Licence', 'Master', 'Doctorat', 'BTS', 'DUT', 'Cycle ingénieur', 'CAP', 'Série'];

@Component({
  selector: 'mt-filiere-form',
  imports: [FormsModule, RouterLink],
  template: `
<form (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/filieres">Filières</a><span class="sep">/</span><span class="cur">{{ id() ? f.nom || 'Filière' : 'Nouvelle' }}</span></div>
  <div class="mt-actions ms-auto">
    <a routerLink="/direction/filieres" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="occupe()"><i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : 'Créer la filière' }}</button>
  </div>
</div></div>
<main class="mt-page">
  <div class="mt-sheet" style="max-width:860px">
    <div class="mt-sheet-title"><span class="mt-av" style="background:#7C5CD6"><i class="fas fa-sitemap"></i></span>
      <div><div class="mt-k">Filière</div><h1>{{ id() ? f.nom : 'Nouvelle filière' }}</h1></div></div>
    <section class="mt-section">
      <div class="mt-fields">
        <div class="mt-field"><label for="nom">Nom <span class="req">*</span></label>
          <input class="form-control" id="nom" name="nom" required maxlength="150" placeholder="Informatique, Gestion, Droit, Série D…" [(ngModel)]="f.nom"></div>
        <div class="mt-field"><label for="code">Sigle</label>
          <input class="form-control" id="code" name="code" maxlength="20" placeholder="INFO" [(ngModel)]="f.code"></div>
        <div class="mt-field"><label for="departement">Faculté / UFR</label>
          <input class="form-control" id="departement" name="departement" placeholder="UFR Sciences et technologies" [(ngModel)]="f.departement"></div>
        <div class="mt-field"><label for="cycle">Cycle</label>
          <input class="form-control" id="cycle" name="cycle" list="cycles" placeholder="Licence" [(ngModel)]="f.cycle">
          <datalist id="cycles">@for (c of cycles; track c) { <option [value]="c"></option> }</datalist></div>
        <div class="mt-field"><label for="duree">Durée (années)</label>
          <input type="number" min="1" max="10" class="form-control mt-num" id="duree" name="duree" [(ngModel)]="f.dureeAnnees"></div>
        <div class="mt-field full"><label for="description">Description</label>
          <textarea class="form-control" id="description" name="description" rows="3" maxlength="1000" placeholder="Débouchés, spécialités, conditions d'admission…" [(ngModel)]="f.description"></textarea></div>
      </div>
    </section>
    @if (id()) {
      <section class="mt-section"><h3><i class="fas fa-door-open"></i>Classes de la filière</h3>
        @if (f.classes.length) { <div class="d-flex flex-wrap gap-2">@for (c of f.classes; track c) { <span class="mt-pill info">{{ c }}</span> }</div> }
        @else { <p class="mt-muted mb-0">Aucune classe : créez-en une depuis Scolarité › Classes en choisissant cette filière.</p> }
      </section>
    }
  </div>
</main>
</form>`,
})
export class FiliereForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly cycles = CYCLES;
  protected readonly occupe = signal(false);
  protected f: Filiere = { id: null, nom: '', code: null, departement: null, cycle: null, dureeAnnees: null, description: null, classes: [] };

  async ngOnInit() {
    const id = Number(this.id());
    if (!id) return;
    try {
      this.f = await firstValueFrom(this.http.get<Filiere>(`/web-api/direction/filieres/${id}`));
    } catch (e) {
      this.retour.erreur(e);
      this.router.navigateByUrl('/direction/filieres');
    }
  }

  protected async enregistrer() {
    this.occupe.set(true);
    try {
      const id = Number(this.id());
      await firstValueFrom(id ? this.http.put(`/web-api/direction/filieres/${id}`, this.f) : this.http.post('/web-api/direction/filieres', this.f));
      this.retour.ok(id ? 'Filière enregistrée.' : 'Filière créée.');
      this.router.navigateByUrl('/direction/filieres');
    } catch (e) { this.retour.erreur(e); } finally { this.occupe.set(false); }
  }
}
