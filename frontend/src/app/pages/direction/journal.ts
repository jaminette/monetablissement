import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, KeyValuePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Journal as Donnees } from '../../core/modeles';

function iso(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

@Component({
  selector: 'mt-journal',
  imports: [DatePipe, KeyValuePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Journal des actions</span></div>
  <span class="mt-count">{{ d()?.total ?? 0 }} ligne(s)</span>
  <a class="mt-btn2 ms-auto" [href]="'/dirigeant/journal/export.csv?' + filtres().toString()"><i class="fas fa-file-csv"></i>Exporter</a>
</div></div>
<main class="mt-page">
  @if (d(); as d) {
    @if ((d.echecs24h | keyvalue).length) {
      <div class="mt-alert late mb-3" role="status"><i class="fas fa-shield-halved"></i>
        <div><b>Échecs de connexion ces dernières 24 h :</b>
          @for (e of d.echecs24h | keyvalue; track e.key; let dernier = $last) { {{ e.key }} ({{ e.value }}){{ dernier ? '.' : ', ' }} }
          Plusieurs échecs sur un même compte peuvent signaler une tentative d'intrusion.</div></div>
    }
  }
  <form class="mt-card mb-3" (ngSubmit)="charger()">
    <div class="mt-card-b d-flex flex-wrap gap-2 align-items-end">
      <div class="mt-field mb-0"><label for="du">Du</label><input class="form-control" type="date" id="du" name="du" [(ngModel)]="du"></div>
      <div class="mt-field mb-0"><label for="au">Au</label><input class="form-control" type="date" id="au" name="au" [(ngModel)]="au"></div>
      <div class="mt-field mb-0"><label for="dom">Domaine</label>
        <select class="form-select" id="dom" name="domaine" [(ngModel)]="domaine"><option value="">Tous</option>
          @for (o of domaines(); track o.code) { <option [value]="o.code">{{ o.libelle }}</option> }</select></div>
      <div class="mt-field mb-0 flex-grow-1"><label for="q">Rechercher</label>
        <input class="form-control" id="q" name="q" [(ngModel)]="q" placeholder="Personne, action, n° de reçu, adresse IP…"></div>
      <button class="mt-btn" type="submit"><i class="fas fa-filter"></i>Filtrer</button>
    </div>
  </form>
  <section class="mt-card">
    @if (d(); as d) {
      <div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>Date</th><th>Auteur</th><th>Domaine</th><th>Action</th><th>Détail</th><th>Adresse IP</th></tr></thead>
        <tbody>
          @for (j of d.lignes; track $index) {
            <tr>
              <td class="mt-num" style="white-space:nowrap">{{ j.quand | date: 'dd/MM/yyyy HH:mm' }}</td>
              <td><span class="mt-t1">{{ j.nomAuteur || j.auteur }}</span>@if (j.nomAuteur) { <div class="mt-t2">{{ j.auteur }}</div> }</td>
              <td style="white-space:nowrap"><i class="fas me-1 text-secondary" [class]="j.icone"></i>{{ j.domaineLibelle }}</td>
              <td><span [class.text-danger]="j.action === 'Échec de connexion'" [class.fw-semibold]="j.action === 'Échec de connexion'">{{ j.action }}</span></td>
              <td class="mt-t2" style="max-width:420px;word-break:break-word">{{ j.detail }}</td>
              <td class="mt-num mt-t2">{{ j.ip }}</td>
            </tr>
          }
        </tbody>
      </table>
      @if (!d.lignes.length) {
        <div class="mt-empty"><div class="ic"><i class="fas fa-clock-rotate-left"></i></div>
          <h3>Aucune action sur cette période</h3><p>Élargissez les dates ou retirez un filtre.</p></div>
      }
      @if (d.total > 500) { <p class="mt-t2 p-3 mb-0">Seules les 500 plus récentes sont affichées : exportez pour tout obtenir.</p> }
      </div>
    } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
  </section>
</main>`,
})
export class Journal {
  private readonly http = inject(HttpClient);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly filtres = signal(new HttpParams());
  protected readonly domaines = computed(() => (this.d()?.domaines ?? []).map(o => {
    const [code, libelle] = o.nom.split('|');
    return { code, libelle };
  }));
  protected au = iso(new Date());
  protected du = iso(new Date(Date.now() - 6 * 86400000));
  protected domaine = '';
  protected q = '';

  constructor() {
    this.charger();
  }

  protected charger() {
    let p = new HttpParams().set('du', this.du).set('au', this.au);
    if (this.domaine) p = p.set('domaine', this.domaine);
    if (this.q.trim()) p = p.set('q', this.q.trim());
    this.filtres.set(p);
    this.http.get<Donnees>('/web-api/direction/journal', { params: p }).subscribe(d => this.d.set(d));
  }
}
