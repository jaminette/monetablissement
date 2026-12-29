import { Component, computed, inject, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { MontantPipe, montant } from '../../core/montant';
import { GraphiqueRevenus } from './graphique-revenus';
import { EtablissementLigne, Synthese, Tableau, depuis, jour } from './modeles';

interface Tache { id: number; nom: string; motif: string; urgent: boolean; ordre: number; }

/** Accueil de la plateforme : revenus, établissements à suivre, échéances et activité récente. */
@Component({
  selector: 'mt-plateforme-accueil',
  imports: [DecimalPipe, RouterLink, MontantPipe, GraphiqueRevenus],
  template: `
<main class="mt-home">
  <div class="mt-acc-tete">
    <div>
      <div class="date">{{ date }}</div>
      <h1>Plateforme Smart Academy</h1>
      <p class="sous">Vos établissements clients, leurs abonnements et l'activité du back-office.</p>
    </div>
    <div class="mt-actions">
      <a href="/web-api/plateforme/etablissements/export.csv" class="mt-btn2"><i class="fas fa-file-csv"></i>Exporter</a>
      <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a>
    </div>
  </div>

  @if (erreur()) { <div class="mt-alert late mb-3" role="alert"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
  @if (d(); as d) {
    @if (t(); as t) {
      <section class="mt-acc-hero">
        <div>
          <div class="etat">{{ d.actifs }} établissement(s) actif(s) · {{ abonnes() }} abonné(s)</div>
          <div class="titre">{{ t.revenuMensuel | montant: 'FCFA' }} <span class="mt-hero-unite">/ mois</span></div>
          <div class="det">Revenu récurrent des abonnements actifs, soit {{ t.revenuMensuel * 12 | montant: 'FCFA' }} sur un an.</div>
        </div>
        <div class="mt-actions">
          <a routerLink="/plateforme/factures" class="mt-btn"><i class="fas fa-file-invoice-dollar"></i>Factures</a>
          <a routerLink="/plateforme/formules" class="mt-btn2"><i class="fas fa-tags"></i>Formules</a>
        </div>
      </section>
    }

    <section class="mt-acc-kpis" aria-label="Indicateurs">
      <a routerLink="/plateforme/etablissements" class="mt-acc-kpi"><div class="tx"><div class="t">Établissements</div>
        <div class="v">{{ d.etablissements | number }}</div>
        <div class="a">{{ d.actifs }} actif(s){{ d.suspendus ? ' · ' + d.suspendus + ' suspendu(s)' : '' }}{{ nouveaux() ? ' · +' + nouveaux() + ' ce mois' : '' }}</div></div></a>
      <div class="mt-acc-kpi"><div class="tx"><div class="t">Élèves sur la plateforme</div>
        <div class="v">{{ d.eleves | number }}</div><div class="a">{{ d.enseignants | number }} enseignant(s) · {{ d.parents | number }} parent(s)</div></div></div>
      @if (t(); as t) {
        <a routerLink="/plateforme/factures" class="mt-acc-kpi"><div class="tx"><div class="t">Encaissé ce mois</div>
          <div class="v">{{ t.encaisseMois | montant }}</div>
          <div class="a">@if (evolution() !== null) { <span [class.mt-hausse]="evolution()! >= 0" [class.mt-baisse]="evolution()! < 0">{{ evolution()! >= 0 ? '+' : '' }}{{ evolution() }} %</span> par rapport au mois dernier }
            @else { FCFA · {{ t.factureMois | montant: 'FCFA' }} facturés }</div></div></a>
        <a routerLink="/plateforme/factures" [queryParams]="{ statut: 'EN_RETARD' }" class="mt-acc-kpi"><div class="tx"><div class="t">Taux de recouvrement</div>
          <div class="v">{{ t.recouvrement }} %</div>
          <div class="a">{{ d.enRetard ? (d.enRetard | montant: 'FCFA') + ' en retard' : 'Aucun retard' }}</div>
          <div class="jauge"><i [style.width.%]="t.recouvrement" [class.mt-jauge-alerte]="t.recouvrement < 80"></i></div></div></a>
      }
    </section>

    <div class="mt-acc-grille">
      <div class="mt-acc-col">
        @if (t(); as t) {
          <section class="mt-card">
            <div class="mt-card-h"><div><h2><i class="fas fa-chart-column"></i>Revenus sur 12 mois</h2>
              <p class="ds">Factures émises et paiements reçus, mois par mois.</p></div>
              <div class="ms-auto mt-t2 text-end">Ce mois : <b>{{ t.factureMois | montant: 'FCFA' }}</b> facturés</div></div>
            <mt-graphique-revenus [mois]="t.revenus" />
          </section>
        }

        <section class="mt-card">
          <div class="mt-card-h"><div><h2><i class="fas fa-building-columns"></i>Principaux établissements</h2>
            <p class="ds">Les plus grands effectifs, avec leur abonnement et ce qu'ils doivent.</p></div>
            <a routerLink="/plateforme/etablissements" class="mt-btn2 sm ms-auto">Tout voir</a></div>
          @if (d.liste.length) {
            <div class="mt-scroll"><table class="mt-table">
              <thead><tr><th>Établissement</th><th>État</th><th class="mt-num">Élèves</th><th>Abonnement</th>
                <th class="mt-num">Dû à la plateforme</th><th>Dernière activité</th></tr></thead>
              <tbody>
                @for (e of principaux(); track e.id) {
                  <tr class="click" (click)="router.navigate(['/plateforme/etablissements', e.id])">
                    <td><div class="mt-t1">{{ e.nom }}</div><div class="mt-t2">{{ e.ville || e.code }}</div></td>
                    <td><span class="mt-pill" [class.ok]="e.statut === 'ACTIF'" [class.late]="e.statut === 'SUSPENDU'">{{ e.statutLibelle }}</span></td>
                    <td class="mt-num">{{ e.eleves | number }}</td>
                    <td>@if (e.formule) { {{ e.formule }} <span class="mt-t2">· {{ e.periodicite }}</span> }
                      @else { <span class="mt-pill warn">Aucun</span> }</td>
                    <td class="mt-num">@if (e.enRetard) { <span class="mt-pill late" [title]="'Retard de ' + e.joursRetard + ' jour(s)'">{{ e.enRetard | montant: 'FCFA' }}</span> }
                      @else if (e.du) { {{ e.du | montant: 'FCFA' }} } @else { — }</td>
                    <td>{{ depuis(e.derniereActivite) }}</td>
                  </tr>
                }
              </tbody>
            </table></div>
          } @else {
            <div class="mt-empty"><div class="ic"><i class="fas fa-building-columns"></i></div><h3>Aucun établissement</h3>
              <p>Créez le premier établissement client et le compte de son chef d'établissement.</p>
              <a routerLink="/plateforme/etablissements/nouveau" class="mt-btn"><i class="fas fa-plus"></i>Nouvel établissement</a></div>
          }
        </section>
      </div>

      <div class="mt-acc-col">
        <section class="mt-card">
          <div class="mt-card-h"><div><h2><i class="fas fa-list-check"></i>À traiter</h2></div>
            @if (taches().length) { <span class="mt-pill late ms-auto">{{ taches().length }}</span> }</div>
          @if (taches().length) {
            <ul class="mt-acc-liste">
              @for (x of taches().slice(0, 7); track x.id + x.motif) {
                <li [class.urgent]="x.urgent"><a [routerLink]="['/plateforme/etablissements', x.id]"><span class="pt"></span>
                  <span class="tx"><b>{{ x.nom }}</b><span>{{ x.motif }}</span></span><span class="go">Ouvrir</span></a></li>
              }
            </ul>
            @if (taches().length > 7) { <p class="mt-t2 px-3 pb-3 mb-0">Et {{ taches().length - 7 }} autre(s) point(s) dans la liste des établissements.</p> }
          } @else {
            <div class="mt-acc-calme"><i class="fas fa-circle-check fa-2x" style="color:var(--mt-ok)"></i><b>Tout est en ordre</b>
              Aucun retard, chaque établissement a un abonnement et une direction.</div>
          }
        </section>

        @if (t(); as t) {
          <section class="mt-card">
            <div class="mt-card-h"><div><h2><i class="fas fa-calendar-day"></i>Échéances</h2></div>
              <a routerLink="/plateforme/factures" [queryParams]="{ statut: 'IMPAYEES' }" class="mt-btn2 sm ms-auto">Tout voir</a></div>
            @if (t.echeances.length) {
              <ul class="mt-acc-liste">
                @for (f of t.echeances; track f.id) {
                  <li [class.urgent]="f.statut === 'EN_RETARD'"><a [routerLink]="['/plateforme/etablissements', f.etablissementId]"><span class="pt"></span>
                    <span class="tx"><b>{{ f.etablissement }}</b><span>{{ f.numero }} · {{ echeance(f.jours, f.echeance) }}</span></span>
                    <span class="go">{{ f.reste | montant }}</span></a></li>
                }
              </ul>
            } @else { <div class="mt-acc-calme">Aucune facture à encaisser.</div> }
          </section>
        }

        @if (formules().length) {
          <section class="mt-card">
            <div class="mt-card-h"><div><h2><i class="fas fa-tags"></i>Répartition par formule</h2></div></div>
            <div class="mt-card-b"><div class="mt-acc-effectifs">
              @for (f of formules(); track f.nom) {
                <div class="l"><b [title]="f.nom">{{ f.nom }}</b><span class="tr"><i [style.width.%]="f.part" [class.mt-barre-vide]="f.vide"></i></span><span class="n">{{ f.n }}</span></div>
              }
            </div></div>
          </section>
        }

        @if (t(); as t) {
          <section class="mt-card">
            <div class="mt-card-h"><div><h2><i class="fas fa-clock-rotate-left"></i>Activité récente</h2></div>
              <a routerLink="/plateforme/journal" class="mt-btn2 sm ms-auto">Journal</a></div>
            @if (t.activite.length) {
              <ul class="mt-fil">
                @for (a of t.activite; track $index) {
                  <li><span class="ic"><i class="fas" [class]="a.icone"></i></span>
                    <span class="tx"><b>{{ a.action }}</b>@if (a.detail) { <span class="dt">{{ a.detail }}</span> }
                      <span>{{ a.auteur }} · {{ depuis(a.quand) }}</span></span></li>
                }
              </ul>
            } @else { <div class="mt-acc-calme">Aucune action pour l'instant.</div> }
          </section>
        }
      </div>
    </div>
  } @else if (!erreur()) { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class AccueilPlateforme {
  private readonly http = inject(HttpClient);
  protected readonly router = inject(Router);
  protected readonly d = signal<Synthese | null>(null);
  protected readonly t = signal<Tableau | null>(null);
  protected readonly erreur = signal('');
  protected readonly jour = jour;
  protected readonly depuis = depuis;
  protected readonly date = new Date().toLocaleDateString('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });

  protected readonly abonnes = computed(() => (this.d()?.liste ?? []).filter(e => e.formule).length);
  protected readonly nouveaux = computed(() => {
    const m = new Date().toISOString().slice(0, 7);
    return (this.d()?.liste ?? []).filter(e => e.creeLe?.startsWith(m)).length;
  });
  protected readonly evolution = computed(() => {
    const t = this.t();
    if (!t || !t.encaisseMoisPrecedent) return null;
    return Math.round(((t.encaisseMois - t.encaisseMoisPrecedent) / t.encaisseMoisPrecedent) * 100);
  });
  protected readonly principaux = computed(() => [...(this.d()?.liste ?? [])]
    .sort((a, b) => b.eleves - a.eleves || a.nom.localeCompare(b.nom)).slice(0, 6));

  /** Points à suivre, les plus urgents d'abord. */
  protected readonly taches = computed<Tache[]>(() => {
    const t: Tache[] = [];
    const il30j = Date.now() - 30 * 86400000;
    for (const e of this.d()?.liste ?? []) {
      if (e.enRetard) t.push({ id: e.id, nom: e.nom, motif: `${montant(e.enRetard, 'FCFA')} en retard depuis ${e.joursRetard} jour(s)`, urgent: true, ordre: 0 });
      if (e.statut === 'SUSPENDU') t.push({ id: e.id, nom: e.nom, motif: 'Accès suspendu' + (e.motifSuspension ? ' · ' + e.motifSuspension : ''), urgent: false, ordre: 1 });
      if (!e.dirigeant) t.push({ id: e.id, nom: e.nom, motif: 'Aucun compte de direction', urgent: true, ordre: 2 });
      if (!e.formule && e.statut === 'ACTIF') t.push({ id: e.id, nom: e.nom, motif: 'Sans abonnement : rien n\'est facturé', urgent: false, ordre: 3 });
      if (e.statut === 'ACTIF' && (!e.derniereActivite || new Date(e.derniereActivite).getTime() < il30j)) {
        t.push({ id: e.id, nom: e.nom, motif: e.derniereActivite ? 'Aucune activité depuis le ' + jour(e.derniereActivite) : 'Jamais utilisé', urgent: false, ordre: 4 });
      }
    }
    return t.sort((a, b) => a.ordre - b.ordre);
  });

  protected readonly formules = computed(() => {
    const liste: EtablissementLigne[] = this.d()?.liste ?? [];
    if (!liste.length) return [];
    const n = new Map<string, number>();
    for (const e of liste) n.set(e.formule ?? '', (n.get(e.formule ?? '') ?? 0) + 1);
    const max = Math.max(...n.values());
    return [...n.entries()].sort((a, b) => (a[0] === '' ? 1 : b[0] === '' ? -1 : b[1] - a[1]))
      .map(([nom, c]) => ({ nom: nom || 'Sans abonnement', n: c, part: (c / max) * 100, vide: !nom }));
  });

  constructor() {
    this.charger();
  }

  private async charger() {
    try {
      const [d, t] = await Promise.all([
        firstValueFrom(this.http.get<Synthese>('/web-api/plateforme/synthese')),
        firstValueFrom(this.http.get<Tableau>('/web-api/plateforme/tableau')),
      ]);
      this.d.set(d);
      this.t.set(t);
    } catch {
      this.erreur.set('Les chiffres de la plateforme n\'ont pas pu être chargés.');
    }
  }

  protected echeance(jours: number, date: string): string {
    if (jours < 0) return `en retard de ${-jours} jour(s)`;
    if (jours === 0) return 'échéance aujourd\'hui';
    if (jours === 1) return 'échéance demain';
    return `échéance le ${jour(date)}`;
  }
}
