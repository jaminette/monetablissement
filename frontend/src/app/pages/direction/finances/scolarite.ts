import { Component, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { AccueilScolarite, Situation } from '../../../core/modeles';

/** Scolarité et caisse : indicateurs de l'année, familles et relances, recouvrement par classe. */
@Component({
  selector: 'mt-scolarite',
  imports: [DatePipe, FormsModule, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Scolarité et caisse</span></div>
  @if (donnees(); as d) { <span class="mt-count">{{ d.annee }}</span> }
  <div class="mt-actions" style="margin-left:auto">
    <a class="mt-btn2" routerLink="journal"><i class="fas fa-book"></i>Journal de caisse</a>
    <a class="mt-btn" routerLink="frais"><i class="fas fa-list-check"></i>Frais de l'année</a>
  </div>
</div></div>
<main class="mt-page">
  @if (donnees(); as d) {
    @if (d.nbFrais === 0) {
      <section class="mt-card mb-4"><div class="mt-empty"><div class="ic"><i class="fas fa-coins"></i></div>
        <h3>Aucun frais pour cette année</h3>
        <p>Définissez la scolarité, l'inscription, la cantine… et leurs tranches : chaque famille verra son échéancier.</p>
        <a class="mt-btn" routerLink="frais">Définir les frais</a></div></section>
    } @else {
      <section class="mt-acc-kpis" aria-label="Indicateurs">
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Attendu cette année</div>
          <div class="v" style="font-size:24px">{{ d.tdb.du | montant: d.devise }}</div>
          <div class="a">{{ d.tdb.eleves }} élève(s) inscrit(s)</div></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Encaissé</div>
          <div class="v" style="font-size:24px">{{ d.tdb.encaisse | montant: d.devise }}</div>
          <div class="a">{{ d.tdb.taux }} % de l'attendu · {{ d.tdb.encaisseAujourdhui | montant: d.devise }} aujourd'hui</div></div>
          <div class="mt-acc-jauge" aria-hidden="true"><i [style.width.%]="d.tdb.taux"></i></div></div>
        <div class="mt-acc-kpi"><div class="tx"><div class="t">Reste à encaisser</div>
          <div class="v" style="font-size:24px">{{ d.tdb.reste | montant: d.devise }}</div>
          <div class="a">{{ d.tdb.encaisse30j | montant: d.devise }} encaissés sur 30 jours</div></div></div>
        <button type="button" class="mt-acc-kpi text-start" (click)="changer(classe(), 'retard')"><div class="tx"><div class="t">Impayés échus</div>
          <div class="v" style="font-size:24px" [class.text-danger]="d.tdb.enRetard > 0">{{ d.tdb.enRetard | montant: d.devise }}</div>
          <div class="a">{{ d.tdb.elevesEnRetard }} famille(s) en retard</div></div></button>
      </section>

      <div class="mt-acc-grille">
        <section class="mt-card mt-acc-col" style="min-width:0">
          <div class="mt-card-h flex-wrap gap-2">
            <h2>Familles</h2>
            <div class="d-flex gap-2 ms-auto flex-wrap align-items-center">
              <label class="mt-sr" for="fClasse">Classe</label>
              <select class="form-select form-select-sm" id="fClasse" style="width:auto" [ngModel]="classe()" (ngModelChange)="changer($event, filtre())">
                <option [ngValue]="null">Toutes les classes</option>
                @for (c of d.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }
              </select>
              <label class="mt-sr" for="fFiltre">Situation</label>
              <select class="form-select form-select-sm" id="fFiltre" style="width:auto" [ngModel]="filtre()" (ngModelChange)="changer(classe(), $event)">
                <option value="tous">Toutes</option><option value="retard">En retard</option><option value="solde">Soldées</option>
              </select>
              <label class="mt-search" style="width:180px;flex:none"><span class="mt-sr">Rechercher une famille</span><i class="fas fa-magnifying-glass"></i>
                <input type="search" placeholder="Élève…" [ngModel]="q()" (ngModelChange)="q.set($event)"></label>
            </div>
          </div>
          @if (filtre() === 'retard' && d.situations.length) {
            <div class="mt-card-b d-flex flex-wrap gap-2 align-items-center" style="padding-top:0">
              <button type="button" class="mt-btn sm" [disabled]="!d.emailDisponible || envoi()" (click)="relancer(d.situations)"
                      [title]="d.emailDisponible ? 'Envoie un e-mail aux parents' : 'Envoi d\\'e-mails non configuré (spring.mail)'">
                <i class="fas" [class.fa-envelope]="!envoi()" [class.fa-circle-notch]="envoi()" [class.fa-spin]="envoi()"></i>Relancer par e-mail</button>
              <a class="mt-btn2 sm" target="_blank" [href]="'/dirigeant/scolarite/relances/avis' + (classe() ? '?classe=' + classe() : '')"><i class="fas fa-print"></i>Avis de relance (PDF)</a>
              @if (!d.emailDisponible) { <span class="mt-t2">L'envoi d'e-mails n'est pas configuré : imprimez les avis.</span> }
            </div>
          }
          <div class="mt-scroll">
            <table class="mt-table">
              <thead><tr><th>Élève</th><th>Classe</th><th class="r">Dû ({{ d.devise }})</th><th class="r">Réglé</th><th class="r">Reste</th><th>Situation</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
              <tbody>
                @for (s of filtrees(d.situations); track s.eleveId) {
                  <tr class="click" (click)="router.navigate(['/direction/scolarite/eleves', s.eleveId])">
                    <td><div class="mt-who"><span class="mt-av sm" [class]="'c' + (s.eleveId % 6 + 1)">
                      @if (s.photo) { <img [src]="s.photo" alt=""> } @else { {{ (s.prenom || '').charAt(0) }}{{ (s.nom || '').charAt(0) }} }</span>
                      <span class="mt-t1">{{ s.prenom }} {{ s.nom }}</span></div></td>
                    <td style="white-space:nowrap">{{ s.classe }}</td>
                    <td class="r mt-num">{{ s.du | montant }}</td>
                    <td class="r mt-num">{{ s.paye | montant }}</td>
                    <td class="r mt-num mt-t1">{{ s.reste | montant }}</td>
                    <td>
                      @if (s.du === 0) { <span class="mt-t2">Aucun frais</span> }
                      @else if (s.enRetard > 0) { <span class="mt-pill late">{{ s.enRetard | montant }} en retard</span> }
                      @else if (s.reste === 0) { <span class="mt-pill ok">Soldé</span> }
                      @else { <span class="mt-pill">{{ s.prochaine ? 'Prochaine : ' + (s.prochaine | date: 'dd/MM') : 'À jour' }}</span> }
                    </td>
                    <td class="act"><a class="mt-btn2 sm" [routerLink]="['eleves', s.eleveId]" (click)="$event.stopPropagation()">Encaisser</a></td>
                  </tr>
                }
              </tbody>
            </table>
            @if (!filtrees(d.situations).length) { <div class="mt-empty" style="padding:28px"><p class="mb-0">Aucune famille dans cette sélection.</p></div> }
          </div>
        </section>

        <aside class="mt-acc-col">
          <section class="mt-card">
            <div class="mt-card-h"><h2>Recouvrement par classe</h2></div>
            <ul class="list-unstyled m-0" style="padding:8px 20px 16px">
              @for (c of d.tdb.classes; track c.classeId) {
                <li style="padding:8px 0">
                  <div class="d-flex justify-content-between"><a class="mt-t1" href="" (click)="$event.preventDefault(); changer(c.classeId, filtre())">{{ c.classe }}</a>
                    <span class="mt-t2">{{ c.taux }} %</span></div>
                  <div class="mt-acc-jauge" style="margin:6px 0 4px"><i [style.width.%]="c.taux"></i></div>
                  <div class="mt-t2">{{ c.paye | montant: d.devise }} / {{ c.du | montant: d.devise }}{{ c.elevesEnRetard > 0 ? ' · ' + c.elevesEnRetard + ' en retard' : '' }}</div>
                </li>
              } @empty { <li class="mt-t2 py-2">Aucun élève inscrit.</li> }
            </ul>
          </section>
          @if (d.tdb.parMode.length) {
            <section class="mt-card">
              <div class="mt-card-h"><h2>Encaissements par mode</h2></div>
              <ul class="list-unstyled m-0" style="padding:8px 20px 16px">
                @for (m of d.tdb.parMode; track m.mode) { <li class="d-flex justify-content-between py-1"><span>{{ m.libelle }}</span><b class="mt-num">{{ m.montant | montant: d.devise }}</b></li> }
              </ul>
            </section>
          }
        </aside>
      </div>
    }
  } @else if (erreur()) {
    <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-calendar-xmark"></i></div>
      <h3>Scolarité indisponible</h3><p>{{ erreur() }}</p><a class="mt-btn" href="/dirigeant/annees">Années scolaires</a></div></section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Scolarite {
  readonly classeId = input<string>();
  readonly situation = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly router = inject(Router);
  protected readonly donnees = signal<AccueilScolarite | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly classe = signal<number | null>(null);
  protected readonly filtre = signal('tous');
  protected readonly q = signal('');
  protected readonly envoi = signal(false);

  ngOnInit() {
    this.classe.set(this.classeId() ? Number(this.classeId()) : null);
    this.filtre.set(this.situation() || 'tous');
    this.charger();
  }

  protected filtrees(l: Situation[]) {
    const t = this.q().trim().toLowerCase();
    return t ? l.filter(s => `${s.prenom} ${s.nom} ${s.classe ?? ''}`.toLowerCase().includes(t)) : l;
  }

  protected changer(classe: number | null, filtre: string) {
    this.classe.set(classe);
    this.filtre.set(filtre);
    this.router.navigate([], { queryParams: { classeId: classe, situation: filtre === 'tous' ? null : filtre }, replaceUrl: true });
    this.charger();
  }

  private charger() {
    let p = new HttpParams().set('filtre', this.filtre());
    if (this.classe() !== null) p = p.set('classeId', this.classe()!);
    this.http.get<AccueilScolarite>('/web-api/direction/scolarite', { params: p }).subscribe({
      next: d => { this.donnees.set(d); this.erreur.set(null); },
      error: e => { this.donnees.set(null); this.erreur.set(e?.error?.message ?? 'Une erreur est survenue.'); },
    });
  }

  protected async relancer(l: Situation[]) {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ message: string }>('/web-api/direction/scolarite/relances',
        { eleveIds: this.filtrees(l).map(s => s.eleveId), classeId: this.classe() }));
      this.retour.ok(r.message);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
