import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { PageDisciplineEns } from '../../core/modeles';
import { Retour } from '../../core/retour';

/** Discipline : l'enseignant signale un incident à la direction et suit la suite donnée à ses signalements. */
@Component({
  selector: 'mt-discipline-enseignant',
  imports: [DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Discipline</span></div></div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Mes signalements</h2></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Date</th><th>Élève</th><th>Nature</th><th>Suite donnée</th></tr></thead>
          <tbody>
            @for (i of v.incidents; track i.id) {
              <tr>
                <td>{{ i.date | date: 'dd/MM/yyyy' }}</td>
                <td><span class="mt-t1">{{ i.eleve }}</span><div class="mt-t2">{{ i.description }}</div></td>
                <td>{{ i.natureLibelle }}</td>
                <td>@if (!i.traite) { <span class="mt-pill warn">À traiter</span> }
                  @else { <span class="mt-pill" [class.late]="i.sanction !== 'SANS_SUITE'">{{ i.sanctionLibelle }}{{ i.detailSanction ? ' · ' + i.detailSanction : '' }}</span> }</td>
              </tr>
            }
          </tbody>
        </table>
        @if (!v.incidents.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun incident signalé.</p></div> }</div>
      </section>
      <aside class="mt-acc-col">
        <form class="mt-card" #f="ngForm" (ngSubmit)="signaler(f)">
          <div class="mt-card-h"><h2>Signaler un incident</h2></div>
          <div class="mt-card-b">
            <div class="mt-field"><label for="sEleve">Élève</label>
              <select class="form-select" id="sEleve" name="eleveId" required [(ngModel)]="s.eleveId">
                <option [ngValue]="null">Choisir…</option>
                @for (e of v.eleves; track e.id) { <option [ngValue]="e.id">{{ e.nom }} ({{ e.classe }})</option> }
              </select>
              @if (!v.eleves.length) { <div class="help">Aucun élève : la direction ne vous a pas encore attribué de cours.</div> }</div>
            <div class="row g-2">
              <div class="col-7 mt-field"><label for="sNature">Nature</label>
                <select class="form-select" id="sNature" name="nature" required [(ngModel)]="s.nature">
                  @for (n of v.natures; track n.code) { <option [value]="n.code">{{ n.libelle }}</option> }</select></div>
              <div class="col-5 mt-field"><label for="sDate">Date</label>
                <input class="form-control" type="date" id="sDate" name="date" [max]="v.aujourdhui" [(ngModel)]="s.date"></div>
            </div>
            <div class="mt-field"><label for="sDesc">Faits</label>
              <textarea class="form-control" id="sDesc" name="description" rows="3" maxlength="1000" required placeholder="Ce qui s'est passé, en quelques lignes" [(ngModel)]="s.description"></textarea></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="f.invalid || envoi()"><i class="fas fa-paper-plane"></i>Transmettre</button>
          </div>
        </form>
        <p class="mt-t2 px-1">La direction décide de la suite (rappel à l'ordre, consigne, avertissement…) et prévient la famille.</p>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class DisciplineEnseignant {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageDisciplineEns | null>(null);
  protected readonly envoi = signal(false);
  protected s = { eleveId: null as number | null, nature: '', date: '', description: '' };

  constructor() {
    this.http.get<PageDisciplineEns>('/web-api/enseignant/discipline').subscribe({
      next: v => { this.d.set(v); this.vider(); },
      error: e => this.retour.erreur(e),
    });
  }

  private vider() {
    const v = this.d();
    this.s = { eleveId: null, nature: v?.natures[0]?.code ?? '', date: v?.aujourdhui ?? '', description: '' };
  }

  protected async signaler(f: NgForm) {
    if (f.invalid) return;
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.post<PageDisciplineEns>('/web-api/enseignant/discipline', { ...this.s, date: this.s.date || null })));
      this.retour.ok('Incident transmis à la direction.');
      f.resetForm();
      this.vider();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
