import { Component, computed, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Session } from '../../core/session';
import { Panneau } from '../../core/modeles';
import { RetourUi } from '../../partage/retour-ui';

interface Lien { titre: string; icone: string; module: string | null; route?: string; href?: string; groupe?: string; }

/** Menu de l'espace Direction : les pages déjà en Angular s'ouvrent ici, les autres restent servies par le serveur. */
const MENU: Lien[] = [
  { titre: 'Tableau de bord', icone: 'fa-chart-pie', module: 'PILOTAGE', route: '/direction', href: '/dirigeant/dashboard' },
  { titre: 'Statistiques', icone: 'fa-chart-column', module: 'PILOTAGE', route: '/direction/statistiques', href: '/dirigeant/statistiques' },
  { groupe: 'Scolarité', titre: 'Élèves', icone: 'fa-user-graduate', module: 'ELEVES', route: '/direction/eleves', href: '/dirigeant/eleves' },
  { titre: 'Filières', icone: 'fa-sitemap', module: 'PEDAGOGIE', route: '/direction/filieres', href: '/dirigeant/filieres' },
  { titre: 'Classes', icone: 'fa-door-open', module: 'PEDAGOGIE', route: '/direction/classes', href: '/dirigeant/classes' },
  { titre: 'Matières', icone: 'fa-layer-group', module: 'PEDAGOGIE', route: '/direction/matieres', href: '/dirigeant/matieres' },
  { titre: 'Cours', icone: 'fa-book-open', module: 'PEDAGOGIE', route: '/direction/cours', href: '/dirigeant/cours' },
  { titre: 'Emplois du temps', icone: 'fa-calendar-week', module: 'PEDAGOGIE', route: '/direction/cours/emploi-du-temps', href: '/dirigeant/cours/emploi-du-temps' },
  { groupe: 'Personnes', titre: 'Enseignants', icone: 'fa-chalkboard-user', module: 'PERSONNEL', route: '/direction/enseignants', href: '/dirigeant/enseignants' },
  { titre: 'Vacations', icone: 'fa-business-time', module: 'PERSONNEL', route: '/direction/vacations', href: '/dirigeant/vacations' },
  { titre: 'Personnel et accès', icone: 'fa-id-badge', module: null, route: '/direction/personnel', href: '/dirigeant/personnel' },
  { titre: 'Parents', icone: 'fa-people-roof', module: 'ELEVES', route: '/direction/parents', href: '/dirigeant/parents' },
  { groupe: 'Vie scolaire', titre: 'Discipline', icone: 'fa-scale-balanced', module: 'VIE_SCOLAIRE', route: '/direction/discipline', href: '/dirigeant/discipline' },
  { titre: 'Cahiers de textes', icone: 'fa-book', module: 'VIE_SCOLAIRE', route: '/direction/cahier', href: '/dirigeant/cahier' },
  { titre: 'Conseils de classe', icone: 'fa-users-rectangle', module: 'PEDAGOGIE', route: '/direction/conseil', href: '/dirigeant/conseil' },
  { groupe: 'Gestion', titre: 'Inscriptions', icone: 'fa-file-signature', module: 'ELEVES', route: '/direction/inscriptions', href: '/dirigeant/inscriptions' },
  { titre: 'Scolarité et caisse', icone: 'fa-coins', module: 'FINANCES', route: '/direction/scolarite', href: '/dirigeant/scolarite' },
  { titre: 'Banque', icone: 'fa-building-columns', module: 'FINANCES', route: '/direction/banque', href: '/dirigeant/banque' },
  { titre: 'Bulletins', icone: 'fa-file-lines', module: 'PEDAGOGIE', route: '/direction/bulletins', href: '/dirigeant/bulletins' },
  { titre: 'Barème et notation', icone: 'fa-ruler', module: 'PEDAGOGIE', route: '/direction/bareme', href: '/dirigeant/bareme' },
  { titre: 'Années scolaires', icone: 'fa-calendar-days', module: 'PEDAGOGIE', route: '/direction/annees', href: '/dirigeant/annees' },
  { titre: 'Paramètres', icone: 'fa-gear', module: null, route: '/direction/parametres', href: '/dirigeant/parametres' },
  { titre: 'Journal des actions', icone: 'fa-clock-rotate-left', module: null, route: '/direction/journal', href: '/dirigeant/journal' },
  { titre: 'Sauvegardes', icone: 'fa-database', module: null, route: '/direction/sauvegardes', href: '/dirigeant/sauvegardes' },
];

