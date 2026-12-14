import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Annee, PageAnnees } from '../../../core/modeles';

interface Periode { id: number | null; libelle: string; dateDebut: string; dateFin: string; verrouillee: boolean; nouvelle: boolean; }
interface Edition { annee: Annee; dateDebut: string; dateFin: string; decoupage: string; periodes: Periode[]; }

/** Années scolaires : calendrier et périodes, verrouillage des notes, préparation de l'année suivante, passage et clôture. */
@Component({
  selector: 'mt-annees',
  imports: [DatePipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Années scolaires</span></div>
  @if (p()?.courante; as c) { <span class="mt-count">Année en cours : {{ c.libelle }}</span> }
</div></div>
<main class="mt-page">
  @if (p(); as v) {
    <div class="mt-stack" style="gap:24px">
      @for (e of editions; track e.annee.id) {
        <section class="mt-card">
          <div class="mt-card-h">
            <h2>Année {{ e.annee.libelle }}</h2>
            <span class="mt-pill" [class.ok]="e.annee.statut === 'EN_COURS'" [class.warn]="e.annee.statut !== 'EN_COURS'">{{ e.annee.statutLibelle }}</span>
            @if (e.annee.statut === 'EN_PREPARATION') { <button type="button" class="mt-btn2 sm ms-auto" (click)="supprimer(e.annee)"><i class="fas fa-trash"></i>Supprimer</button> }
          </div>
          <form class="mt-card-b" (ngSubmit)="modifier(e)">
            <div class="row g-3 align-items-end">
              <div class="col-sm-4 mt-field mb-0"><label [for]="'deb' + e.annee.id">Rentrée</label>
                <input type="date" class="form-control" [id]="'deb' + e.annee.id" name="dateDebut" required [(ngModel)]="e.dateDebut" (ngModelChange)="regenerer(e)"></div>
              <div class="col-sm-4 mt-field mb-0"><label [for]="'fin' + e.annee.id">Fin d'année</label>
                <input type="date" class="form-control" [id]="'fin' + e.annee.id" name="dateFin" required [(ngModel)]="e.dateFin" (ngModelChange)="regenerer(e)"></div>
              <div class="col-sm-4 mt-field mb-0"><label [for]="'dec' + e.annee.id">Découpage</label>
                <select class="form-select" [id]="'dec' + e.annee.id" name="decoupage" [(ngModel)]="e.decoupage" (ngModelChange)="regenerer(e)">
                  @for (d of v.decoupages; track d.code) { <option [value]="d.code">{{ d.libelle }}</option> }</select></div>
            </div>
            <p class="mt-t2 mt-2 mb-3">Changer le découpage recrée les périodes avec des dates par défaut : ajustez-les si besoin, puis enregistrez.</p>
            <div class="mt-scroll"><table class="mt-table">
              <thead><tr><th>Période</th><th>Début</th><th>Fin</th><th>Saisie des notes</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
              <tbody>@for (x of e.periodes; track $index; let i = $index) {
                <tr><td class="mt-t1">{{ x.libelle }}</td>
                  <td><input type="date" class="form-control" [name]="'pd' + i" required [(ngModel)]="x.dateDebut" [attr.aria-label]="'Début du ' + x.libelle"></td>
                  <td><input type="date" class="form-control" [name]="'pf' + i" required [(ngModel)]="x.dateFin" [attr.aria-label]="'Fin du ' + x.libelle"></td>
                  <td>@if (x.nouvelle) { <span class="mt-pill info">Nouvelle</span> } @else { <span class="mt-pill" [class.late]="x.verrouillee" [class.ok]="!x.verrouillee">{{ x.verrouillee ? 'Verrouillée' : 'Ouverte' }}</span> }</td>
                  <td class="act">@if (!x.nouvelle && x.id) { <button type="button" class="mt-btn2 sm" (click)="verrouiller(x)">{{ x.verrouillee ? 'Rouvrir' : 'Verrouiller' }}</button> }</td></tr>
              }</tbody>
            </table></div>
            <div class="d-flex justify-content-end mt-3"><button type="submit" class="mt-btn" [disabled]="envoi()"><i class="fas fa-check"></i>Enregistrer le calendrier</button></div>
          </form>
        </section>
      }

      @if (!v.suivante && prep) {
        <section class="mt-card">
          <div class="mt-card-h"><h2>Préparer l'année suivante</h2></div>
          <form class="mt-card-b" #fp="ngForm" (ngSubmit)="preparer()">
            <p class="mt-t2 mt-0">Créez la prochaine année avant la fin de l'année en cours : elle deviendra l'année en cours à la clôture.</p>
            <div class="row g-3 align-items-end">
              <div class="col-sm-3 mt-field mb-0"><label for="pLib">Année</label><input class="form-control" id="pLib" name="libelle" pattern="\\d{4}-\\d{4}" required [(ngModel)]="prep.libelle"></div>
              <div class="col-sm-3 mt-field mb-0"><label for="pDeb">Rentrée</label><input type="date" class="form-control" id="pDeb" name="dateDebut" required [(ngModel)]="prep.dateDebut"></div>
              <div class="col-sm-3 mt-field mb-0"><label for="pFin">Fin d'année</label><input type="date" class="form-control" id="pFin" name="dateFin" required [(ngModel)]="prep.dateFin"></div>
              <div class="col-sm-3 mt-field mb-0"><label for="pDec">Découpage</label>
                <select class="form-select" id="pDec" name="decoupage" [(ngModel)]="prep.decoupage">@for (d of v.decoupages; track d.code) { <option [value]="d.code">{{ d.libelle }}</option> }</select></div>
            </div>
            <div class="d-flex justify-content-end mt-3"><button type="submit" class="mt-btn" [disabled]="fp.invalid || envoi()"><i class="fas fa-plus"></i>Préparer l'année</button></div>
          </form>
        </section>
      }

      @if (v.courante?.statut === 'EN_COURS') {
        <section class="mt-card">
          <div class="mt-card-h"><h2>Fin d'année : passage en classe supérieure</h2>
            <span class="mt-pill ms-auto" [class.ok]="completes() === v.etatPassage.length" [class.warn]="completes() < v.etatPassage.length">{{ completes() }} / {{ v.etatPassage.length }} classe(s) traitée(s)</span></div>
          <div class="mt-card-b" style="padding-bottom:0"><p class="mt-t2 mt-0">Pour chaque classe, validez la décision de chaque élève (admis, redouble, orienté…) et sa classe de l'an prochain.
            Rien ne change tant que l'année n'est pas clôturée.</p></div>
          <div class="mt-scroll"><table class="mt-table">
            <thead><tr><th>Classe</th><th>Élèves</th><th>Décisions</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
            <tbody>@for (c of v.etatPassage; track c.id) {
              <tr><td class="mt-t1">{{ c.nom }}</td><td>{{ c.eleves }}</td>
                <td><span class="mt-pill" [class.ok]="c.complete" [class.warn]="!c.complete && c.decisions > 0">{{ c.eleves === 0 ? 'Aucun élève' : c.decisions + ' / ' + c.eleves }}</span></td>
                <td class="act">@if (c.eleves > 0) { <a class="mt-btn2 sm" [routerLink]="['passage', c.id]">{{ c.decisions > 0 ? 'Modifier' : 'Décider' }}</a> }</td></tr>
            }</tbody>
          </table></div>
          <div class="mt-card-f d-flex flex-wrap align-items-center gap-3">
            @if (!v.suivante) { <span class="mt-t2"><i class="fas fa-circle-info"></i> Préparez d'abord l'année suivante.</span> }
            @else if (completes() < v.etatPassage.length) { <span class="mt-t2"><i class="fas fa-circle-info"></i> Toutes les classes doivent être traitées avant la clôture.</span> }
            <button type="button" class="mt-btn ms-auto" [disabled]="!v.suivante || completes() < v.etatPassage.length || envoi()" (click)="cloturer(v)">
              <i class="fas fa-flag-checkered"></i>Clôturer l'année</button>
          </div>
        </section>
      }

      @if (v.toutes.length > 1) {
        <section class="mt-card">
          <div class="mt-card-h"><h2>Toutes les années</h2></div>
          <table class="mt-table"><thead><tr><th>Année</th><th>Dates</th><th>Découpage</th><th>Statut</th></tr></thead>
            <tbody>@for (a of v.toutes; track a.id) {
              <tr><td class="mt-t1">{{ a.libelle }}</td><td>{{ a.dateDebut | date: 'dd/MM/yyyy' }} → {{ a.dateFin | date: 'dd/MM/yyyy' }}</td><td>{{ a.decoupageLibelle }}</td>
                <td><span class="mt-pill" [class.ok]="a.statut === 'EN_COURS'" [class.warn]="a.statut === 'EN_PREPARATION'">{{ a.statutLibelle }}</span></td></tr>
            }</tbody></table>
        </section>
      }
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Annees {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly p = signal<PageAnnees | null>(null);
  protected readonly envoi = signal(false);
  protected editions: Edition[] = [];
  protected prep: { libelle: string; dateDebut: string; dateFin: string; decoupage: string } | null = null;

  constructor() {
    this.http.get<PageAnnees>('/web-api/direction/annees').subscribe({ next: v => this.afficher(v), error: e => this.retour.erreur(e) });
  }

  protected completes() { return (this.p()?.etatPassage ?? []).filter(c => c.complete).length; }

  private afficher(v: PageAnnees) {
    this.editions = [v.courante, v.suivante].filter((a): a is Annee => !!a).map(a => ({
      annee: a, dateDebut: a.dateDebut, dateFin: a.dateFin, decoupage: a.decoupage,
      periodes: a.periodes.map(x => ({ id: x.id, libelle: x.libelle, dateDebut: x.dateDebut, dateFin: x.dateFin, verrouillee: x.verrouillee, nouvelle: false })),
    }));
    this.prep = v.proposition ? { ...v.proposition } : null;
    this.p.set(v);
  }

  /** Même découpage par défaut que le serveur : trimestres sept.–déc., janv.–mars, avril–fin ; semestres jusqu'au 31 janvier. */
  protected regenerer(e: Edition) {
    if (e.decoupage === e.annee.decoupage) {
      e.periodes = e.annee.periodes.map(x => ({ id: x.id, libelle: x.libelle, dateDebut: x.dateDebut, dateFin: x.dateFin, verrouillee: x.verrouillee, nouvelle: false }));
      return;
    }
    const r = parseInt(e.dateDebut.slice(0, 4), 10), s = e.decoupage === 'SEMESTRES';
    const iso = (a: number, m: number, j: number) => `${a}-${String(m).padStart(2, '0')}-${String(j).padStart(2, '0')}`;
    const bornes = s ? [[e.dateDebut, iso(r + 1, 1, 31)], [iso(r + 1, 2, 1), e.dateFin]]
                     : [[e.dateDebut, iso(r, 12, 31)], [iso(r + 1, 1, 1), iso(r + 1, 3, 31)], [iso(r + 1, 4, 1), e.dateFin]];
    e.periodes = bornes.map((b, i) => ({ id: null, libelle: (i === 0 ? '1er ' : i + 1 + 'e ') + (s ? 'semestre' : 'trimestre'),
      dateDebut: b[0], dateFin: b[1], verrouillee: false, nouvelle: true }));
  }

  private async faire(appel: Promise<PageAnnees>, message: string) {
    this.envoi.set(true);
    try { this.afficher(await appel); this.retour.ok(message); } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected modifier(e: Edition) {
    return this.faire(firstValueFrom(this.http.put<PageAnnees>(`/web-api/direction/annees/${e.annee.id}`, {
      dateDebut: e.dateDebut, dateFin: e.dateFin, decoupage: e.decoupage,
      periodesDebut: e.periodes.map(x => x.dateDebut), periodesFin: e.periodes.map(x => x.dateFin),
    })), `Calendrier ${e.annee.libelle} enregistré.`);
  }

  protected verrouiller(x: Periode) {
    return this.faire(firstValueFrom(this.http.post<PageAnnees>(`/web-api/direction/annees/periodes/${x.id}/verrou`, { verrou: !x.verrouillee })),
      x.verrouillee ? `${x.libelle} rouvert à la saisie.` : `${x.libelle} verrouillé : les notes ne sont plus modifiables et les familles sont prévenues.`);
  }

  protected preparer() {
    return this.faire(firstValueFrom(this.http.post<PageAnnees>('/web-api/direction/annees', this.prep)), `Année ${this.prep!.libelle} préparée.`);
  }

  protected async supprimer(a: Annee) {
    if (!(await this.retour.confirmerSuppression(`l'année ${a.libelle}`, 'Cette année est encore en préparation.'))) return;
    await this.faire(firstValueFrom(this.http.delete<PageAnnees>(`/web-api/direction/annees/${a.id}`)), `Année ${a.libelle} supprimée.`);
  }

  protected async cloturer(v: PageAnnees) {
    const ok = await this.retour.confirmer(`Clôturer l'année ${v.courante!.libelle}`,
      `Les élèves passeront dans leur nouvelle classe, les notes de l'année seront figées et ${v.suivante!.libelle} deviendra l'année en cours.`,
      'Clôturer l\'année', 'fa-flag-checkered');
    if (!ok) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ eleves: number; annee: string }>('/web-api/direction/annees/cloturer', {}));
      this.retour.ok(`Année clôturée. ${r.eleves} élève(s) basculé(s) dans l'année ${r.annee}.`);
      this.afficher(await firstValueFrom(this.http.get<PageAnnees>('/web-api/direction/annees')));
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
