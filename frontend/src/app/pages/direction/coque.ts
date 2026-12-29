import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Session } from '../../core/session';
import { Panneau } from '../../core/modeles';
import { RetourUi } from '../../partage/retour-ui';

interface Lien { titre: string; icone: string; module: string | null; route?: string; href?: string; groupe?: string; }

/** Menus par espace : les pages déjà en Angular s'ouvrent ici, les autres restent servies par le serveur. */
const DIRECTION: Lien[] = [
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
  { titre: 'Bulletins', icone: 'fa-file-lines', module: 'PEDAGOGIE', route: '/direction/bulletins', href: '/dirigeant/bulletins' },
  { titre: 'Barème et notation', icone: 'fa-ruler', module: 'PEDAGOGIE', route: '/direction/bareme', href: '/dirigeant/bareme' },
  { titre: 'Années scolaires', icone: 'fa-calendar-days', module: 'PEDAGOGIE', route: '/direction/annees', href: '/dirigeant/annees' },
  { titre: 'Paramètres', icone: 'fa-gear', module: null, route: '/direction/parametres', href: '/dirigeant/parametres' },
  { titre: 'Journal des actions', icone: 'fa-clock-rotate-left', module: null, route: '/direction/journal', href: '/dirigeant/journal' },
  { titre: 'Sauvegardes', icone: 'fa-database', module: null, route: '/direction/sauvegardes', href: '/dirigeant/sauvegardes' },
  { titre: 'Abonnement', icone: 'fa-file-invoice-dollar', module: null, route: '/direction/abonnement' },
];

const ENSEIGNANT: Lien[] = [
  { titre: 'Tableau de bord', icone: 'fa-chart-pie', module: null, route: '/enseignant', href: '/enseignant/dashboard' },
  { groupe: 'Au quotidien', titre: 'Faire l\'appel', icone: 'fa-clipboard-check', module: null, route: '/enseignant/appel', href: '/enseignant/appel' },
  { titre: 'Notes et évaluations', icone: 'fa-pen-to-square', module: null, route: '/enseignant/notes', href: '/enseignant/notes' },
  { titre: 'Absences', icone: 'fa-user-clock', module: null, route: '/enseignant/absences', href: '/enseignant/absences' },
  { titre: 'Cahier de textes', icone: 'fa-book', module: null, route: '/enseignant/cahier', href: '/enseignant/cahier' },
  { titre: 'Discipline', icone: 'fa-scale-balanced', module: null, route: '/enseignant/discipline', href: '/enseignant/discipline' },
  { groupe: 'Mon enseignement', titre: 'Mon emploi du temps', icone: 'fa-calendar-week', module: null, route: '/enseignant/emploi-du-temps', href: '/enseignant/emploi-du-temps' },
  { titre: 'Mes classes', icone: 'fa-door-open', module: null, route: '/enseignant/classes', href: '/enseignant/classes' },
  { groupe: 'Mon compte', titre: 'Mes vacations', icone: 'fa-business-time', module: null, route: '/enseignant/vacations', href: '/enseignant/vacations' },
];

const PARENT: Lien[] = [
  { titre: 'Tableau de bord', icone: 'fa-chart-pie', module: null, route: '/parent', href: '/parent/dashboard' },
  { groupe: 'Suivi', titre: 'Mes enfants', icone: 'fa-children', module: null, route: '/parent/enfants', href: '/parent/enfants' },
  { titre: 'Devoirs et vie scolaire', icone: 'fa-book', module: null, route: '/parent/vie-scolaire', href: '/parent/vie-scolaire' },
  { titre: 'Cartes scolaires', icone: 'fa-id-card', module: null, route: '/parent/cartes', href: '/parent/cartes' },
  { groupe: 'Échanges', titre: 'Contacter', icone: 'fa-envelope', module: null, route: '/parent/contacter', href: '/parent/messages' },
  { titre: 'Rendez-vous', icone: 'fa-calendar-check', module: null, route: '/parent/rendez-vous', href: '/parent/rendez-vous' },
  { groupe: 'Paiements', titre: 'Frais de scolarité', icone: 'fa-coins', module: null, route: '/parent/scolarite', href: '/parent/scolarite' },
];

const ELEVE: Lien[] = [
  { titre: 'Tableau de bord', icone: 'fa-chart-pie', module: null, route: '/eleve', href: '/eleve/dashboard' },
  { groupe: 'Scolarité', titre: 'Mes notes', icone: 'fa-star-half-stroke', module: null, route: '/eleve/notes', href: '/eleve/notes' },
  { titre: 'Absences', icone: 'fa-user-clock', module: null, route: '/eleve/absences', href: '/eleve/absences' },
  { titre: 'Devoirs et vie scolaire', icone: 'fa-book', module: null, route: '/eleve/vie-scolaire', href: '/eleve/vie-scolaire' },
  { titre: 'Emploi du temps', icone: 'fa-calendar-week', module: null, route: '/eleve/emploi-du-temps', href: '/eleve/emploi-du-temps' },
  { groupe: 'Mon compte', titre: 'Ma carte', icone: 'fa-id-card', module: null, route: '/eleve/carte', href: '/eleve/carte' },
];