@Component({
  selector: 'mt-coque',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, RetourUi],
  host: { '(document:click)': 'fermer($event)' },
  template: `
<header class="mt-shell" data-espace="dirigeant">
  <div class="mt-topmob">
    <button type="button" class="mt-burger" aria-controls="mtSide" [attr.aria-expanded]="menuOuvert()" aria-label="Ouvrir le menu" (click)="basculerMenu()"><i class="fas fa-bars"></i></button>
    <a routerLink="/direction" class="mt-side-brand"><span class="ic"><i class="fas fa-graduation-cap"></i></span><span class="nm">{{ session.etat()?.nomEtablissement }}</span></a>
    <a class="mt-cloche-b ms-auto" href="/notifications" aria-label="Notifications"><i class="far fa-bell"></i>
      @if (nonLues() > 0) { <b class="nb">{{ nonLues() > 99 ? '99+' : nonLues() }}</b> }</a>
  </div>
  <div class="mt-side-voile" (click)="menuOuvert.set(false)"></div>

  <div class="dropdown mt-cloche mt-cloche-fixe" data-menu>
    <button type="button" class="mt-cloche-b" (click)="basculerCloche()" [attr.aria-expanded]="clocheOuverte()"
            [attr.aria-label]="'Notifications' + (nonLues() > 0 ? ', ' + nonLues() + ' non lue(s)' : '')">
      <i class="far fa-bell"></i>@if (nonLues() > 0) { <b class="nb">{{ nonLues() > 99 ? '99+' : nonLues() }}</b> }</button>
    @if (clocheOuverte()) {
      <div class="dropdown-menu dropdown-menu-end mt-notif-panneau mt-menu-flottant show">
        @if (panneau(); as p) {
          <div class="mt-notif-c">
            <div class="h"><div><h2>Notifications</h2><span>{{ p.nonLues }} {{ p.nonLues > 1 ? 'non lues' : 'non lue' }} · 30 derniers jours</span></div>
              @if (p.nonLues > 0) { <button type="button" class="lire" (click)="toutLire()"><i class="fas fa-check-double"></i>Tout marquer lu</button> }</div>
            <div class="onglets" role="tablist">
              <button type="button" role="tab" [class.on]="filtre() === 'tout'" (click)="filtre.set('tout')">Tout</button>
              <button type="button" role="tab" [class.on]="filtre() === 'nonlues'" (click)="filtre.set('nonlues')">Non lues</button>
              <button type="button" role="tab" [class.on]="filtre() === 'traiter'" (click)="filtre.set('traiter')">À traiter @if (p.aTraiter > 0) { <b>{{ p.aTraiter }}</b> }</button>
            </div>
            <ul class="liste">
              @for (n of notifsVisibles(); track n.id) {
                <li [class.nonlue]="!n.lue"><a [href]="'/notifications/' + n.id">
                  <span class="ic"><i class="fas" [class]="n.icone"></i></span>
                  <span class="tx"><b>{{ n.titre }}</b>@if (n.texte) { <span class="t">{{ n.texte }}</span> }
                    <span class="m"><em>{{ n.typeLibelle }}</em> {{ n.quand }}</span></span>
                  @if (!n.lue) { <span class="pt" aria-label="Non lue"></span> }</a></li>
              }
            </ul>
            <div class="vide" [class.on]="notifsVisibles().length === 0"><i class="far fa-bell-slash"></i><span>Aucune notification</span></div>
            <a class="tout" href="/notifications">Voir tout l'historique</a>
          </div>
        } @else { <div class="mt-notif-charge"><i class="fas fa-circle-notch fa-spin"></i></div> }
      </div>
    }
  </div>

  <aside class="mt-side" id="mtSide" aria-label="Menu principal">
    <a routerLink="/direction" class="mt-side-brand"><span class="ic"><i class="fas fa-graduation-cap"></i></span>
      <span class="nm"><b>MonEtab</b><small>{{ session.etat()?.nomEtablissement }}</small></span></a>
    <span class="mt-side-role">{{ moi()?.admin ? 'Espace Direction' : 'Espace Administration' }}</span>
    <nav class="mt-side-nav">
      @for (l of menu(); track l.titre) {
        @if (l.groupe) { <div class="grp">{{ l.groupe }}</div> }
        @if (l.route) {
          <a [routerLink]="l.route" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: l.route === '/direction' || l.route === '/direction/cours' }" (click)="menuOuvert.set(false)">
            <i class="fas" [class]="l.icone"></i><span>{{ l.titre === 'Élèves' ? libEleves() : l.titre }}</span>
            @if (badge(l)) { <b class="mt-nav-nb">{{ badge(l) }}</b> }</a>
        } @else {
          <a [href]="l.href"><i class="fas" [class]="l.icone"></i><span>{{ l.titre }}</span>
            @if (badge(l)) { <b class="mt-nav-nb">{{ badge(l) }}</b> }</a>
        }
      }
    </nav>
    <div class="dropup mt-side-user" data-menu>
      <button class="mt-user" type="button" (click)="compteOuvert.set(!compteOuvert())" [attr.aria-expanded]="compteOuvert()" aria-label="Mon compte">
        <span class="mt-av">{{ moi()?.initiales }}</span>
        <span class="n"><b>{{ moi()?.nomComplet }}</b><span>{{ moi()?.roleLibelle }}</span></span>
        <i class="fas fa-ellipsis-vertical"></i></button>
      @if (compteOuvert()) {
        <ul class="dropdown-menu show mt-menu-flottant">
          <li><h6 class="dropdown-header">{{ moi()?.email }}</h6></li>
          <li><a class="dropdown-item" routerLink="/direction/profil" (click)="compteOuvert.set(false)"><i class="fas fa-id-card"></i>Mon profil</a></li>
          @if (moi()?.admin) { <li><a class="dropdown-item" routerLink="/direction/parametres" (click)="compteOuvert.set(false)"><i class="fas fa-gear"></i>Paramètres</a></li> }
          <li><hr class="dropdown-divider"></li>
          <li><button type="button" class="dropdown-item danger" (click)="deconnecter()"><i class="fas fa-arrow-right-from-bracket"></i>Se déconnecter</button></li>
        </ul>
      }
    </div>
  </aside>
</header>
<router-outlet />
<mt-retour />`,
})
export class Coque {
  protected readonly session = inject(Session);
  private readonly http = inject(HttpClient);
  protected readonly moi = this.session.moi;
  protected readonly badges = signal<Record<string, number>>({});
  protected readonly panneau = signal<Panneau | null>(null);
  protected readonly clocheOuverte = signal(false);
  protected readonly compteOuvert = signal(false);
  protected readonly menuOuvert = signal(false);
  protected readonly filtre = signal<'tout' | 'nonlues' | 'traiter'>('tout');
  protected readonly nonLues = computed(() => this.panneau()?.nonLues ?? this.moi()?.nonLues ?? 0);
  protected readonly notifsVisibles = computed(() => (this.panneau()?.notifications ?? []).filter(n => this.filtre() === 'tout' || (this.filtre() === 'nonlues' ? !n.lue : n.aTraiter)));
  protected readonly libEleves = computed(() => (this.session.etat()?.libEleve ?? 'Élève') + 's');

