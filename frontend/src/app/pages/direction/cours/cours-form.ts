import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Cours, JOURS, Ref } from '../../../core/modeles';

interface Conflits { enseignant: Cours[]; classe: Cours[]; salle: Cours[]; }

@Component({
  selector: 'mt-cours-form',
  imports: [FormsModule, RouterLink],
  template: `
<form (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/cours">Cours</a><span class="sep">/</span><span class="cur">{{ id() ? 'Modifier' : 'Nouveau' }}</span></div>
  <div class="mt-actions ms-auto"><a routerLink="/direction/cours" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="occupe()"><i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : 'Planifier le cours' }}</button></div>
</div></div>
<main class="mt-page">
  <div class="mt-sheet" style="max-width:860px">
    <div class="mt-sheet-title"><span class="mt-av" style="background:#0E7490"><i class="fas fa-book-open"></i></span>
      <div><div class="mt-k">Cours de la semaine type</div><h1>{{ id() ? 'Modifier le cours' : 'Nouveau cours' }}</h1></div></div>
    <section class="mt-section"><h3><i class="fas fa-book-open"></i>Enseignement</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="matiereId">Matière <span class="req">*</span></label>
          <select class="form-select" id="matiereId" name="matiereId" required [(ngModel)]="c.matiereId" (ngModelChange)="chargerEnseignants()">
            <option [ngValue]="null">Choisir…</option>@for (m of matieres(); track m.id) { <option [ngValue]="m.id">{{ m.nom }}</option> }</select></div>
        <div class="mt-field"><label for="classeId">Classe <span class="req">*</span></label>
          <select class="form-select" id="classeId" name="classeId" required [(ngModel)]="c.classeId" (ngModelChange)="chargerEnseignants()">
            <option [ngValue]="null">Choisir…</option>@for (x of classes(); track x.id) { <option [ngValue]="x.id">{{ x.nom }}</option> }</select></div>
        <div class="mt-field full"><label for="enseignantId">Enseignant <span class="req">*</span></label>
          <select class="form-select" id="enseignantId" name="enseignantId" required [(ngModel)]="c.enseignantId" (ngModelChange)="verifier()">
            <option [ngValue]="null">Choisir…</option>@for (e of enseignants(); track e.id) { <option [ngValue]="e.id">{{ e.nom }}</option> }</select>
          <div class="help">{{ aide() }}</div></div>
      </div>
    </section>
    <section class="mt-section"><h3><i class="fas fa-clock"></i>Créneau</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="jour">Jour <span class="req">*</span></label>
          <select class="form-select" id="jour" name="jour" required [(ngModel)]="c.jour" (ngModelChange)="verifier()">
            @for (j of jours; track j[0]) { <option [value]="j[0]">{{ j[1] }}</option> }</select></div>
        <div class="mt-field"><label for="heureDebut">Heure de début <span class="req">*</span></label>
          <input type="time" class="form-control" id="heureDebut" name="heureDebut" required min="06:00" max="20:00" step="900" [(ngModel)]="c.heureDebut" (change)="verifier()"></div>
        <div class="mt-field"><label for="duree">Durée <span class="req">*</span></label>
          <select class="form-select" id="duree" name="duree" required [(ngModel)]="c.dureeEnMinutes" (ngModelChange)="verifier()">
            @for (d of durees; track d[0]) { <option [ngValue]="d[0]">{{ d[1] }}</option> }</select></div>
        <div class="mt-field"><label for="salle">Salle</label>
          <input class="form-control" id="salle" name="salle" placeholder="Salle 101, Labo sciences…" [(ngModel)]="c.salle" (change)="verifier()"></div>
      </div>
      @if (conflits(); as k) {
        @if (lignesConflit().length) {
          <div class="mt-alert warn mt-3 mb-0"><i class="fas fa-triangle-exclamation"></i><div><b>Conflit d'horaire.</b>
            <ul class="mb-0 mt-1 ps-3">@for (l of lignesConflit(); track $index) { <li>{{ l }}</li> }</ul></div></div>
        } @else {
          <div class="mt-alert ok mt-3 mb-0"><i class="fas fa-circle-check"></i><div>Créneau libre : aucun conflit pour l'enseignant, la classe et la salle.</div></div>
        }
      }
    </section>
  </div>
</main>
</form>`,
})
export class CoursForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly jours = JOURS;
  protected readonly durees: [number, string][] = [[30, '30 min'], [45, '45 min'], [60, '1 h'], [90, '1 h 30'], [120, '2 h'], [180, '3 h']];
  protected readonly classes = signal<Ref[]>([]);
  protected readonly matieres = signal<Ref[]>([]);
  protected readonly enseignants = signal<Ref[]>([]);
  protected readonly aide = signal("Choisissez d'abord la matière et la classe pour voir les enseignants qui y sont affectés.");
  protected readonly conflits = signal<Conflits | null>(null);
  protected readonly lignesConflit = signal<string[]>([]);
  protected readonly occupe = signal(false);
  private tous: Ref[] = [];
  protected c = { matiereId: null as number | null, classeId: null as number | null, enseignantId: null as number | null,
    jour: 'MONDAY', heureDebut: '08:00', dureeEnMinutes: 60, salle: '' as string | null };

  async ngOnInit() {
    const choix = await firstValueFrom(this.http.get<{ classes: Ref[]; matieres: Ref[]; enseignants: Ref[] }>('/web-api/direction/cours/choix'));
    this.classes.set(choix.classes);
    this.matieres.set(choix.matieres);
    this.tous = choix.enseignants;
    this.enseignants.set(this.tous);
    const id = Number(this.id());
    if (!id) return;
    try {
      const x = await firstValueFrom(this.http.get<Cours>(`/web-api/direction/cours/${id}`));
      this.c = { matiereId: x.matiereId, classeId: x.classeId, enseignantId: x.enseignantId, jour: x.jour ?? 'MONDAY',
        heureDebut: (x.heureDebut ?? '08:00').substring(0, 5), dureeEnMinutes: x.dureeEnMinutes, salle: x.salle };
      if (!this.durees.some(d => d[0] === x.dureeEnMinutes)) this.durees.push([x.dureeEnMinutes, `${x.dureeEnMinutes} min`]);
      await this.chargerEnseignants();
    } catch (e) {
      this.retour.erreur(e);
      this.router.navigateByUrl('/direction/cours');
    }
  }

  /** Enseignants affectés à la matière dans la classe ; à défaut, tous. */
  protected async chargerEnseignants() {
    const { matiereId, classeId } = this.c;
    if (!matiereId || !classeId) { this.enseignants.set(this.tous); return; }
    try {
      const l = await firstValueFrom(this.http.get<Ref[]>('/web-api/direction/cours/enseignants', { params: { matiereId, classeId } }));
      if (l.length) {
        this.enseignants.set(l);
        this.aide.set(l.length + (l.length > 1 ? ' enseignants affectés' : ' enseignant affecté') + ' à cette matière dans cette classe.');
        if (this.c.enseignantId && !l.some(e => e.id === this.c.enseignantId)) this.enseignants.set([...l, ...this.tous.filter(e => e.id === this.c.enseignantId)]);
      } else {
        this.enseignants.set(this.tous);
        this.aide.set("Aucun enseignant n'est affecté à cette matière dans cette classe : liste complète affichée.");
      }
    } catch { this.enseignants.set(this.tous); }
    this.verifier();
  }

  protected async verifier() {
    if (!this.c.enseignantId || !this.c.classeId || !this.c.heureDebut) { this.conflits.set(null); return; }
    try {
      const k = await firstValueFrom(this.http.post<Conflits>('/web-api/direction/cours/conflits', { ...this.c, coursId: Number(this.id()) || null }));
      const jour = (j: string | null) => JOURS.find(x => x[0] === j)?.[1] ?? j;
      const decrire = (l: Cours[], quoi: string) => l.map(x => `${quoi} : ${x.matiere ?? 'cours'}${x.classe ? ' en ' + x.classe : ''}, ${jour(x.jour)} ${(x.heureDebut ?? '').substring(0, 5)}`);
      this.lignesConflit.set([...decrire(k.enseignant, 'Enseignant déjà pris'), ...decrire(k.classe, 'Classe déjà en cours'), ...decrire(k.salle, 'Salle occupée')]);
      this.conflits.set(k);
    } catch { this.conflits.set(null); }
  }

  protected async enregistrer() {
    this.occupe.set(true);
    try {
      const id = Number(this.id());
      await firstValueFrom(id ? this.http.put(`/web-api/direction/cours/${id}`, this.c) : this.http.post('/web-api/direction/cours', this.c));
      this.retour.ok(id ? 'Cours modifié.' : 'Cours planifié.');
      this.router.navigateByUrl('/direction/cours');
    } catch (e) { this.retour.erreur(e); } finally { this.occupe.set(false); }
  }
}
