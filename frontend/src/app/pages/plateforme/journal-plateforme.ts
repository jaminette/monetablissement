import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Retour } from '../../core/retour';
import { JournalPlateforme as Donnees } from './modeles';

function iso(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/** Journal du back-office : actions des administrateurs, connexions à la plateforme, tâches automatiques. */
@Component({
  selector: 'mt-plateforme-journal',
  imports: [DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Journal de la plateforme</span></div>
  <span class="mt-count">{{ d()?.total ?? 0 }} ligne(s)</span>
  <a class="mt-btn2 ms-auto" [href]="'/web-api/plateforme/journal/export.csv?' + filtres().toString()"><i class="fas fa-file-csv"></i>Exporter</a>
</div></div>
<main class="mt-page">
  <p class="mt-muted">Actions du back-office : établissements, abonnements, factures, comptes, sauvegardes, connexions des administrateurs.
    Le journal propre à chaque établissement reste réservé à sa direction.</p>
  @if (echecs().length) {
    <div class="mt-alert late mb-3" role="status"><i class="fas fa-shield-halved"></i>
      <div><b>Échecs de connexion ces dernières 24 h :</b>
        @for (e of echecs(); track e.compte; let dernier = $last) { {{ e.compte }} ({{ e.n }}){{ dernier ? '.' : ', ' }} }
        Plusieurs échecs sur un même compte peuvent signaler une tentative d'intrusion.</div></div>
  }
  <form class="mt-card mb-3" (ngSubmit)="charger()">
    <div class="mt-card-b d-flex flex-wrap gap-2 align-items-end">
      <div class="mt-field mb-0"><label for="du">Du</label><input class="form-control" type="date" id="du" name="du" [(ngModel)]="du"></div>
      <div class="mt-field mb-0"><label for="au">Au</label><input class="form-control" type="date" id="au" name="au" [(ngModel)]="au"></div>
      <div class="mt-field mb-0 flex-grow-1"><label for="q">Rechercher</label>
        <input class="form-control" id="q" name="q" [(ngModel)]="q" placeholder="Personne, établissement, n° de facture, adresse IP…"></div>
      <button class="mt-btn" type="submit"><i class="fas fa-filter"></i>Filtrer</button>
    </div>
  </form>
  <section class="mt-card">
    @if (d(); as d) {
      <div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Date</th><th>Auteur</th><th>Action</th><th>Détail</th><th>Adresse IP</th></tr></thead>
        <tbody>
          @for (j of d.lignes; track $index) {
            <tr>
              <td class="mt-num" style="white-space:nowrap">{{ j.quand | date: 'dd/MM/yyyy HH:mm' }}</td>
              <td><span class="mt-t1">{{ j.nomAuteur || j.auteur }}</span>@if (j.nomAuteur) { <div class="mt-t2">{{ j.auteur }}</div> }</td>
              <td style="white-space:nowrap"><i class="fas me-2 text-secondary" [class]="j.icone" [title]="j.domaine"></i>
                <span [class.text-danger]="j.action === 'Échec de connexion'" [class.fw-semibold]="j.action === 'Échec de connexion'">{{ j.action }}</span></td>
              <td class="mt-t2" style="max-width:460px;word-break:break-word">{{ j.detail }}</td>
              <td class="mt-num mt-t2">{{ j.ip }}</td>
            </tr>
          }
        </tbody>
      </table>
      @if (!d.lignes.length) {
        <div class="mt-empty"><div class="ic"><i class="fas fa-clock-rotate-left"></i></div>
          <h3>Aucune action sur cette période</h3><p>Élargissez les dates ou retirez la recherche.</p></div>
      }
      @if (d.total > d.lignes.length) { <p class="mt-t2 p-3 mb-0">Seules les {{ d.lignes.length }} plus récentes sont affichées : exportez pour tout obtenir.</p> }
      </div>
    } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
  </section>
</main>`,
})
export class JournalPlateformePage {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly filtres = signal(new HttpParams());
  protected readonly echecs = computed(() => Object.entries(this.d()?.echecs24h ?? {}).map(([compte, n]) => ({ compte, n })));
  protected au = iso(new Date());
  protected du = iso(new Date(Date.now() - 29 * 86400000));
  protected q = '';

  constructor() {
    this.charger();
  }

  protected charger() {
    let p = new HttpParams().set('du', this.du).set('au', this.au);
    if (this.q.trim()) p = p.set('q', this.q.trim());
    this.filtres.set(p);
    this.http.get<Donnees>('/web-api/plateforme/journal', { params: p }).subscribe({
      next: d => this.d.set(d),
      error: e => this.retour.erreur(e),
    });
  }
}
