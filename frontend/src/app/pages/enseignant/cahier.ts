import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { PageCahier, SeanceEns } from '../../core/modeles';
import { Retour } from '../../core/retour';

/** Cahier de textes de l'enseignant : saisie d'une séance (fait en classe, travail à faire) et dernières séances. */
@Component({
  selector: 'mt-cahier-enseignant',
  imports: [DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in"><div class="mt-crumbs"><span class="cur">Cahier de textes</span></div></div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (!v.enseignements.length) {
      <div class="mt-empty mt-card"><div class="ic"><i class="fas fa-book"></i></div>
        <h3>Aucun cours attribué</h3><p>Le cahier de textes se remplit pour les classes et matières de votre emploi du temps.</p></div>
    } @else {
      <div class="mt-acc-grille">
        <form class="mt-card mt-acc-col" style="min-width:0" #f="ngForm" (ngSubmit)="enregistrer(f)">
          <div class="mt-card-h"><h2>{{ edition() ? 'Modifier la séance' : 'Nouvelle séance' }}</h2>
            @if (edition()) { <button type="button" class="mt-btn2 sm ms-auto" (click)="nouvelle()">Annuler</button> }</div>
          <div class="mt-card-b">
            <div class="row g-3">
              <div class="col-sm-8 mt-field mb-0"><label for="ens">Classe et matière</label>
                <select class="form-select" id="ens" name="enseignement" required [(ngModel)]="s.enseignement">
                  @for (e of v.enseignements; track e.cle) { <option [value]="e.cle">{{ e.classe }} – {{ e.matiere }}</option> }
                </select></div>
              <div class="col-sm-4 mt-field mb-0"><label for="date">Date de la séance</label>
                <input class="form-control" type="date" id="date" name="date" required [(ngModel)]="s.date"></div>
              <div class="col-12 mt-field mb-0"><label for="contenu">Fait en classe</label>
                <textarea class="form-control" id="contenu" name="contenu" rows="3" maxlength="2000" placeholder="Titre de la leçon, notions vues, exercices corrigés…" [(ngModel)]="s.contenu"></textarea></div>
              <div class="col-sm-8 mt-field mb-0"><label for="travail">Travail à faire</label>
                <textarea class="form-control" id="travail" name="travail" rows="3" maxlength="2000" placeholder="Exercices, leçon à apprendre… (facultatif)" [(ngModel)]="s.travail"></textarea></div>
              <div class="col-sm-4 mt-field mb-0"><label for="pourLe">Pour le @if (s.travail.trim()) { <span class="req">*</span> }</label>
                <input class="form-control" type="date" id="pourLe" name="pourLe" [required]="!!s.travail.trim()" [min]="s.date" [(ngModel)]="s.pourLe"></div>
            </div>
            <p class="mt-t2 mt-3 mb-0">Les élèves de la classe sont prévenus du travail à faire, qui apparaît aussi dans l'espace des parents.</p>
          </div>
          <div class="mt-card-b d-flex justify-content-end" style="border-top:1px solid var(--mt-line)">
            <button class="mt-btn" type="submit" [disabled]="f.invalid || envoi()">
              @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-check"></i> }Enregistrer</button></div>
        </form>

        <section class="mt-card mt-acc-col">
          <div class="mt-card-h"><h2>Mes dernières séances</h2></div>
          <ul class="mt-devoirs" style="padding:0 20px 8px">
            @for (x of v.seances; track x.id) {
              <li>
                <div class="d-flex gap-2 align-items-start">
                  <div class="flex-grow-1" style="min-width:0">
                    <div class="qd">{{ x.date | date: 'dd/MM/yyyy' }} · {{ x.classe }}</div>
                    <div class="mat">{{ x.matiere }}</div>
                    @if (x.contenu) { <div class="txt">{{ x.contenu }}</div> }
                    @if (x.travail) { <div class="txt"><b>À faire{{ x.pourLe ? ' pour le ' + (x.pourLe | date: 'dd/MM') : '' }} : </b><span>{{ x.travail }}</span></div> }
                  </div>
                  <button type="button" class="mt-btn2 sm" (click)="modifier(x)"><i class="fas fa-pen"></i><span class="mt-sr">Modifier</span></button>
                  <button type="button" class="mt-btn2 sm" (click)="supprimer(x)"><i class="fas fa-trash"></i><span class="mt-sr">Supprimer</span></button>
                </div>
              </li>
            }
          </ul>
          @if (!v.seances.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune séance saisie.</p></div> }
        </section>
      </div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class CahierEnseignant {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageCahier | null>(null);
  protected readonly edition = signal<number | null>(null);
  protected readonly envoi = signal(false);
  protected s = { enseignement: '', date: '', contenu: '', travail: '', pourLe: '' };

  constructor() {
    this.http.get<PageCahier>('/web-api/enseignant/cahier').subscribe({
      next: v => { this.d.set(v); this.nouvelle(); },
      error: e => this.retour.erreur(e),
    });
  }

  protected nouvelle() {
    const v = this.d();
    this.edition.set(null);
    this.s = { enseignement: this.s.enseignement || v?.enseignements[0]?.cle || '', date: v?.aujourdhui ?? '', contenu: '', travail: '', pourLe: '' };
  }

  protected modifier(x: SeanceEns) {
    this.edition.set(x.id);
    this.s = { enseignement: x.cle, date: x.date, contenu: x.contenu ?? '', travail: x.travail ?? '', pourLe: x.pourLe ?? '' };
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  protected async enregistrer(f: NgForm) {
    if (f.invalid) return;
    this.envoi.set(true);
    const corps = { ...this.s, pourLe: this.s.pourLe || null };
    const id = this.edition();
    try {
      this.d.set(await firstValueFrom(id
        ? this.http.put<PageCahier>(`/web-api/enseignant/cahier/${id}`, corps)
        : this.http.post<PageCahier>('/web-api/enseignant/cahier', corps)));
      this.retour.ok('Cahier de textes mis à jour.');
      this.nouvelle();
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async supprimer(x: SeanceEns) {
    if (!(await this.retour.confirmerSuppression(`la séance du ${x.date.split('-').reverse().join('/')} (${x.classe})`))) return;
    try {
      this.d.set(await firstValueFrom(this.http.delete<PageCahier>(`/web-api/enseignant/cahier/${x.id}`)));
      this.retour.ok('Séance supprimée.');
      if (this.edition() === x.id) this.nouvelle();
    } catch (err) { this.retour.erreur(err); }
  }
}
