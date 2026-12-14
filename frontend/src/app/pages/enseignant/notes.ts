import { Component, OnDestroy, OnInit, computed, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { EvalEns, NoteEleve, PageNotes } from '../../core/modeles';
import { Retour } from '../../core/retour';

type Onglet = 'saisir' | 'annoncee' | 'terminee';
interface Ligne { id: number; nom: string; initiales: string; photo: string | null; note: string; app: string; }

/** Appréciations produites automatiquement par le serveur : on ne les affiche pas comme si l'enseignant les avait écrites. */
const AUTO = ['Élève absent', 'Absent', 'Note non saisie', 'Excellent travail', 'Très bien', 'Bien', 'Assez bien', 'Passable', 'Insuffisant', 'Très insuffisant'];

function lire(v: string): number | null {
  const t = v.trim().replace(',', '.');
  if (t === '' || t.toLowerCase() === 'abs') return null;
  return t.match(/^-?\d+(\.\d+)?$/) ? Number(t) : NaN;
}

function fr(n: number | null): string {
  return n == null ? '—' : String(Math.round(n * 100) / 100).replace('.', ',');
}

/** Notes et évaluations : annonce, saisie avec enregistrement automatique, publication aux familles. */
@Component({
  selector: 'mt-notes-enseignant',
  imports: [DatePipe, FormsModule],
  host: { '(document:keydown.escape)': 'annonce.set(false)' },
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Notes et évaluations</span>
    @if (nomClasse()) { <span class="sep">/</span><span class="cur">{{ nomClasse() }}</span> }</div>
  <div class="mt-actions" style="margin-left:auto">
    <button type="button" class="mt-btn2" [disabled]="!d()" (click)="ouvrirAnnonce()"><i class="fas fa-plus"></i>Nouvelle évaluation</button>
    <button type="button" class="mt-btn" [disabled]="!active() || onglet() !== 'saisir' || envoi()" (click)="publier()"><i class="fas fa-paper-plane"></i>Publier aux familles</button>
  </div>
</div></div>

<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-notes">
      <aside class="mt-card mt-notes-liste">
        <div class="mt-card-h" style="padding:12px">
          <div class="mt-seg w-100" role="group" aria-label="Statut des évaluations">
            <button type="button" [class.on]="onglet() === 'saisir'" [attr.aria-pressed]="onglet() === 'saisir'" (click)="onglet.set('saisir')">À saisir <b>{{ filtrer(v.aSaisir).length }}</b></button>
            <button type="button" [class.on]="onglet() === 'annoncee'" [attr.aria-pressed]="onglet() === 'annoncee'" (click)="onglet.set('annoncee')">À venir <b>{{ filtrer(v.annoncees).length }}</b></button>
            <button type="button" [class.on]="onglet() === 'terminee'" [attr.aria-pressed]="onglet() === 'terminee'" (click)="onglet.set('terminee')">Publiées <b>{{ filtrer(v.publiees).length }}</b></button>
          </div>
        </div>
        @for (ev of liste(); track ev.id) {
          <div class="mt-notes-eval">
            @if (onglet() === 'annoncee') {
              <div class="ouvrir fixe">
                <span class="t">{{ ev.intitule }}</span>
                <span class="s">{{ ev.classe ?? '—' }} · {{ ev.matiere }}</span>
                <span class="d"><span>{{ ev.date ? 'Le ' + (ev.date | date: 'd MMM') : '—' }}</span>
                  <button type="button" class="mt-ib danger" title="Annuler l'évaluation" aria-label="Annuler l'évaluation" (click)="annuler(ev)"><i class="fas fa-trash"></i></button></span>
              </div>
            } @else {
              <button type="button" class="ouvrir" [class.on]="active()?.id === ev.id" (click)="ouvrir(ev)">
                <span class="t">{{ ev.intitule }}</span>
                <span class="s">{{ ev.classe ?? '—' }} · {{ ev.matiere }}</span>
                <span class="d"><span>{{ ev.date ? (ev.date | date: 'd MMM') : '—' }}</span>
                  @if (onglet() === 'saisir') { <span class="mt-pill">{{ ev.saisies }} / {{ ev.total }}</span> } @else { <span class="mt-pill ok">Publiée</span> }</span>
              </button>
            }
          </div>
        }
        @if (!liste().length) { <div class="mt-empty" style="padding:28px 16px"><p class="mb-0">Rien dans cette liste.</p></div> }
      </aside>

      <section class="mt-notes-saisie">
        @if (active(); as ev) {
          <div class="mt-notes-tete">
            <div style="min-width:0"><h1 class="mt-h1">{{ ev.intitule }} · {{ ev.classe }}</h1>
              <p class="mt-sub">{{ ev.matiere }}{{ ev.date ? ' · ' + (ev.date | date: 'EEEE d MMMM') : '' }}</p></div>
            <span class="mt-pill" [class.ok]="etat().t === 'ok'" [class.warn]="etat().t === 'warn'" [class.late]="etat().t === 'late'">{{ etat().texte }}</span>
          </div>
          <div class="mt-notes-grille">
            <div class="mt-card mt-scroll">
              <table class="mt-table">
                <thead><tr><th>Élève</th><th style="width:120px">Note / {{ v.echelle }}</th><th>Appréciation</th></tr></thead>
                <tbody>
                  @for (l of lignes(); track l.id; let i = $index) {
                    <tr>
                      <td><div class="mt-who"><span class="mt-av sm">@if (l.photo) { <img [src]="l.photo" alt=""> } @else { {{ l.initiales }} }</span>
                        <span class="mt-t1">{{ l.nom }}</span></div></td>
                      <td><input type="text" inputmode="decimal" class="form-control note mt-num" placeholder="—" [disabled]="lecture()"
                                 [class.faux]="faux(l.note)" [class.bas]="bas(l.note)" [value]="l.note" [attr.data-ligne]="i"
                                 (input)="modifier(i, 'note', $any($event.target).value)" (keydown.enter)="suivant($event, i)"
                                 [attr.aria-label]="'Note de ' + l.nom"></td>
                      <td><input type="text" class="form-control app" maxlength="255" [placeholder]="lecture() ? '' : 'Ajouter une appréciation'" [disabled]="lecture()"
                                 [value]="l.app" (input)="modifier(i, 'app', $any($event.target).value)" [attr.aria-label]="'Appréciation de ' + l.nom"></td>
                    </tr>
                  } @empty {
                    <tr><td colspan="3" class="mt-muted">{{ chargement() ? 'Chargement…' : 'Aucun élève dans cette classe.' }}</td></tr>
                  }
                </tbody>
              </table>
              <div class="mt-card-f mt-t2">Entrée pour passer à l'élève suivant · laissez vide ou tapez « abs » pour un absent.</div>
            </div>
            <aside class="mt-stack">
              <section class="mt-card"><div class="mt-card-b">
                <h2 class="mt-notes-h2">En chiffres</h2>
                <div class="mt-notes-chiffres">
                  <div><b>{{ stats().moy }}</b><span>moyenne</span></div>
                  <div><b>{{ stats().min }}</b><span>min.</span></div>
                  <div><b>{{ stats().max }}</b><span>max.</span></div>
                </div>
                <div class="mt-t2" style="margin:16px 0 8px">Répartition des notes</div>
                <div class="mt-notes-histo">
                  @for (t of stats().histo; track t.l) {
                    <div class="c"><span class="n">{{ t.n }}</span><span class="b" [style.height.px]="t.h"></span><span class="l">{{ t.l }}</span></div>
                  }
                </div>
              </div></section>
              @if (stats().manquantes && !lecture()) {
                <section class="mt-alert warn mb-0"><i class="fas fa-triangle-exclamation"></i>
                  <div><b>{{ stats().manquantes }}</b> note(s) manquante(s). À la publication, elles seront comptées comme absences.</div></section>
              }
            </aside>
          </div>
        } @else {
          <div class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-pen-to-square"></i></div>
            <h3>Choisissez une évaluation</h3>
            <p>Les évaluations passées apparaissent dans « À saisir ». Annoncez les prochaines avec « Nouvelle évaluation » : vos élèves les verront dans leur espace.</p></div></div>
        }
      </section>
    </div>

    @if (annonce()) {
      <div class="modal d-block" tabindex="-1" role="dialog" aria-modal="true" aria-labelledby="tAnnoncer" (click)="annonce.set(false)">
        <div class="modal-dialog modal-dialog-centered" (click)="$event.stopPropagation()">
          <form class="modal-content" #fa="ngForm" (ngSubmit)="annoncer(fa)">
            <div class="modal-header"><h2 class="modal-title" id="tAnnoncer">Nouvelle évaluation</h2>
              <button type="button" class="btn-close" aria-label="Fermer" (click)="annonce.set(false)"></button></div>
            <div class="modal-body mt-stack" style="gap:6px">
              <div class="mt-field"><label for="aClasse">Classe <span class="req">*</span></label>
                <select class="form-select" id="aClasse" name="classeId" required [(ngModel)]="a.classeId">
                  <option [ngValue]="null">Choisir…</option>
                  @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }
                </select></div>
              <div class="mt-field"><label for="aMatiere">Matière <span class="req">*</span></label>
                <select class="form-select" id="aMatiere" name="matiereId" required [(ngModel)]="a.matiereId">
                  <option [ngValue]="null">Choisir…</option>
                  @for (m of v.matieres; track m.id) { <option [ngValue]="m.id">{{ m.nom }}</option> }
                </select></div>
              <div class="mt-field"><label for="aType">Intitulé <span class="req">*</span></label>
                <input class="form-control" id="aType" name="intitule" required maxlength="100" list="typesEval" placeholder="Contrôle 1, Devoir surveillé…" [(ngModel)]="a.intitule">
                <datalist id="typesEval">@for (t of types; track t) { <option [value]="t"></option> }</datalist></div>
              <div class="mt-field"><label for="aDate">Date <span class="req">*</span></label>
                <input type="date" class="form-control" id="aDate" name="date" required [min]="aujourdhui" [(ngModel)]="a.date"></div>
              <div class="mt-field"><label for="aDuree">Durée (minutes) <span class="req">*</span></label>
                <input type="number" class="form-control mt-num" id="aDuree" name="dureeMinutes" required min="10" max="480" step="5" [(ngModel)]="a.dureeMinutes"></div>
              <div class="mt-field"><label for="aDesc">Consignes</label>
                <input class="form-control" id="aDesc" name="description" maxlength="255" placeholder="Chapitre, documents autorisés…" [(ngModel)]="a.description"></div>
              <p class="mt-t2 mb-0 mt-2">Les élèves voient l'évaluation dans leur espace jusqu'à sa date ; vous saisissez ensuite les notes.</p>
            </div>
            <div class="modal-footer"><button type="button" class="mt-btn2" (click)="annonce.set(false)">Annuler</button>
              <button type="submit" class="mt-btn" [disabled]="fa.invalid || envoi()"><i class="fas fa-bullhorn"></i>Annoncer</button></div>
          </form>
        </div>
      </div>
      <div class="modal-backdrop show"></div>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class NotesEnseignant implements OnInit, OnDestroy {
  /** Classe à afficher seule (paramètre « classe » de l'adresse). */
  readonly classe = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageNotes | null>(null);
  protected readonly onglet = signal<Onglet>('saisir');
  protected readonly active = signal<EvalEns | null>(null);
  protected readonly lignes = signal<Ligne[]>([]);
  protected readonly chargement = signal(false);
  protected readonly envoi = signal(false);
  protected readonly annonce = signal(false);
  protected readonly etat = signal<{ texte: string; t: '' | 'ok' | 'warn' | 'late' }>({ texte: 'Enregistrement automatique', t: '' });
  protected readonly types = ['Interrogation', 'Contrôle', 'Devoir surveillé', 'Devoir maison', 'Examen', 'Partiel', 'TP noté'];
  protected readonly aujourdhui = new Date().toISOString().slice(0, 10);
  protected a = this.annonceVide();
  private minuteur: ReturnType<typeof setTimeout> | null = null;

  protected readonly lecture = computed(() => this.onglet() === 'terminee');
  protected readonly classeId = computed(() => (this.classe() ? +this.classe()! : null));
  protected readonly nomClasse = computed(() => this.d()?.classes.find(c => c.id === this.classeId())?.nom ?? null);
  protected readonly liste = computed(() => {
    const v = this.d();
    if (!v) return [];
    return this.filtrer({ saisir: v.aSaisir, annoncee: v.annoncees, terminee: v.publiees }[this.onglet()]);
  });

  protected readonly stats = computed(() => {
    const max = this.d()?.echelle ?? 20;
    const notes: number[] = [];
    let manquantes = 0;
    for (const l of this.lignes()) {
      const n = lire(l.note);
      if (n === null) manquantes++;
      else if (!isNaN(n) && n >= 0 && n <= max) notes.push(n);
    }
    const k = max / 20;
    const tranches = [[0, 5], [5, 10], [10, 12], [12, 15], [15, 20]].map(([a, b], i) => ({ l: fr(a * k) + '–' + fr(b * k), de: a * k, a: i === 4 ? b * k + 0.01 : b * k }));
    const comptes = tranches.map(t => notes.filter(n => n >= t.de && n < t.a).length);
    const haut = Math.max(1, ...comptes);
    return {
      moy: notes.length ? fr(notes.reduce((s, n) => s + n, 0) / notes.length) : '—',
      min: notes.length ? fr(Math.min(...notes)) : '—',
      max: notes.length ? fr(Math.max(...notes)) : '—',
      manquantes,
      histo: tranches.map((t, i) => ({ l: t.l, n: comptes[i], h: Math.round(comptes[i] / haut * 80) })),
    };
  });

  ngOnInit() { this.charger(true); }

  ngOnDestroy() {
    // Les notes tapées juste avant de quitter la page sont enregistrées
    if (this.minuteur) { clearTimeout(this.minuteur); this.enregistrer().catch(() => {}); }
  }

  private charger(ouvrirPremiere: boolean) {
    this.http.get<PageNotes>('/web-api/enseignant/evaluations').subscribe({
      next: v => {
        this.d.set(v);
        if (ouvrirPremiere) {
          const premiere = this.filtrer(v.aSaisir)[0];
          if (premiere) this.ouvrir(premiere);
        }
      },
      error: e => this.retour.erreur(e),
    });
  }

  protected filtrer(l: EvalEns[]): EvalEns[] {
    const c = this.classeId();
    return c ? l.filter(e => e.classeId === c) : l;
  }

  protected async ouvrir(ev: EvalEns) {
    if (this.minuteur) { clearTimeout(this.minuteur); this.minuteur = null; await this.enregistrer().catch(() => {}); }
    this.active.set(ev);
    this.lignes.set([]);
    this.etat.set(this.lecture() ? { texte: 'Notes publiées', t: 'ok' } : { texte: 'Enregistrement automatique', t: '' });
    this.chargement.set(true);
    this.http.get<NoteEleve[]>(`/web-api/enseignant/evaluations/${ev.id}/notes`).subscribe({
      next: l => {
        this.chargement.set(false);
        this.lignes.set(l.map(n => ({
          id: n.id, nom: `${n.prenom} ${n.nom}`.trim(), photo: n.photo,
          initiales: ((n.prenom || ' ').charAt(0) + (n.nom || ' ').charAt(0)).trim().toUpperCase(),
          note: n.note == null ? '' : fr(Number(n.note)),
          app: n.appreciation && !AUTO.includes(n.appreciation) ? n.appreciation : '',
        })));
        if (!this.lecture()) setTimeout(() => (document.querySelector('input.note:not([disabled])') as HTMLInputElement | null)?.focus());
      },
      error: e => { this.chargement.set(false); this.retour.erreur(e); },
    });
  }

  protected faux(v: string): boolean {
    const n = lire(v);
    return n !== null && (isNaN(n) || n < 0 || n > (this.d()?.echelle ?? 20));
  }

  protected bas(v: string): boolean {
    const n = lire(v);
    return n !== null && !this.faux(v) && n < (this.d()?.seuil ?? 10);
  }

  protected modifier(i: number, champ: 'note' | 'app', valeur: string) {
    this.lignes.update(l => l.map((x, j) => (j === i ? { ...x, [champ]: valeur } : x)));
    if (this.lecture()) return;
    if (this.minuteur) clearTimeout(this.minuteur);
    this.etat.set({ texte: 'Modifications non enregistrées', t: 'warn' });
    this.minuteur = setTimeout(() => { this.minuteur = null; this.enregistrer().catch(() => {}); }, 1500);
  }

  protected suivant(ev: Event, i: number) {
    ev.preventDefault();
    (document.querySelector(`input.note[data-ligne="${i + 1}"]`) as HTMLInputElement | null)?.focus();
  }

  private async enregistrer(): Promise<void> {
    const ev = this.active();
    if (!ev) return;
    if (this.lignes().some(l => this.faux(l.note))) {
      this.etat.set({ texte: `Notes invalides : entre 0 et ${this.d()?.echelle ?? 20}`, t: 'late' });
      throw new Error(`Les notes doivent être comprises entre 0 et ${this.d()?.echelle ?? 20}.`);
    }
    this.etat.set({ texte: 'Enregistrement…', t: '' });
    try {
      await firstValueFrom(this.http.put(`/web-api/enseignant/evaluations/${ev.id}/notes`,
        this.lignes().map(l => { const n = lire(l.note); return { id: l.id, note: n === null ? '' : String(n), appreciation: l.app }; })));
      const h = new Date();
      this.etat.set({ texte: `Enregistré à ${String(h.getHours()).padStart(2, '0')}:${String(h.getMinutes()).padStart(2, '0')}`, t: 'ok' });
    } catch (err) {
      this.etat.set({ texte: 'Échec de l\'enregistrement', t: 'late' });
      throw err;
    }
  }

  protected async publier() {
    const ev = this.active();
    if (!ev) return;
    const ok = await this.retour.confirmer('Publier les notes', `Les notes de « ${ev.intitule} » deviendront visibles par les élèves et leurs parents.`, 'Publier', 'fa-paper-plane');
    if (!ok) return;
    if (this.minuteur) { clearTimeout(this.minuteur); this.minuteur = null; }
    this.envoi.set(true);
    try {
      await this.enregistrer();
      await firstValueFrom(this.http.post(`/web-api/enseignant/evaluations/${ev.id}/publier`, null));
      this.retour.ok('Notes publiées aux familles.');
      this.active.set(null);
      this.lignes.set([]);
      this.charger(false);
    } catch (err) {
      this.retour.erreur(err instanceof Error && !(err as { status?: number }).status ? { error: { message: err.message } } : err);
    }
    this.envoi.set(false);
  }

  protected async annuler(ev: EvalEns) {
    if (!(await this.retour.confirmerSuppression(`l'évaluation « ${ev.intitule} »`, 'Les élèves ne la verront plus dans leur espace.'))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/enseignant/evaluations/${ev.id}`));
      this.retour.ok('Évaluation annulée.');
      this.charger(false);
    } catch (err) { this.retour.erreur(err); }
  }

  protected ouvrirAnnonce() {
    this.a = this.annonceVide();
    this.annonce.set(true);
  }

  protected async annoncer(f: NgForm) {
    if (f.invalid) return;
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.post('/web-api/enseignant/evaluations', this.a));
      this.retour.ok('Évaluation annoncée : les élèves la voient maintenant dans leur espace.');
      this.annonce.set(false);
      this.onglet.set('annoncee');
      this.charger(false);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  private annonceVide() {
    return { classeId: this.classe() ? +this.classe()! : null as number | null, matiereId: null as number | null, intitule: '', date: '', dureeMinutes: 60, description: '' };
  }
}
