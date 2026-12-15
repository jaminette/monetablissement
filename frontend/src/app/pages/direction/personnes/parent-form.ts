import { MotDePasseProvisoire } from '../../../partage/mot-de-passe-provisoire';
import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Parent } from '../../../core/modeles';
import { ChampsIdentite } from '../../../partage/champs-personne';

@Component({
  selector: 'mt-parent-form',
  imports: [FormsModule, RouterLink, ChampsIdentite, MotDePasseProvisoire],
  template: `
<form (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/parents">Parents</a><span class="sep">/</span><span class="cur">{{ titre() }}</span></div>
  <div class="mt-actions ms-auto">
    @if (p && id()) { <mt-mot-de-passe-provisoire [compte]="id()!" [nom]="p.prenom + ' ' + p.nom" /> }
    <a routerLink="/direction/parents" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="occupe() || !p"><i class="fas fa-floppy-disk"></i>Enregistrer</button></div>
</div></div>
<main class="mt-page">
  @if (p) {
    <div class="mt-sheet">
      <div class="mt-sheet-title"><span class="mt-av" style="background:#7C5CD6"><i class="fas fa-people-roof"></i></span>
        <div><div class="mt-k">Parent</div><h1>{{ titre() }}</h1></div></div>
      <section class="mt-section"><h3><i class="fas fa-children"></i>Enfants</h3>
        <div class="d-flex flex-wrap gap-2">@for (e of p.enfants; track e.id) {
          <a class="mt-pill info" [routerLink]="['/direction/eleves', e.id]">{{ e.prenom }} {{ e.nom }}{{ e.classe ? ' · ' + e.classe : '' }}</a>
        } @empty { <span class="mt-muted">Aucun enfant rattaché.</span> }</div></section>
      <mt-champs-identite [p]="p" />
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
</form>`,
})
export class ParentForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected p: Parent | null = null;
  protected readonly titre = signal('Parent');
  protected readonly occupe = signal(false);

  async ngOnInit() {
    try {
      this.p = await firstValueFrom(this.http.get<Parent>(`/web-api/direction/parents/${this.id()}`));
      this.titre.set(`${this.p.prenom} ${this.p.nom}`);
    } catch (err) {
      this.retour.erreur(err);
      this.router.navigateByUrl('/direction/parents');
    }
  }

  protected async enregistrer() {
    this.occupe.set(true);
    try {
      await firstValueFrom(this.http.put(`/web-api/direction/parents/${this.id()}`, this.p));
      this.retour.ok('Parent enregistré.');
      this.router.navigateByUrl('/direction/parents');
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }
}
