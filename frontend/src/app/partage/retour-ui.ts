import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Retour } from '../core/retour';

/** Bandeau de message (en haut de page) et fenêtre de confirmation. */
@Component({
  selector: 'mt-retour',
  imports: [FormsModule],
  host: { '(document:keydown.escape)': 'retour.demande() ? retour.repondre(false) : retour.saisie() && retour.repondreSaisie(null)' },
  template: `
@if (retour.message(); as m) {
  <div class="mt-flash-fixe">
    <div class="mt-alert" [class.ok]="m.type === 'ok'" [class.late]="m.type === 'erreur'" [attr.role]="m.type === 'ok' ? 'status' : 'alert'">
      <i class="fas" [class.fa-circle-check]="m.type === 'ok'" [class.fa-triangle-exclamation]="m.type === 'erreur'"></i>
      <div class="flex-grow-1">{{ m.texte }}</div>
      <button type="button" class="btn-close btn-sm" aria-label="Fermer" (click)="retour.effacer()"></button>
    </div>
  </div>
}
@if (retour.demande(); as d) {
  <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="mtConfTitre" (click)="retour.repondre(false)">
    <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
      <div class="modal-content">
        <div class="modal-header"><h2 class="modal-title" id="mtConfTitre">{{ d.titre }}</h2>
          <button type="button" class="btn-close" aria-label="Fermer" (click)="retour.repondre(false)"></button></div>
        <div class="modal-body">
          @if (d.texte) { <p class="mb-2">{{ d.texte }}</p> }
          @else { <p class="mb-2">Voulez-vous vraiment supprimer <b>{{ d.nom }}</b> ?</p> }
          @if (d.detail) { <p class="mt-t2">{{ d.detail }}</p> }
          <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>Action irréversible.</div></div>
        </div>
        <div class="modal-footer">
          <button type="button" class="mt-btn2" (click)="retour.repondre(false)">Annuler</button>
          <button type="button" class="mt-btn danger" (click)="retour.repondre(true)" autofocus><i class="fas" [class]="d.icone || 'fa-trash'"></i>{{ d.bouton }}</button>
        </div>
      </div>
    </div>
  </div>
  <div class="modal-backdrop show"></div>
}
@if (retour.saisie(); as d) {
  <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="mtSaisieTitre" (click)="retour.repondreSaisie(null)">
    <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
      <form class="modal-content" (ngSubmit)="(d.facultatif || texte.trim()) && retour.repondreSaisie(texte); texte = ''">
        <div class="modal-header"><h2 class="modal-title" id="mtSaisieTitre">{{ d.titre }}</h2>
          <button type="button" class="btn-close" aria-label="Fermer" (click)="retour.repondreSaisie(null); texte = ''"></button></div>
        <div class="modal-body">
          <p class="mb-3">{{ d.question }}</p>
          <div class="mt-field mb-0"><label for="mtSaisie">{{ d.libelle }}</label>
            <input class="form-control" id="mtSaisie" name="texte" maxlength="200" [required]="!d.facultatif" autofocus [(ngModel)]="texte"></div>
        </div>
        <div class="modal-footer">
          <button type="button" class="mt-btn2" (click)="retour.repondreSaisie(null); texte = ''">Annuler</button>
          <button type="submit" class="mt-btn" [class.danger]="!d.facultatif" [disabled]="!d.facultatif && !texte.trim()">{{ d.bouton }}</button>
        </div>
      </form>
    </div>
  </div>
  <div class="modal-backdrop show"></div>
}`,
})
export class RetourUi {
  protected readonly retour = inject(Retour);
  protected texte = '';
}
