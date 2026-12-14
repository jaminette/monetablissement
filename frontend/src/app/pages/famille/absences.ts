import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AbsenceFamille, AbsencesFamille } from '../../core/modeles';
import { Retour } from '../../core/retour';
import { FilEnfant, apiEleve } from './outils';

/** Absences et retards (élève, ou enfant du parent, qui peut indiquer le motif d'une absence non justifiée). */
@Component({
  selector: 'mt-absences-famille',
  imports: [DatePipe, FormsModule, FilEnfant],
  host: { '(document:keydown.escape)': 'aJustifier.set(null)' },
  template: `
<div class="mt-control"><div class="in">
  <mt-fil-enfant [espace]="espace()" [eleve]="d()?.eleve ?? null" [titre]="espace() === 'parent' ? 'Absences' : 'Mes absences'" page="absences" />
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <section class="mt-kpis" aria-label="Synthèse">
      <div class="mt-kpi"><span class="ic" style="--c:#B42318"><i class="fas fa-user-xmark"></i></span>
        <span><span class="t">Absences</span><span class="v d-block">{{ v.absences }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#D9822B"><i class="fas fa-clock"></i></span>
        <span><span class="t">Retards</span><span class="v d-block">{{ v.retards }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#1F8F5A"><i class="fas fa-circle-check"></i></span>
        <span><span class="t">Justifiées</span><span class="v d-block">{{ v.justifiees }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#7C5CD6"><i class="fas fa-circle-exclamation"></i></span>
        <span><span class="t">{{ parent() ? 'À justifier' : 'Non justifiées' }}</span><span class="v d-block">{{ v.nonJustifiees }}</span>
          @if (!parent()) { <span class="a">À régulariser auprès de l'établissement</span> }</span></div>
    </section>
    <section class="mt-card">
      <div class="mt-card-h"><h2><i class="fas fa-list"></i>Historique</h2></div>
      @if (v.liste.length) {
        <div class="mt-scroll">
          <table class="mt-table">
            <thead><tr><th>Date</th><th>Type</th><th>Cours</th><th>Motif</th><th>Statut</th>@if (parent()) { <th class="act"></th> }</tr></thead>
            <tbody>
              @for (a of v.liste; track a.id) {
                <tr>
                  <td class="mt-num">{{ a.date ? (a.date | date: 'EEE d MMM yyyy') : '—' }}</td>
                  <td><span class="mt-pill" [class.warn]="a.type === 'LATE'" [class.late]="a.type !== 'LATE'">{{ a.typeLibelle || '—' }}</span></td>
                  <td>{{ a.cours || '—' }}</td>
                  <td class="mt-muted">{{ a.motif || '—' }}</td>
                  <td>@if (a.statut) { <span class="mt-pill" [class.ok]="a.statut === 'JUSTIFIED'" [class.warn]="a.statut === 'PENDING'"
                        [class.late]="a.statut === 'UNJUSTIFIED'">{{ a.statutLibelle }}</span> }</td>
                  @if (parent()) {
                    <td class="act">@if (!a.statut || a.statut === 'UNJUSTIFIED') {
                      <button type="button" class="mt-btn2 sm" (click)="ouvrir(a)">Justifier</button> }</td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <div class="mt-empty"><div class="ic"><i class="fas fa-circle-check"></i></div>
          <h3>Aucune absence</h3><p>Aucune absence ni aucun retard enregistré.</p></div>
      }
    </section>

    @if (aJustifier(); as a) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tJustifier" (click)="aJustifier.set(null)">
        <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
          <form class="modal-content" #fj="ngForm" (ngSubmit)="justifier(fj)">
            <div class="modal-header"><h2 class="modal-title" id="tJustifier">Justifier l'absence</h2>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="aJustifier.set(null)"></button></div>
            <div class="modal-body">
              <p class="mt-muted">{{ a.typeLibelle }} du {{ a.date | date: 'd MMMM yyyy' }}{{ a.cours ? ' · ' + a.cours : '' }}</p>
              <div class="mt-field"><label for="jMotif">Motif</label>
                <input class="form-control" id="jMotif" name="motif" required maxlength="250" placeholder="Maladie, rendez-vous médical…" [(ngModel)]="motif"></div>
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="aJustifier.set(null)">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fj.invalid || envoi()">Envoyer</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else if (erreur()) {
    <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-lock"></i></div><h3>Page indisponible</h3><p>{{ erreur() }}</p></div></section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class AbsencesFamilleComponent {
  readonly espace = input<string>();
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<AbsencesFamille | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly aJustifier = signal<AbsenceFamille | null>(null);
  protected readonly envoi = signal(false);
  protected motif = '';
  protected readonly parent = () => this.espace() === 'parent';

  constructor() {
    effect(() => {
      const url = apiEleve(this.espace(), this.id(), 'absences');
      this.d.set(null);
      this.erreur.set(null);
      this.http.get<AbsencesFamille>(url).subscribe({ next: v => this.d.set(v), error: e => this.erreur.set(e?.error?.message ?? 'Impossible de charger cette page.') });
    });
  }

  protected ouvrir(a: AbsenceFamille) {
    this.motif = '';
    this.aJustifier.set(a);
  }

  protected async justifier(f: NgForm) {
    const a = this.aJustifier();
    if (!a || f.invalid) return;
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.post<AbsencesFamille>(`/web-api/parent/absences/${a.id}/justifier`, { motif: this.motif })));
      this.retour.ok('Absence justifiée.');
      this.aJustifier.set(null);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
