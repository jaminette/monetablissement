import { RouterLink } from '@angular/router';
import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Session } from '../../core/session';
import { LigneEleve, Option } from '../../core/modeles';

@Component({
  selector: 'mt-eleves',
  imports: [RouterLink, DatePipe, FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">{{ libEleves() }}</span></div>
  <span class="mt-count">{{ lignes().length }}</span>
  <div class="mt-search ms-auto"><i class="fas fa-magnifying-glass"></i>
    <input type="search" placeholder="Nom, matricule, e-mail…" aria-label="Rechercher" [(ngModel)]="q" (ngModelChange)="rechercher()"></div>
  <a class="mt-btn" routerLink="/direction/eleves/nouveau"><i class="fas fa-plus"></i>Inscrire</a>
</div></div>
<main class="mt-page">
  <div class="d-flex flex-wrap gap-2 mb-3">
    <select class="form-select w-auto" aria-label="Classe" [(ngModel)]="classeId" (ngModelChange)="charger()">
      <option [ngValue]="null">Toutes les classes</option>
      <option [ngValue]="0">Sans classe</option>
      @for (c of classes(); track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }
    </select>
  </div>
  <section class="mt-card">
    @if (charge()) {
      <div class="mt-scroll"><table class="mt-table">
        <thead><tr><th>{{ libEleve() }}</th><th>Matricule</th><th>Classe</th><th>Naissance</th><th>Parent</th><th class="act"></th></tr></thead>
        <tbody>
          @for (e of lignes(); track e.id) {
            <tr>
              <td><div class="mt-who">
                <span class="mt-av sm">@if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ (e.prenom || '').charAt(0) }}{{ (e.nom || '').charAt(0) }} }</span>
                <div><div class="mt-t1">{{ e.prenom }} {{ e.nom }}</div><div class="mt-t2">{{ e.email }}</div></div></div></td>
              <td class="mt-num">{{ e.matricule || '—' }}</td>
              <td>@if (e.classe) { <span class="mt-pill info">{{ e.classe }}</span> } @else { <span class="mt-pill warn">Sans classe</span> }</td>
              <td class="mt-num">{{ e.dateNaissance ? (e.dateNaissance | date: 'dd/MM/yyyy') : '—' }}</td>
              <td>{{ e.parent || '—' }}@if (e.telephoneParent) { <div class="mt-t2">{{ e.telephoneParent }}</div> }</td>
              <td class="act">
                <a class="mt-ib" [routerLink]="['/direction/eleves', e.id, 'carte']" title="Carte scolaire" aria-label="Carte scolaire"><i class="fas fa-id-card"></i></a>
                <a class="mt-ib" [routerLink]="['/direction/eleves', e.id]" title="Ouvrir la fiche" aria-label="Ouvrir la fiche"><i class="fas fa-chevron-right"></i></a>
              </td>
            </tr>
          }
        </tbody>
      </table></div>
      @if (!lignes().length) {
        <div class="mt-empty"><div class="ic"><i class="fas fa-user-graduate"></i></div>
          <h3>Aucun résultat</h3><p>Modifiez la recherche ou la classe.</p></div>
      }
    } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
  </section>
</main>`,
})
export class Eleves {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly lignes = signal<LigneEleve[]>([]);
  protected readonly classes = signal<Option[]>([]);
  protected readonly charge = signal(false);
  protected readonly libEleve = computed(() => this.session.etat()?.libEleve ?? 'Élève');
  protected readonly libEleves = computed(() => this.libEleve() + 's');
  protected q = '';
  protected classeId: number | null = null;
  private minuterie?: ReturnType<typeof setTimeout>;

  constructor() {
    this.http.get<Option[]>('/web-api/direction/classes').subscribe(c => this.classes.set(c));
    this.charger();
  }

  protected rechercher() {
    clearTimeout(this.minuterie);
    this.minuterie = setTimeout(() => this.charger(), 250);
  }

  protected charger() {
    let p = new HttpParams();
    if (this.q.trim()) p = p.set('q', this.q.trim());
    if (this.classeId !== null) p = p.set('classeId', this.classeId);
    this.http.get<LigneEleve[]>('/web-api/direction/eleves', { params: p }).subscribe(l => {
      this.lignes.set(l);
      this.charge.set(true);
    });
  }
}