  protected readonly menu = computed(() => {
    const m = this.moi();
    if (!m) return [];
    const visibles = MENU.filter(l => m.admin || (l.module !== null && m.droits.includes(l.module)));
    // Garde le titre de groupe sur le premier lien visible du groupe
    let groupe: string | undefined;
    return visibles.map(l => {
      const g = MENU.slice(0, MENU.indexOf(l) + 1).reverse().find(x => x.groupe)?.groupe;
      const copie = { ...l, groupe: g !== groupe ? g : undefined };
      groupe = g;
      return copie;
    });
  });

  constructor() {
    this.http.get<Record<string, number>>('/web-api/badges').subscribe({ next: b => this.badges.set(b), error: () => {} });
    // Le CSS d'origine ouvre le menu mobile avec une classe sur <body>
    effect(() => document.body.classList.toggle('mt-side-ouvert', this.menuOuvert()));
  }

  protected basculerMenu() {
    this.menuOuvert.update(v => !v);
  }

  protected badge(l: Lien): string | null {
    const n = l.href ? this.badges()[l.href] : undefined;
    return n ? (n > 99 ? '99+' : String(n)) : null;
  }

  protected basculerCloche() {
    const ouvrir = !this.clocheOuverte();
    this.clocheOuverte.set(ouvrir);
    if (ouvrir) this.http.get<Panneau>('/web-api/notifications').subscribe(p => this.panneau.set(p));
  }

  protected toutLire() {
    this.http.post('/web-api/notifications/lire-tout', {}).subscribe(() =>
      this.http.get<Panneau>('/web-api/notifications').subscribe(p => this.panneau.set(p)));
  }

  protected fermer(ev: Event) {
    const t = ev.target as HTMLElement | null;
    if (!t?.closest('[data-menu]')) {
      this.clocheOuverte.set(false);
      this.compteOuvert.set(false);
    }
  }

  protected async deconnecter() {
    await this.session.deconnecter();
    window.location.href = '/';
  }
}
