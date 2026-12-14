import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { CoursAppel, EleveAppel, JOURS, PageAppel } from '../../core/modeles';
import { Retour } from '../../core/retour';

type Statut = 'PRESENT' | 'ABSENT' | 'RETARD';
const SUIVANT: Record<Statut, Statut> = { PRESENT: 'ABSENT', ABSENT: 'RETARD', RETARD: 'PRESENT' };
const LIBELLE: Record<Statut, string> = { PRESENT: 'Présent', ABSENT: 'Absent', RETARD: 'En retard' };

/** Faire l'appel : un cours, ses élèves en cartes ; un toucher fait passer présent → absent → en retard. */
@Component({
  selector: 'mt-appel',
  imports: [FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Faire l'appel</span></div>
  @if (page()?.cours?.length) {
    <div class="mt-actions" style="margin-left:auto">
      <button type="button" class="mt-btn2" [disabled]="!eleves().length || envoi()" (click)="tousPresents()"><i class="fas fa-check-double"></i>Tout le monde présent</button>
      <button type="button" class="mt-btn" [disabled]="!eleves().length || envoi()" (click)="valider()">
        @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i> } @else { <i class="fas fa-check"></i> }Valider l'appel</button>
    </div>
  }
</div></div>
<main class="mt-page">
  @if (page(); as p) {
    @if (!p.cours.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-clipboard-check"></i></div>
        <h3>Aucun cours attribué</h3><p>L'appel se fait par cours : la direction doit d'abord vous en attribuer.</p></div></section>
    } @else {
      <div class="mt-appel-tete">
        <div style="min-width:0">
          <h1 class="mt-h1">Appel{{ actif() ? ' · ' + actif()!.classe : '' }}</h1>
          <p class="mt-sub">{{ detail() }}</p>
        </div>
        <div class="mt-field mt-appel-cours">
          <label for="cours">Cours</label>
          <select class="form-select" id="cours" [ngModel]="choisi()" (ngModelChange)="choisir($event)">
            <option [ngValue]="null">Choisir le cours…</option>
            @for (c of p.cours; track c.id) { <option [ngValue]="c.id">{{ libelleCours(c) }}</option> }
          </select>
        </div>
      </div>

      @if (eleves().length) {
        <div class="mt-appel-barre">
          <span class="mt-appel-compte"><i class="pt p"></i>Présents <b>{{ compte().PRESENT }}</b></span>
          <span class="mt-appel-compte"><i class="pt a"></i>Absents <b>{{ compte().ABSENT }}</b></span>
          <span class="mt-appel-compte"><i class="pt r"></i>En retard <b>{{ compte().RETARD }}</b></span>
          <span class="aide">Touchez un élève pour changer son statut. Les familles des absents sont prévenues à la validation.</span>
        </div>
        <div class="mt-appel-grille">
          @for (e of eleves(); track e.id) {
            <button type="button" class="mt-appel-eleve" [class]="'mt-appel-eleve ' + statut(e.id).toLowerCase()" (click)="basculer(e.id)"
                    [attr.aria-label]="nom(e) + ' : ' + libelle(statut(e.id)) + '. Activer pour changer.'">
              <span class="av">@if (e.photo) { <img [src]="e.photo" alt=""> } @else { {{ initiales(e) }} }</span>
              <span class="tx"><span class="nm">{{ nom(e) }}</span><span class="st">{{ libelle(statut(e.id)) }}</span></span>
            </button>
          }
        </div>
      } @else if (chargement()) {
        <p class="mt-muted">Chargement…</p>
      } @else if (choisi()) {
        <section class="mt-card"><div class="mt-empty"><p class="mb-0">Aucun inscrit dans cette classe.</p></div></section>
      } @else {
        <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-clipboard-check"></i></div>
          <p class="mb-0">Choisissez un cours pour afficher la liste d'appel.</p></div></section>
      }
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Appel implements OnInit {
  /** Cours demandé (paramètre « cours » de l'adresse), sinon le cours en cours ou le prochain. */
  readonly cours = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly page = signal<PageAppel | null>(null);
  protected readonly choisi = signal<number | null>(null);
  protected readonly eleves = signal<EleveAppel[]>([]);
  protected readonly statuts = signal<Record<number, Statut>>({});
  protected readonly chargement = signal(false);
  protected readonly envoi = signal(false);
  protected readonly libelle = (s: Statut) => LIBELLE[s];
  private readonly aujourdhui = (() => {
    const t = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date());
    return t.charAt(0).toUpperCase() + t.slice(1);
  })();

  protected readonly actif = computed(() => this.page()?.cours.find(c => c.id === this.choisi()) ?? null);
  protected readonly detail = computed(() => {
    const c = this.actif();
    if (!c) return this.aujourdhui;
    return [c.matiere, this.aujourdhui, c.heureDebut ? c.heureDebut + '–' + c.heureFin : null, c.salle ? 'Salle ' + c.salle : null].filter(Boolean).join(' · ');
  });
  protected readonly compte = computed(() => {
    const n = { PRESENT: 0, ABSENT: 0, RETARD: 0 };
    for (const e of this.eleves()) n[this.statut(e.id)]++;
    return n;
  });

  ngOnInit() {
    this.http.get<PageAppel>('/web-api/enseignant/appel').subscribe({
      next: p => {
        this.page.set(p);
        const demande = this.cours() ? +this.cours()! : null;
        const id = p.cours.some(c => c.id === demande) ? demande : p.coursChoisi;
        if (id) this.choisir(id);
      },
      error: e => this.retour.erreur(e),
    });
  }

  protected choisir(id: number | null) {
    this.choisi.set(id);
    this.eleves.set([]);
    this.statuts.set({});
    if (!id) return;
    this.chargement.set(true);
    this.http.get<EleveAppel[]>(`/web-api/enseignant/appel/${id}/eleves`).subscribe({
      next: l => { this.eleves.set(l); this.chargement.set(false); },
      error: e => { this.chargement.set(false); this.retour.erreur(e); },
    });
  }

  protected statut(id: number): Statut { return this.statuts()[id] ?? 'PRESENT'; }
  protected basculer(id: number) { this.statuts.update(s => ({ ...s, [id]: SUIVANT[this.statut(id)] })); }
  protected tousPresents() { this.statuts.set({}); }
  protected nom(e: EleveAppel) { return `${e.prenom ?? ''} ${e.nom ?? ''}`.trim(); }
  protected initiales(e: EleveAppel) { return ((e.prenom ?? ' ').charAt(0) + (e.nom ?? ' ').charAt(0)).trim().toUpperCase(); }

  protected libelleCours(c: CoursAppel): string {
    const jour = JOURS.find(j => j[0] === c.jour)?.[1] ?? '';
    return `${c.matiere} · ${c.classe ?? ''} · ${jour}${c.heureDebut ? ' ' + c.heureDebut : ''}`;
  }

  protected async valider() {
    const id = this.choisi();
    if (!id) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ absents: number; retards: number }>('/web-api/enseignant/appel', {
        coursId: id, eleves: this.eleves().map(e => ({ eleveId: e.id, statut: this.statut(e.id) })),
      }));
      this.retour.ok(r.absents || r.retards
        ? `Appel enregistré : ${r.absents} absent(s), ${r.retards} retard(s), visibles par les familles.`
        : 'Appel enregistré : tout le monde est présent.');
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
