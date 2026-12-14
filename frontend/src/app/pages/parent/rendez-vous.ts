import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { PageRdv, RdvParent } from '../../core/modeles';
import { Retour } from '../../core/retour';

/** Rendez-vous avec les enseignants : demandes, à venir, passés. */
@Component({
  selector: 'mt-rendez-vous',
  imports: [DatePipe, FormsModule],
  host: { '(document:keydown.escape)': 'fenetre.set(false)' },
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Rendez-vous</span></div>
  <button type="button" class="mt-btn" style="margin-left:auto" [disabled]="!d()?.enfants?.length" (click)="ouvrir()"><i class="fas fa-plus"></i>Demander un rendez-vous</button>
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <section class="mt-kpis" aria-label="Synthèse">
      <div class="mt-kpi"><span class="ic" style="--c:#D9822B"><i class="fas fa-hourglass-half"></i></span>
        <span><span class="t">En attente</span><span class="v d-block">{{ v.enAttente }}</span><span class="a">Réponse de l'enseignant</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:var(--mt-pri)"><i class="fas fa-calendar-check"></i></span>
        <span><span class="t">Confirmés</span><span class="v d-block">{{ v.confirmes }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#1F8F5A"><i class="fas fa-circle-check"></i></span>
        <span><span class="t">Terminés</span><span class="v d-block">{{ v.termines }}</span></span></div>
      <div class="mt-kpi"><span class="ic" style="--c:#B42318"><i class="fas fa-ban"></i></span>
        <span><span class="t">Annulés</span><span class="v d-block">{{ v.annules }}</span></span></div>
    </section>
    @for (bloc of [['À venir', v.aVenir], ['Passés', v.passes]]; track $index) {
      <section class="mt-card mb-3">
        <div class="mt-card-h"><h2><i class="fas fa-calendar-days"></i>{{ bloc[0] }}</h2></div>
        @if (liste(bloc[1]).length) {
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Date</th><th>Enseignant</th><th>Motif</th><th>Statut</th></tr></thead>
            <tbody>
              @for (r of liste(bloc[1]); track r.id) {
                <tr>
                  <td class="mt-num"><div class="mt-t1">{{ r.dateHeure | date: 'EEEE d MMMM' }}</div><div class="mt-t2">{{ r.dateHeure | date: 'HH:mm' }}</div></td>
                  <td>{{ r.enseignant || '—' }}</td>
                  <td class="mt-muted">{{ r.motif || '—' }}</td>
                  <td><span class="mt-pill" [class.info]="r.statut === 'ACCEPTED'" [class.ok]="r.statut === 'COMPLETED'" [class.warn]="r.statut === 'PENDING'"
                            [class.late]="r.statut === 'DECLINED' || r.statut === 'CANCELLED'">{{ r.statutLibelle }}</span></td>
                </tr>
              }
            </tbody>
          </table></div>
        } @else { <div class="mt-empty" style="padding:24px 16px"><p class="mb-0">Aucun rendez-vous.</p></div> }
      </section>
    }

    @if (fenetre()) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tRdv" (click)="fenetre.set(false)">
        <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
          <form class="modal-content" #fr="ngForm" (ngSubmit)="envoyer(fr)">
            <div class="modal-header"><h2 class="modal-title" id="tRdv">Demander un rendez-vous</h2>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="fenetre.set(false)"></button></div>
            <div class="modal-body mt-stack" style="gap:6px">
              <div class="mt-field"><label for="rEnfant">Enfant <span class="req">*</span></label>
                <select class="form-select" id="rEnfant" name="enfantId" required [ngModel]="r.enfantId" (ngModelChange)="choisirEnfant($event)">
                  <option [ngValue]="null">Choisir…</option>
                  @for (e of v.enfants; track e.id) { <option [ngValue]="e.id">{{ e.prenom }} {{ e.nom }}</option> }
                </select></div>
              <div class="mt-field"><label for="rEns">Enseignant <span class="req">*</span></label>
                <select class="form-select" id="rEns" name="enseignantId" required [(ngModel)]="r.enseignantId" [disabled]="!enseignants().length">
                  <option [ngValue]="null">{{ r.enfantId ? 'Choisir…' : 'Choisissez d\\'abord l\\'enfant' }}</option>
                  @for (e of enseignants(); track e.id) { <option [ngValue]="e.id">{{ e.nom }}</option> }
                </select></div>
              <div class="mt-field"><label for="rDate">Date <span class="req">*</span></label>
                <input type="date" class="form-control" id="rDate" name="date" required [min]="v.aujourdhui" [(ngModel)]="r.date"></div>
              <div class="mt-field"><label for="rHeure">Heure <span class="req">*</span></label>
                <input type="time" class="form-control" id="rHeure" name="heure" required min="07:30" max="18:00" step="900" [(ngModel)]="r.heure"></div>
              <div class="mt-field"><label for="rMotif">Motif</label>
                <input class="form-control" id="rMotif" name="motif" maxlength="250" placeholder="Résultats, orientation, comportement…" [(ngModel)]="r.motif"></div>
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="fenetre.set(false)">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fr.invalid || envoi()">Envoyer la demande</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class RendezVousParent {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageRdv | null>(null);
  protected readonly fenetre = signal(false);
  protected readonly envoi = signal(false);
  protected readonly enseignants = signal<{ id: number; nom: string }[]>([]);
  protected r = { enfantId: null as number | null, enseignantId: null as number | null, date: '', heure: '16:00', motif: '' };
  protected readonly liste = (x: unknown) => x as RdvParent[];

  constructor() {
    this.http.get<PageRdv>('/web-api/parent/rendez-vous').subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  protected ouvrir() {
    const enfants = this.d()?.enfants ?? [];
    this.r = { enfantId: null, enseignantId: null, date: '', heure: '16:00', motif: '' };
    this.enseignants.set([]);
    this.fenetre.set(true);
    if (enfants.length === 1) this.choisirEnfant(enfants[0].id);
  }

  protected choisirEnfant(id: number | null) {
    this.r.enfantId = id;
    this.r.enseignantId = null;
    this.enseignants.set([]);
    if (!id) return;
    this.http.get<{ id: number; nom: string }[]>('/web-api/parent/rendez-vous/enseignants', { params: { enfant: id } })
      .subscribe({ next: l => this.enseignants.set(l), error: e => this.retour.erreur(e) });
  }

  protected async envoyer(f: NgForm) {
    if (f.invalid) return;
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.post<PageRdv>('/web-api/parent/rendez-vous', this.r)));
      this.retour.ok('Demande de rendez-vous envoyée à l\'enseignant.');
      this.fenetre.set(false);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
