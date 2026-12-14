import { Component, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Retour } from '../../../core/retour';
import { Bulletins as Donnees } from '../../../core/modeles';

/** Bulletins d'une classe pour une période : moyennes, rangs, mentions, PDF. */
@Component({
  selector: 'mt-bulletins',
  imports: [DecimalPipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Bulletins</span></div>
  @if (d(); as v) {
    @if (v.classes.length) {
      <label class="mt-sr" for="choixClasse">Classe</label>
      <select class="form-select" id="choixClasse" style="width:auto;min-width:160px" [ngModel]="v.classeId" (ngModelChange)="charger($event, v.periode)">
        @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }
      </select>
    }
    <div class="mt-seg" role="group" aria-label="Période">
      @for (p of v.periodes; track p.ordre) {
        <button type="button" [class.on]="p.ordre === v.periode" [attr.aria-pressed]="p.ordre === v.periode" (click)="charger(v.classeId, p.ordre)">{{ p.libelle }}</button>
      }
    </div>
    @if (v.classeId && v.lignes.length) {
      <div class="mt-actions" style="margin-left:auto">
        <a class="mt-btn2" [href]="'/dirigeant/classes/' + v.classeId + '/liste.csv'"><i class="fas fa-file-csv"></i>Liste (Excel)</a>
        <a class="mt-btn" target="_blank" [href]="'/dirigeant/bulletins/classe/' + v.classeId + '/pdf?periode=' + v.periode"><i class="fas fa-file-pdf"></i>Tous les bulletins (PDF)</a>
      </div>
    }
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @let per = libellePeriode(v);
    <div class="mt-alert" [class.ok]="v.verrouillee" [class.warn]="!v.verrouillee">
      <i class="fas" [class.fa-lock]="v.verrouillee" [class.fa-lock-open]="!v.verrouillee"></i>
      @if (v.verrouillee) { <div><b>{{ per }} verrouillé :</b> notes définitives. Les élèves et les parents peuvent télécharger leur bulletin.</div> }
      @else { <div><b>{{ per }} ouvert :</b> les bulletins sont provisoires et visibles par la direction seulement.
        Verrouillez la période dans <a routerLink="/direction/annees">Années scolaires</a> pour les publier aux familles.</div> }
    </div>
    @if (!v.classes.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-file-lines"></i></div><h3>Aucune classe</h3><p>Créez des classes pour éditer des bulletins.</p>
        <a class="mt-btn" routerLink="/direction/classes/nouvelle">Créer une classe</a></div></section>
    } @else if (!v.lignes.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-users"></i></div><h3>Aucun élève dans cette classe</h3></div></section>
    } @else {
      <section class="mt-card"><div class="mt-scroll">
        <table class="mt-table">
          <thead><tr><th>Élève</th><th>Moyenne /{{ v.echelle }}</th>@if (v.afficherRang) { <th>Rang</th> }@if (v.lmd) { <th>Crédits</th> }<th>Mention</th><th>Absences</th><th class="act"><span class="mt-sr">Documents</span></th></tr></thead>
          <tbody>@for (b of v.lignes; track b.eleveId) {
            <tr>
              <td><div class="mt-who"><span class="mt-av sm" [class]="'c' + (b.eleveId % 6 + 1)">@if (b.photo) { <img [src]="b.photo" alt=""> } @else { {{ (b.prenom || '').charAt(0) }}{{ (b.nom || '').charAt(0) }} }</span>
                <span class="mt-t1">{{ b.prenom }} {{ b.nom }}</span></div></td>
              <td class="mt-num" [class.text-danger]="b.moyenne !== null && b.moyenne < v.seuil">{{ b.moyenne !== null ? (b.moyenne | number: '1.2-2') : 'Sans note' }}</td>
              @if (v.afficherRang) { <td class="mt-num">{{ b.rang ? b.rang + (b.rang === 1 ? 'er' : 'e') : '—' }}</td> }
              @if (v.lmd) { <td><span class="mt-num">{{ b.creditsAcquis !== null ? b.creditsAcquis + ' / ' + b.creditsTotal : '—' }}</span>
                @if (b.resultatPeriode) { <span class="mt-pill ms-1" [class.late]="b.resultatPeriode.endsWith('non validé')" [class.ok]="!b.resultatPeriode.endsWith('non validé')">{{ b.resultatPeriode }}</span> }</td> }
              <td>@if (b.mention) { <span class="mt-pill" [class.late]="alerte(b.mention)" [class.ok]="!alerte(b.mention)">{{ b.mention }}</span> }</td>
              <td>{{ b.absences }}{{ b.retards > 0 ? ' · ' + b.retards + ' retard(s)' : '' }}</td>
              <td class="act" style="white-space:nowrap">
                <a class="mt-ib" target="_blank" title="Certificat de scolarité" aria-label="Certificat de scolarité" [href]="'/dirigeant/eleves/' + b.eleveId + '/certificat'"><i class="fas fa-file-signature"></i></a>
                <a class="mt-btn2 sm" target="_blank" [href]="'/dirigeant/bulletins/eleve/' + b.eleveId + '/pdf?periode=' + v.periode"><i class="fas fa-file-pdf"></i>Bulletin</a>
              </td>
            </tr>
          }</tbody>
        </table></div>
        <div class="mt-card-f mt-t2">Moyenne de la classe : {{ v.moyenneClasse !== null ? (v.moyenneClasse | number: '1.2-2') : '—' }}
          · plus forte : {{ v.maxClasse !== null ? (v.maxClasse | number: '1.2-2') : '—' }}
          · plus faible : {{ v.minClasse !== null ? (v.minClasse | number: '1.2-2') : '—' }}
          · {{ v.lmd ? 'moyennes pondérées par les crédits des UE' : 'moyennes pondérées par les coefficients de la classe' }}</div>
      </section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Bulletins {
  readonly classeId = input<string>();
  readonly periode = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);

  ngOnInit() { this.charger(this.classeId() ? Number(this.classeId()) : null, this.periode() ? Number(this.periode()) : null, false); }

  protected libellePeriode(v: Donnees) { return v.periodes.find(p => p.ordre === v.periode)?.libelle ?? 'Période'; }
  protected alerte(m: string) { return m.startsWith('Avertissement') || m.startsWith('Blâme'); }

  protected charger(classeId: number | null, periode: number | null, maj = true) {
    let p = new HttpParams();
    if (classeId !== null) p = p.set('classeId', classeId);
    if (periode !== null) p = p.set('periode', periode);
    if (maj) this.router.navigate([], { queryParams: { classeId, periode }, replaceUrl: true });
    this.http.get<Donnees>('/web-api/direction/bulletins', { params: p }).subscribe({
      next: v => this.d.set(v),
      error: e => this.retour.erreur(e),
    });
  }
}
