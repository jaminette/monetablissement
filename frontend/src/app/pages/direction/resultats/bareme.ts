import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Bareme as Regles, PageBareme } from '../../../core/modeles';

const NOMS: Record<string, string[]> = {
  DISTINCTIONS: ["Tableau d'honneur", 'Encouragements', 'Félicitations'],
  MENTIONS: ['Assez bien', 'Bien', 'Très bien'],
};

/** Barème et notation : échelle, seuils, mentions, rang, système LMD. */
@Component({
  selector: 'mt-bareme',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Barème et notation</span></div>
  @if (page(); as p) {
    <span class="mt-count">{{ p.type }}</span>
    @if (p.personnalise) { <button type="button" class="mt-btn2 ms-auto" (click)="retablir()"><i class="fas fa-rotate-left"></i>Rétablir le barème recommandé</button> }
  }
</div></div>
<main class="mt-page" style="max-width:980px">
  @if (page(); as p) {
    <div class="mt-alert mb-3" [class.warn]="p.personnalise" [class.ok]="!p.personnalise"><i class="fas fa-circle-info"></i>
      @if (p.personnalise) { <div>Barème personnalisé : il ne suit plus le type d'établissement.</div> }
      @else { <div>Barème recommandé pour un établissement de type <b>{{ p.type }}</b>. Il change avec le type choisi dans les
        <a href="/dirigeant/parametres">paramètres</a>. Modifiez-le ci-dessous pour l'adapter à vos règles.</div> }
    </div>

    <form class="mt-card" #f="ngForm" (ngSubmit)="enregistrer()">
      <div class="mt-card-h"><h2>Règles de notation</h2></div>
      <div class="mt-card-b">
        <div class="row g-3">
          <div class="col-md-6 mt-field mb-0"><label for="systeme">Calcul de la moyenne générale</label>
            <select class="form-select" id="systeme" name="systeme" [(ngModel)]="b.systeme" (ngModelChange)="maj()">@for (s of p.systemes; track s.code) { <option [value]="s.code">{{ s.libelle }}</option> }</select></div>
          <div class="col-md-3 mt-field mb-0"><label for="echelle">Notes sur</label>
            <select class="form-select" id="echelle" name="echelle" [(ngModel)]="b.echelle">@for (e of [10, 20, 100]; track e) { <option [ngValue]="e">{{ e }}</option> }</select></div>
          <div class="col-md-3 mt-field mb-0"><label for="adm">Moyenne d'admission</label>
            <input class="form-control mt-num" type="number" step="0.25" min="0" [max]="b.echelle" id="adm" name="seuilAdmission" required [(ngModel)]="b.seuilAdmission"></div>

          <div class="col-md-6 mt-field mb-0"><label for="style">Mentions</label>
            <select class="form-select" id="style" name="styleMention" [(ngModel)]="b.styleMention" (ngModelChange)="maj()">@for (s of p.styles; track s.code) { <option [value]="s.code">{{ s.libelle }}</option> }</select></div>
          @for (i of [1, 2, 3]; track i) {
            <div class="col-md-2 mt-field mb-0"><label [for]="'m' + i">{{ noms()[i - 1] }}</label>
              <input class="form-control mt-num" type="number" step="0.25" min="0" [max]="b.echelle" [id]="'m' + i" [name]="'m' + i" required
                     [ngModel]="mention(i)" (ngModelChange)="mention(i, $event)"></div>
          }
          @if (distinctions()) {
            <div class="col-md-4 mt-field mb-0"><label for="avert">Avertissement travail en dessous de</label>
              <input class="form-control mt-num" type="number" step="0.25" min="0" id="avert" name="seuilAvertissement" required [(ngModel)]="b.seuilAvertissement"></div>
          }
          <div class="col-md-8 d-flex align-items-end"><div class="form-check">
            <input class="form-check-input" type="checkbox" id="rang" name="afficherRang" [(ngModel)]="b.afficherRang">
            <label class="form-check-label" for="rang">Afficher le rang des élèves sur les bulletins</label></div></div>
        </div>

        @if (lmd()) {
          <fieldset class="mt-4">
            <legend class="mt-t1" style="font-size:15px">Système LMD</legend>
            <div class="row g-3 align-items-end">
              <div class="col-md-6"><div class="form-check"><input class="form-check-input" type="checkbox" id="comp" name="compensation" [(ngModel)]="b.compensation">
                <label class="form-check-label" for="comp">Compensation : un semestre dont la moyenne atteint le seuil valide toutes ses UE</label></div></div>
              <div class="col-md-3 mt-field mb-0"><label for="elim">Note éliminatoire d'UE</label>
                <input class="form-control mt-num" type="number" step="0.25" min="0" id="elim" name="noteEliminatoire" placeholder="Aucune" [(ngModel)]="b.noteEliminatoire"></div>
            </div>
            <p class="mt-t2 mt-2 mb-0">Chaque classe regroupe ses matières en unités d'enseignement (UE) dotées de crédits :</p>
            <div class="d-flex flex-wrap gap-2 mt-2">@for (c of p.classes; track c.id) { <a class="mt-btn2 sm" [routerLink]="['/direction/bareme/ues', c.id]">{{ c.nom }}</a> }</div>
          </fieldset>
        }
      </div>
      <div class="mt-card-b d-flex justify-content-between align-items-center flex-wrap gap-2" style="border-top:1px solid var(--mt-line)">
        <span class="mt-t2">Recommandé pour ce type : notes sur {{ p.recommande.echelle }}, admission à {{ p.recommande.seuilAdmission }}{{ p.recommande.afficherRang ? ', rang affiché' : ', sans rang' }}</span>
        <button class="mt-btn" type="submit" [disabled]="f.invalid || envoi()"><i class="fas fa-check"></i>Enregistrer le barème</button></div>
    </form>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Bareme {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly page = signal<PageBareme | null>(null);
  protected readonly envoi = signal(false);
  protected b!: Regles;
  private readonly version = signal(0);
  protected readonly noms = computed(() => { this.version(); return NOMS[this.b?.styleMention] ?? NOMS['DISTINCTIONS']; });
  protected readonly distinctions = computed(() => { this.version(); return this.b?.styleMention === 'DISTINCTIONS'; });
  protected readonly lmd = computed(() => { this.version(); return this.b?.systeme === 'CREDITS'; });

  constructor() {
    this.http.get<PageBareme>('/web-api/direction/bareme').subscribe({ next: p => this.afficher(p), error: e => this.retour.erreur(e) });
  }

  private afficher(p: PageBareme) { this.b = { ...p.bareme }; this.page.set(p); this.maj(); }
  protected maj() { this.version.update(v => v + 1); }

  protected mention(i: number, v?: number): number {
    const cle = ('seuilMention' + i) as 'seuilMention1' | 'seuilMention2' | 'seuilMention3';
    if (v !== undefined) this.b[cle] = v;
    return this.b[cle];
  }

  protected async enregistrer() {
    this.envoi.set(true);
    try {
      const corps = { ...this.b, noteEliminatoire: this.b.noteEliminatoire === null || (this.b.noteEliminatoire as unknown) === '' ? null : this.b.noteEliminatoire };
      this.afficher(await firstValueFrom(this.http.put<PageBareme>('/web-api/direction/bareme', corps)));
      this.retour.ok('Barème enregistré : il s\'applique aux bulletins, conseils de classe et passages.');
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async retablir() {
    try {
      this.afficher(await firstValueFrom(this.http.post<PageBareme>('/web-api/direction/bareme/retablir', {})));
      this.retour.ok('Barème recommandé rétabli.');
    } catch (err) { this.retour.erreur(err); }
  }
}
