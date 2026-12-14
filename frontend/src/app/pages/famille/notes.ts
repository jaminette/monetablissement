import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { BulletinFamille } from '../../core/modeles';
import { FilEnfant, apiEleve } from './outils';

/** Notes par période (élève, ou enfant du parent) ; bulletin officiel en PDF une fois la période close. */
@Component({
  selector: 'mt-notes-famille',
  imports: [DecimalPipe, FilEnfant],
  template: `
<div class="mt-control"><div class="in">
  <mt-fil-enfant [espace]="espace()" [eleve]="d()?.eleve ?? null" [titre]="espace() === 'parent' ? 'Notes' : 'Mes notes'" page="notes">
    <button type="button" class="mt-btn2" (click)="imprimer()"><i class="fas fa-print"></i>Imprimer</button>
  </mt-fil-enfant>
  @if (espace() !== 'parent' && d()?.eleve?.classe) { <span class="mt-pill">{{ d()!.eleve.classe }}</span> }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-head">
      <div class="mt-seg" role="tablist" [attr.aria-label]="v.nomPeriode">
        @for (p of v.periodes; track p.ordre) {
          <button type="button" role="tab" [class.on]="ordre() === p.ordre" [attr.aria-selected]="ordre() === p.ordre" (click)="choisi.set(p.ordre)">
            {{ p.libelle }} <b>{{ p.notes.length }}</b></button>
        }
      </div>
    </div>
    @if (periode(); as p) {
      <section class="mt-card">
        @if (p.notes.length) {
          <div class="mt-card-h">
            <div><h2><i class="fas fa-star-half-stroke"></i>{{ p.libelle }}</h2><p class="ds">{{ p.notes.length }} note(s) publiée(s)</p></div>
            <div class="mt-actions">
              @if (p.moyenne !== null) {
                <span class="mt-pill mt-num" [class.ok]="p.moyenne >= 14" [class.info]="p.moyenne >= 10 && p.moyenne < 14" [class.late]="p.moyenne < 10"
                      title="Moyenne simple des notes ; le bulletin officiel applique les coefficients">Moyenne des notes {{ p.moyenne | number: '1.2-2' }} / 20</span>
              }
              @if (p.verrouillee) {
                <a class="mt-btn2 sm" target="_blank" [href]="urlBulletin() + '?periode=' + p.ordre"><i class="fas fa-file-pdf"></i>Bulletin officiel</a>
              } @else { <span class="mt-t2">Bulletin officiel à la clôture du {{ v.nomPeriode }}</span> }
            </div>
          </div>
          <div class="mt-scroll">
            <table class="mt-table">
              <thead><tr><th>Matière</th><th>Évaluation</th><th>Appréciation</th><th class="r">Note</th></tr></thead>
              <tbody>
                @for (n of p.notes; track n.id) {
                  <tr>
                    <td class="mt-t1">{{ n.matiere || '—' }}</td>
                    <td>{{ n.type }}</td>
                    <td class="mt-muted">{{ n.appreciation || '—' }}</td>
                    <td class="r">@if (n.valeur !== null) {
                      <span class="mt-pill mt-num" [class.ok]="n.valeur >= 14" [class.info]="n.valeur >= 10 && n.valeur < 14" [class.late]="n.valeur < 10">{{ n.valeur | number: '1.2-2' }} / 20</span> }</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else {
          <div class="mt-empty"><div class="ic"><i class="fas fa-star-half-stroke"></i></div>
            <h3>Pas encore de notes</h3><p>Les notes apparaissent dès que l'enseignant valide l'évaluation.</p></div>
        }
      </section>
    }
  } @else if (erreur()) {
    <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-lock"></i></div><h3>Page indisponible</h3><p>{{ erreur() }}</p></div></section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class NotesFamille {
  readonly espace = input<string>();
  /** Enfant choisi (espace parent). */
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  protected readonly d = signal<BulletinFamille | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly choisi = signal<number | null>(null);
  protected readonly ordre = computed(() => this.choisi() ?? this.d()?.periodes.find(p => p.courante)?.ordre ?? 1);
  protected readonly periode = computed(() => this.d()?.periodes.find(p => p.ordre === this.ordre()) ?? null);
  protected readonly urlBulletin = computed(() => this.espace() === 'parent' ? `/parent/enfant/${this.id()}/bulletin/pdf` : '/eleve/bulletin/pdf');

  constructor() {
    effect(() => {
      const url = apiEleve(this.espace(), this.id(), 'notes');
      this.d.set(null);
      this.erreur.set(null);
      this.choisi.set(null);
      this.http.get<BulletinFamille>(url).subscribe({ next: v => this.d.set(v), error: e => this.erreur.set(e?.error?.message ?? 'Impossible de charger cette page.') });
    });
  }

  protected imprimer() { window.print(); }
}
