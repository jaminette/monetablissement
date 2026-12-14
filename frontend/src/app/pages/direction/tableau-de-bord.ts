import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe, TitleCasePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { Session } from '../../core/session';
import { TableauDeBord as Donnees } from '../../core/modeles';

@Component({
  selector: 'mt-tableau-de-bord',
  imports: [DecimalPipe, TitleCasePipe, RouterLink],
  template: `
<main class="mt-home">
  <div class="mt-acc-tete">
    <div>
      <div class="date">{{ date }}</div>
      <h1>Tableau de bord</h1>
      <p class="sous">La situation de l'établissement aujourd'hui.</p>
    </div>
    <div class="mt-actions">
      <a href="/dirigeant/cours/nouveau" class="mt-btn2"><i class="fas fa-calendar-plus"></i>Planifier un cours</a>
      <a routerLink="/direction/eleves/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Inscrire un {{ libEleve() }}</a>
    </div>
  </div>

  @if (erreur()) { <div class="mt-alert late mb-3" role="alert"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
  @if (d(); as d) {
    @if (etapesFaites() < d.miseEnService.length) {
      <section class="mt-card mb-3">
        <div class="mt-card-h">
          <div><h2><i class="fas fa-flag-checkered"></i>Mise en service</h2>
            <p class="ds">{{ etapesFaites() }} étape(s) sur {{ d.miseEnService.length }} : configurez l'établissement selon vos besoins.</p></div>
        </div>
        <ol class="mt-steps">
          @for (e of d.miseEnService; track e.titre; let i = $index) {
            <li [class.fait]="e.fait">
              <span class="n">@if (e.fait) { <i class="fas fa-check"></i> } @else { {{ i + 1 }} }</span>
              <div class="grow"><div class="mt-t1">{{ e.titre }}</div></div>
              @if (e.fait) { <span class="mt-pill ok">Fait</span> } @else { <a class="mt-btn sm" [href]="e.lien">Commencer</a> }
            </li>
          }
        </ol>
      </section>
    }

    <section class="mt-acc-kpis" aria-label="Indicateurs">
      <a routerLink="/direction/eleves" class="mt-acc-kpi"><div class="tx"><div class="t">{{ libEleve() | titlecase }}s inscrits</div>
        <div class="v">{{ d.eleves | number }}</div><div class="a">Voir la liste</div></div></a>
      <a href="/dirigeant/enseignants" class="mt-acc-kpi"><div class="tx"><div class="t">Enseignants</div>
        <div class="v">{{ d.enseignants | number }}</div>
        <div class="a">{{ d.enseignants > 0 ? (d.eleves / d.enseignants | number: '1.1-1') + ' ' + libEleve() + 's par enseignant' : 'Aucun enseignant' }}</div></div></a>
      <a href="/dirigeant/parents" class="mt-acc-kpi"><div class="tx"><div class="t">Comptes parents</div>
        <div class="v">{{ d.parents | number }}</div><div class="a">Familles rattachées</div></div></a>
      <a href="/dirigeant/classes" class="mt-acc-kpi"><div class="tx"><div class="t">Classes</div>
        <div class="v">{{ d.classes | number }}</div>
        <div class="a">{{ d.classes > 0 ? (d.eleves / d.classes | number: '1.1-1') + ' en moyenne' : 'Aucune classe' }}</div></div></a>
    </section>

    <div class="mt-acc-grille">
      <div class="mt-acc-col">
        <section class="mt-card">
          <div class="mt-card-h">
            <div><h2><i class="fas fa-chart-bar"></i>Effectif par classe</h2><p class="ds">Part des inscrits dans chaque classe</p></div>
            <div class="mt-actions"><a href="/dirigeant/classes" class="mt-btn2 sm">Gérer les classes</a></div>
          </div>
          <div class="mt-card-b">
            @for (c of d.effectifs; track c.id) {
              <div class="mt-bar"><span class="nm">{{ c.nom }}</span>
                <span class="tr"><i [style.width.%]="d.eleves ? c.eleves * 100 / d.eleves : 0"></i></span><span class="vv">{{ c.eleves }}</span></div>
            } @empty {
              <div class="mt-empty"><div class="ic"><i class="fas fa-door-open"></i></div><h3>Aucune classe</h3>
                <p>Créez vos classes pour y inscrire des {{ libEleve() }}s.</p>
                <a href="/dirigeant/classes/nouvelle" class="mt-btn"><i class="fas fa-plus"></i>Nouvelle classe</a></div>
            }
          </div>
        </section>
      </div>
      <aside class="mt-acc-col">
        @for (bloc of blocs(); track bloc.titre) {
          <section class="mt-card">
            <div class="mt-card-h"><div><h2><i class="fas" [class]="bloc.icone"></i>{{ bloc.titre }}</h2>
              <p class="ds">{{ bloc.taches.length }} élément(s)</p></div></div>
            @if (bloc.taches.length) {
              <ul class="list-unstyled m-0">
                @for (t of bloc.taches; track $index) {
                  <li class="d-flex align-items-center gap-2 px-3 py-2 border-top">
                    <div class="grow flex-grow-1"><a class="mt-t1 text-decoration-none" [href]="t.lien">{{ t.titre }}</a>
                      @if (t.detail) { <div class="mt-t2">{{ t.detail }}</div> }</div>
                    @if (t.etiquette) { <span class="mt-pill" [class.late]="t.enRetard">{{ t.etiquette }}</span> }
                  </li>
                }
              </ul>
            } @else { <div class="mt-empty"><div class="ic"><i class="fas fa-check"></i></div><h3>Rien en attente</h3></div> }
          </section>
        }
      </aside>
    </div>
  } @else if (!erreur()) { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class TableauDeBord {
  private readonly session = inject(Session);
  protected readonly date = (() => {
    const t = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }).format(new Date());
    return t.charAt(0).toUpperCase() + t.slice(1);
  })();
  protected readonly d = signal<Donnees | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly libEleve = computed(() => (this.session.etat()?.libEleve ?? 'Élève').toLowerCase());
  protected readonly etapesFaites = computed(() => this.d()?.miseEnService.filter(e => e.fait).length ?? 0);
  protected readonly blocs = computed(() => {
    const d = this.d();
    if (!d) return [];
    return [
      { titre: 'À valider', icone: 'fa-circle-check', taches: d.validations },
      { titre: 'À faire', icone: 'fa-list-check', taches: d.taches },
    ];
  });

  constructor() {
    inject(HttpClient).get<Donnees>('/web-api/direction/tableau-de-bord').subscribe({
      next: d => this.d.set(d),
      error: e => this.erreur.set(e.status === 403 ? "Le tableau de bord ne fait pas partie de vos droits d'accès." : 'Impossible de charger le tableau de bord.'),
    });
  }
}
