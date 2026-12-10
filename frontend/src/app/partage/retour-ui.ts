import { Component, inject } from '@angular/core';
import { Retour } from '../core/retour';

/** Bandeau de message (en haut de page) et fenêtre de confirmation. */
@Component({
  selector: 'mt-retour',
  host: { '(document:keydown.escape)': 'retour.demande() && retour.repondre(false)' },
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
          <p class="mb-2">Voulez-vous vraiment supprimer <b>{{ d.nom }}</b> ?</p>
          @if (d.detail) { <p class="mt-t2">{{ d.detail }}</p> }
          <div class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i><div>Action irréversible.</div></div>
        </div>
        <div class="modal-footer">
          <button type="button" class="mt-btn2" (click)="retour.repondre(false)">Annuler</button>
          <button type="button" class="mt-btn danger" (click)="retour.repondre(true)" autofocus><i class="fas fa-trash"></i>{{ d.bouton }}</button>
        </div>
      </div>
    </div>
  </div>
  <div class="modal-backdrop show"></div>
}`,
})
export class RetourUi {
  protected readonly retour = inject(Retour);
}