const PLATEFORME: Lien[] = [
  { titre: 'Tableau de bord', icone: 'fa-chart-pie', module: null, route: '/plateforme' },
  { groupe: 'Clients', titre: 'Établissements', icone: 'fa-building-columns', module: null, route: '/plateforme/etablissements' },
  { titre: 'Nouvel établissement', icone: 'fa-plus', module: null, route: '/plateforme/etablissements/nouveau' },
  { groupe: 'Abonnements', titre: 'Factures', icone: 'fa-file-invoice-dollar', module: null, route: '/plateforme/factures' },
  { titre: 'Formules', icone: 'fa-tags', module: null, route: '/plateforme/formules' },
  { groupe: 'Système', titre: 'Journal', icone: 'fa-clock-rotate-left', module: null, route: '/plateforme/journal' },
  { titre: 'Administrateurs', icone: 'fa-user-shield', module: null, route: '/plateforme/administrateurs' },
  { titre: 'Sauvegardes', icone: 'fa-database', module: null, route: '/plateforme/sauvegardes' },
];

const MENUS: Record<string, Lien[]> = { direction: DIRECTION, enseignant: ENSEIGNANT, parent: PARENT, eleve: ELEVE, plateforme: PLATEFORME };
const RACINES = ['/direction', '/enseignant', '/parent', '/eleve', '/direction/cours', '/plateforme', '/plateforme/etablissements'];

@Component({
  selector: 'mt-coque',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, RetourUi],
  host: { '(document:click)': 'fermer($event)' },
  template: `
<header class="mt-shell" [attr.data-espace]="espace() === 'direction' ? 'dirigeant' : espace()">
  <div class="mt-topmob">
    <button type="button" class="mt-burger" aria-controls="mtSide" [attr.aria-expanded]="menuOuvert()" aria-label="Ouvrir le menu" (click)="basculerMenu()"><i class="fas fa-bars"></i></button>
    <a [routerLink]="base()" class="mt-side-brand"><span class="ic"><i class="fas fa-graduation-cap"></i></span><span class="nm">{{ session.etat()?.nomEtablissement }}</span></a>
    @if (espace() !== 'plateforme') { <a class="mt-cloche-b ms-auto" href="/notifications" aria-label="Notifications"><i class="far fa-bell"></i>
      @if (nonLues() > 0) { <b class="nb">{{ nonLues() > 99 ? '99+' : nonLues() }}</b> }</a> }
  </div>
  <div class="mt-side-voile" (click)="menuOuvert.set(false)"></div>

  @if (espace() !== 'plateforme') {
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
  }

  <aside class="mt-side" id="mtSide" aria-label="Menu principal">
    <a [routerLink]="base()" class="mt-side-brand"><span class="ic"><i class="fas fa-graduation-cap"></i></span>
      <span class="nm"><b>Smart Academy</b><small>{{ sousTitre() }}</small></span></a>
    <span class="mt-side-role">{{ role() }}</span>
    <nav class="mt-side-nav">
      @for (l of menu(); track l.titre) {
        @if (l.groupe) { <div class="grp">{{ l.groupe }}</div> }
        @if (l.route) {
          <a [routerLink]="l.route" routerLinkActive="on" [routerLinkActiveOptions]="{ exact: racines.includes(l.route) }" (click)="menuOuvert.set(false)">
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
          <li><a class="dropdown-item" [routerLink]="base() + '/profil'" (click)="compteOuvert.set(false)"><i class="fas fa-id-card"></i>Mon profil</a></li>
          @if (espace() === 'direction' && moi()?.admin) { <li><a class="dropdown-item" routerLink="/direction/parametres" (click)="compteOuvert.set(false)"><i class="fas fa-gear"></i>Paramètres</a></li> }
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
  /** Espace affiché (donnée de la route) : direction, enseignant, parent ou élève. */
  readonly espaceRoute = input<string | undefined>(undefined, { alias: 'espace' });
  protected readonly espace = computed(() => this.espaceRoute() ?? 'direction');
  protected readonly base = computed(() => '/' + this.espace());
  protected readonly racines = RACINES;
  protected readonly session = inject(Session);
  /** Nom de l'établissement sous la marque, sauf s'il n'est pas encore renseigné (nom par défaut « Smart Academy »). */
  protected readonly sousTitre = computed(() => {
    if (this.espace() === 'plateforme') return 'Plateforme';
    const nom = this.session.etat()?.nomEtablissement;
    return nom && nom !== 'Smart Academy' ? nom : 'Gestion scolaire';
  });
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
  protected readonly role = computed(() => ({
    enseignant: 'Espace Enseignant', parent: 'Espace Parent', plateforme: 'Back-office plateforme', eleve: 'Espace ' + (this.session.etat()?.libEleve ?? 'Élève'),
  } as Record<string, string>)[this.espace()] ?? (this.moi()?.admin ? 'Espace Direction' : 'Espace Administration'));

  protected readonly menu = computed(() => {
    const m = this.moi();
    if (!m) return [];
    const MENU = MENUS[this.espace()] ?? [];
    const visibles = (this.espace() !== 'direction' ? MENU : MENU.filter(l => m.admin || (l.module !== null && m.droits.includes(l.module))))
      // Plusieurs établissements : les sauvegardes (toute la base) relèvent de la plateforme
      .filter(l => !(l.route === '/direction/sauvegardes' && this.session.etat()?.plusieursEtablissements));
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
    // Pas de badges ni de notifications pour la plateforme (réservés aux établissements)
    if (location.pathname.indexOf('/app/plateforme') !== 0) {
      this.http.get<Record<string, number>>('/web-api/badges').subscribe({ next: b => this.badges.set(b), error: () => {} });
    }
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
