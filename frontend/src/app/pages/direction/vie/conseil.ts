import { Component, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Conseil as Donnees } from '../../../core/modeles';

/** Conseil de classe : synthèse de la période, distinctions (proposées puis décidées) et appréciations reportées sur les bulletins. */
@Component({
  selector: 'mt-conseil',
  imports: [DecimalPipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Conseil de classe</span></div>
  @if (d(); as v) {
    @if (v.classes.length) {
      <label class="mt-sr" for="cl">Classe</label>
      <select class="form-select" id="cl" style="width:auto;min-width:160px" [ngModel]="v.classeId" (ngModelChange)="charger($event, v.periode)">
        @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select>
    }
    <div class="mt-seg" role="group" aria-label="Période">
      @for (p of v.periodes; track p.ordre) {
        <button type="button" [class.on]="p.ordre === v.periode" [attr.aria-pressed]="p.ordre === v.periode" (click)="charger(v.classeId, p.ordre)">{{ p.libelle }}</button>
      }
    </div>
    @if (v.classeId) { <a class="mt-btn2 ms-auto" routerLink="/direction/bulletins" [queryParams]="{ classeId: v.classeId, periode: v.periode }"><i class="fas fa-file-lines"></i>Bulletins</a> }
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (!v.classeId) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-people-group"></i></div><h3>Aucune classe</h3>
        <p>Créez d'abord les classes de l'établissement.</p><a class="mt-btn" routerLink="/direction/classes/nouvelle">Créer une classe</a></div></section>
    } @else {
      <section class="mt-acc-kpis">
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Moyenne de la classe</div>
          <div class="v">{{ v.moyenneClasse !== null ? (v.moyenneClasse | number: '1.2-2') : '—' }}</div>
          <div class="a">{{ v.min !== null ? 'De ' + (v.min | number: '1.2-2') + ' à ' + (v.max | number: '1.2-2') : 'Pas encore de notes' }}</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Moyenne ≥ {{ v.seuil | number: '1.0-2' }}</div>
          <div class="v">{{ v.taux }} %</div><div class="a">{{ v.auDessusDuSeuil }} sur {{ v.effectif }} élève(s)</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Distinctions</div><div class="v">{{ v.nbDistinctions }}</div>
          <div class="a">Félicitations, encouragements, tableau d'honneur</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Avertissements et blâmes</div><div class="v">{{ v.nbAvertissements }}</div>
          <div class="a">{{ v.tenu ? 'Décisions enregistrées' : 'Propositions automatiques' }}</div></div></div>
      </section>

      <form class="mt-card" (ngSubmit)="enregistrer()">
        <div class="mt-card-h"><h2>Décisions du conseil</h2>
          <span class="mt-t2 ms-auto">Distinctions proposées d'après la moyenne et la conduite ; modifiez-les si besoin. Elles figurent ensuite sur les bulletins.</span></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Rang</th><th>Élève</th><th class="r">Moyenne</th><th>Assiduité et conduite</th><th>Distinction</th><th style="min-width:280px">Appréciation du conseil</th></tr></thead>
          <tbody>@for (l of v.lignes; track l.eleveId) {
            <tr>
              <td class="mt-num">{{ l.rang ?? '—' }}</td>
              <td><div class="mt-who"><span class="mt-av sm">@if (l.photo) { <img [src]="l.photo" alt=""> } @else { {{ l.prenom.charAt(0) }}{{ l.nom.charAt(0) }} }</span>
                <span class="mt-t1">{{ l.prenom }} {{ l.nom }}</span></div></td>
              <td class="r mt-num mt-t1">{{ l.moyenne !== null ? (l.moyenne | number: '1.2-2') : '—' }}</td>
              <td class="mt-t2"><div>{{ l.absencesNonJustifiees }} abs. non justifiée(s) · {{ l.retards }} retard(s)</div>
                @if (l.incidents > 0) { <div>{{ l.incidents }} incident(s){{ l.sanctions ? ' : ' + l.sanctions : '' }}</div> }</td>
              <td><select class="form-select form-select-sm" [name]="'d' + l.eleveId" [(ngModel)]="l.distinction" [attr.aria-label]="'Distinction de ' + l.prenom">
                @for (x of v.distinctions; track x.code) { <option [value]="x.code">{{ x.libelle }}{{ x.code === l.proposee && !l.enregistree ? ' (proposé)' : '' }}</option> }</select></td>
              <td><textarea class="form-control form-control-sm" rows="2" maxlength="400" [name]="'a' + l.eleveId" [(ngModel)]="l.appreciation" [attr.aria-label]="'Appréciation de ' + l.prenom"></textarea></td>
            </tr>
          }</tbody>
        </table>
        @if (!v.lignes.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucun élève dans cette classe.</p></div> }</div>
        @if (v.lignes.length) {
          <div class="mt-card-b d-flex justify-content-end" style="border-top:1px solid var(--mt-line)">
            <button class="mt-btn" type="submit" [disabled]="envoi()"><i class="fas fa-check"></i>Enregistrer les décisions</button></div>
        }
      </form>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Conseil {
  readonly classeId = input<string>();
  readonly periode = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);

  ngOnInit() { this.charger(this.classeId() ? Number(this.classeId()) : null, this.periode() ? Number(this.periode()) : null, false); }

  protected charger(classeId: number | null, periode: number | null, maj = true) {
    let p = new HttpParams();
    if (classeId !== null) p = p.set('classeId', classeId);
    if (periode !== null) p = p.set('periode', periode);
    if (maj) this.router.navigate([], { queryParams: { classeId, periode }, replaceUrl: true });
    this.http.get<Donnees>('/web-api/direction/conseil', { params: p }).subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  protected async enregistrer() {
    const v = this.d();
    if (!v?.classeId) return;
    this.envoi.set(true);
    try {
      const avis = v.lignes.map(l => ({ eleveId: l.eleveId, distinction: l.distinction, appreciation: l.appreciation ?? '' }));
      const r = await firstValueFrom(this.http.put<{ enregistres: number; conseil: Donnees }>('/web-api/direction/conseil', avis, { params: { classeId: v.classeId, periode: v.periode } }));
      this.d.set(r.conseil);
      this.retour.ok(`Décisions du conseil enregistrées pour ${r.enregistres} élève(s) ; elles figurent sur les bulletins.`);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
