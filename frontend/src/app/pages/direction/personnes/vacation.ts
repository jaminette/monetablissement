import { Component, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { Vacation as Donnees } from '../../../core/modeles';
import { moisDecale } from './vacations';

/** Vacations d'un enseignant pour un mois : séances, ajout, retrait, validation et paiement. */
@Component({
  selector: 'mt-vacation',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  @if (d(); as v) {
    <div class="mt-crumbs"><a routerLink="/direction/vacations" [queryParams]="{ mois: v.mois }">Vacations</a><span class="sep">/</span><span class="cur">{{ v.etat.enseignant }}</span></div>
    <div class="mt-seg" role="group" aria-label="Mois">
      <button type="button" aria-label="Mois précédent" (click)="charger(decale(v.mois, -1))"><i class="fas fa-chevron-left"></i></button>
      <button type="button" class="on">{{ v.libelleMois }}</button>
      <button type="button" aria-label="Mois suivant" (click)="charger(decale(v.mois, 1))"><i class="fas fa-chevron-right"></i></button>
    </div>
    <a class="mt-btn2 ms-auto" target="_blank" [href]="'/dirigeant/vacations/' + id() + '/etat.pdf?mois=' + v.mois"><i class="fas fa-file-pdf"></i>État de paiement</a>
  } @else { <div class="mt-crumbs"><a routerLink="/direction/vacations">Vacations</a></div> }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (!v.etat.taux) {
      <div class="mt-alert warn mb-3"><i class="fas fa-triangle-exclamation"></i>
        <div>Aucun taux horaire : définissez-le sur la page <a routerLink="/direction/vacations" [queryParams]="{ mois: v.mois }">Vacations</a> avant de valider.</div></div>
    }
    <section class="mt-acc-kpis">
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Heures du mois</div><div class="v">{{ v.etat.heures | number: '1.0-1' }} h</div>
        <div class="a">Taux : {{ v.etat.taux | montant: v.devise }} / heure</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">À valider</div><div class="v" style="font-size:24px">{{ v.etat.montantAValider | montant: v.devise }}</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Validé, à payer</div><div class="v" style="font-size:24px">{{ v.etat.montantValide | montant: v.devise }}</div></div></div>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Payé</div><div class="v" style="font-size:24px">{{ v.etat.montantPaye | montant: v.devise }}</div></div></div>
    </section>
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Séances</h2>
          <div class="ms-auto d-flex gap-2">
            @if (v.etat.minutesAValider > 0) { <button class="mt-btn sm" type="button" [disabled]="envoi()" (click)="valider(v.mois)"><i class="fas fa-check"></i>Valider le mois</button> }
            @if (v.etat.montantValide > 0) { <button class="mt-btn sm" type="button" [disabled]="envoi()" (click)="payer(v)"><i class="fas fa-money-bill-transfer"></i>Marquer payé</button> }
          </div></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Date</th><th>Classe</th><th>Matière / objet</th><th class="r">Durée</th><th>État</th><th class="r">Montant</th><th class="act"></th></tr></thead>
          <tbody>@for (h of v.lignes; track h.id) {
            <tr><td>{{ h.date | date: 'dd/MM/yyyy' }}</td><td>{{ h.classe ?? '—' }}</td>
              <td><span>{{ h.matiere ?? h.libelle ?? '—' }}</span>@if (h.matiere && h.libelle) { <div class="mt-t2">{{ h.libelle }}</div> }</td>
              <td class="r mt-num">{{ duree(h.minutes) }}</td>
              <td><span class="mt-pill" [class.ok]="h.statut === 'PAYEE'" [class.info]="h.statut === 'VALIDEE'" [class.warn]="h.statut === 'A_VALIDER'">{{ h.statutLibelle }}</span></td>
              <td class="r mt-num">{{ h.montant | montant }}</td>
              <td class="act">@if (h.statut === 'A_VALIDER') {
                <button class="mt-btn2 sm" type="button" title="Retirer (séance non effectuée)" [disabled]="envoi()" (click)="retirer(h.id, v.mois)"><i class="fas fa-xmark"></i><span class="mt-sr">Retirer</span></button> }</td></tr>
          }</tbody>
        </table>
        @if (!v.lignes.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune séance ce mois-ci. Utilisez « Relever depuis l'emploi du temps » ou ajoutez une séance.</p></div> }</div>
      </section>
      <aside class="mt-acc-col">
        <form class="mt-card" #fa="ngForm" (ngSubmit)="ajouter(fa)">
          <div class="mt-card-h"><h2>Ajouter une séance</h2></div>
          <div class="mt-card-b">
            <div class="row g-2">
              <div class="col-7 mt-field"><label for="vd">Date</label><input class="form-control" type="date" id="vd" name="date" required [max]="v.aujourdhui" [(ngModel)]="n.date"></div>
              <div class="col-5 mt-field"><label for="vm">Minutes</label><input class="form-control mt-num" type="number" id="vm" name="minutes" min="15" max="600" step="15" required [(ngModel)]="n.minutes"></div>
            </div>
            <div class="mt-field"><label for="vc">Classe</label><select class="form-select" id="vc" name="classeId" [(ngModel)]="n.classeId"><option [ngValue]="null">—</option>
              @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select></div>
            <div class="mt-field"><label for="vma">Matière</label><select class="form-select" id="vma" name="matiereId" [(ngModel)]="n.matiereId"><option [ngValue]="null">—</option>
              @for (m of v.matieres; track m.id) { <option [ngValue]="m.id">{{ m.nom }}</option> }</select></div>
            <div class="mt-field"><label for="vl">Objet</label><input class="form-control" id="vl" name="libelle" maxlength="160" placeholder="Rattrapage, surveillance d'examen…" [(ngModel)]="n.libelle"></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="fa.invalid || envoi()"><i class="fas fa-plus"></i>Ajouter</button>
          </div>
        </form>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Vacation {
  readonly id = input.required<string>();
  readonly mois = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);
  protected n = { date: '', minutes: 60, classeId: null as number | null, matiereId: null as number | null, libelle: '' };
  protected readonly decale = moisDecale;

  private get url() { return `/web-api/direction/vacations/${this.id()}`; }

  ngOnInit() { this.charger(this.mois() ?? null, false); }

  protected duree(min: number) { return `${Math.floor(min / 60)} h${min % 60 ? ' ' + (min % 60) : ''}`; }

  private afficher(v: Donnees) {
    if (!this.n.date) this.n.date = v.aujourdhui;
    this.d.set(v);
  }

  protected charger(mois: string | null, maj = true) {
    if (maj) this.router.navigate([], { queryParams: { mois }, replaceUrl: true });
    this.http.get<Donnees>(this.url, { params: mois ? { mois } : {} }).subscribe({ next: v => this.afficher(v), error: e => this.retour.erreur(e) });
  }

  private async action(appel: Promise<Donnees>, message: string) {
    this.envoi.set(true);
    try {
      const v = await appel;
      this.afficher(v);
      if (v.mois !== this.mois()) this.router.navigate([], { queryParams: { mois: v.mois }, replaceUrl: true });
      this.retour.ok(message);
      return true;
    } catch (err) { this.retour.erreur(err); return false; }
    finally { this.envoi.set(false); }
  }

  protected async ajouter(f: NgForm) {
    const ok = await this.action(firstValueFrom(this.http.post<Donnees>(`${this.url}/seances`, this.n)), 'Séance ajoutée.');
    if (ok) f.resetForm({ date: this.d()!.aujourdhui, minutes: 60, classeId: null, matiereId: null, libelle: '' });
  }

  protected retirer(id: number, mois: string) {
    this.action(firstValueFrom(this.http.delete<Donnees>(`${this.url}/seances/${id}`, { params: { mois } })), 'Séance retirée.');
  }

  protected async valider(mois: string) {
    const v = this.d()!;
    if (!await this.retour.confirmer('Valider le mois', `Valider les séances à valider de ${v.etat.enseignant} pour ${v.libelleMois} ? Elles ne pourront plus être retirées.`, 'Valider')) return;
    this.action(firstValueFrom(this.http.post<Donnees>(`${this.url}/valider`, null, { params: { mois } })), 'Séances validées.');
  }

  protected async payer(v: Donnees) {
    const ref = await this.retour.demanderTexte('Marquer payé', `Marquer les séances validées de ${v.etat.enseignant} comme payées ? L'enseignant est prévenu.`,
      'Référence du virement (facultative)', 'Marquer payé', true);
    if (ref === null) return;
    this.action(firstValueFrom(this.http.post<Donnees>(`${this.url}/payer`, { reference: ref }, { params: { mois: v.mois } })),
      'Vacations du mois marquées payées ; l\'enseignant est prévenu.');
  }
}
