import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../../core/session';
import { Retour } from '../../../core/retour';
import { Classe, ContexteClasses, FiliereCourte } from '../../../core/modeles';

const NIVEAUX = ['L1', 'L2', 'L3', 'M1', 'M2', 'BTS 1', 'BTS 2', 'CP1', 'CP2', 'CE1', 'CE2', 'CM1', 'CM2', '6ème', '5ème', '4ème', '3ème', 'Seconde', 'Première', 'Terminale'];

@Component({
  selector: 'mt-classe-form',
  imports: [FormsModule, RouterLink],
  template: `
<form (ngSubmit)="enregistrer()" #f="ngForm">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/classes">Classes</a><span class="sep">/</span><span class="cur">{{ classe()?.nom || 'Nouvelle' }}</span></div>
  <div class="mt-actions ms-auto">
    <a routerLink="/direction/classes" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="occupe()"><i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : 'Créer la classe' }}</button>
  </div>
</div></div>
<main class="mt-page">
  <div class="mt-sheet" style="max-width:760px">
    <div class="mt-sheet-title"><span class="mt-av" style="background:#D9822B"><i class="fas fa-door-open"></i></span>
      <div><div class="mt-k">Classe</div><h1>{{ classe()?.nom || 'Nouvelle classe' }}</h1></div></div>
    <section class="mt-section">
      <div class="mt-fields" style="grid-template-columns:minmax(0,1fr)">
        <div class="mt-field"><label for="filiereId">Filière @if (obligatoire()) { <span class="req">*</span> }</label>
          <select class="form-select" id="filiereId" name="filiereId" [(ngModel)]="filiereId" [required]="obligatoire()">
            <option [ngValue]="null">{{ obligatoire() ? 'Choisir une filière…' : 'Aucune (tronc commun)' }}</option>
            @for (fi of filieres(); track fi.id) { <option [ngValue]="fi.id">{{ fi.nom }}{{ fi.code ? ' (' + fi.code + ')' : '' }}</option> }
          </select>
          @if (!filieres().length) { <div class="help">Aucune filière : <a routerLink="/direction/filieres/nouvelle">en créer une</a>.</div> }</div>
        <div class="mt-field"><label for="niveau">Niveau</label>
          <input class="form-control" id="niveau" name="niveau" list="niveaux" placeholder="L1, M2, 6ème, Terminale…" [(ngModel)]="niveau">
          <datalist id="niveaux">@for (n of niveaux; track n) { <option [value]="n"></option> }</datalist></div>
        <div class="mt-field"><label for="nom">Nom de la classe <span class="req">*</span></label>
          <input type="text" class="form-control" id="nom" name="nom" required maxlength="100" placeholder="L1 Informatique A, 6ème A…" [(ngModel)]="nom">
          <div class="help">Utilisé partout : listes, emplois du temps, bulletins.</div></div>
      </div>
    </section>
    @if (classe()?.eleves?.length) {
      <section class="mt-section"><h3><i class="fas fa-user-graduate"></i>{{ libEleves() }} de la classe</h3>
        <div class="d-flex flex-wrap gap-2">
          @for (e of classe()!.eleves; track e.id) { <a class="mt-pill info" [href]="'/dirigeant/eleves/' + e.id + '/modifier'">{{ e.prenom }} {{ e.nom }}</a> }
        </div></section>
    }
  </div>
</main>
</form>`,
})
export class ClasseForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  private readonly session = inject(Session);
  protected readonly niveaux = NIVEAUX;
  protected readonly classe = signal<Classe | null>(null);
  protected readonly filieres = signal<FiliereCourte[]>([]);
  protected readonly obligatoire = signal(false);
  protected readonly occupe = signal(false);
  protected readonly libEleves = computed(() => (this.session.etat()?.libEleve ?? 'Élève') + 's');
  protected nom = '';
  protected niveau = '';
  protected filiereId: number | null = null;

  async ngOnInit() {
    const ctx = await firstValueFrom(this.http.get<ContexteClasses>('/web-api/direction/classes/detail'));
    this.filieres.set(ctx.filieres);
    this.obligatoire.set(ctx.filieresObligatoires);
    const id = Number(this.id());
    if (id) {
      const c = ctx.classes.find(x => x.id === id);
      if (!c) { this.retour.erreur({ error: { message: 'Classe introuvable.' } }); this.router.navigateByUrl('/direction/classes'); return; }
      this.classe.set(c);
      this.nom = c.nom; this.niveau = c.niveau ?? ''; this.filiereId = c.filiereId;
    }
  }

  protected async enregistrer() {
    this.occupe.set(true);
    const corps = { nom: this.nom, niveau: this.niveau, filiereId: this.filiereId };
    try {
      const id = Number(this.id());
      await firstValueFrom(id ? this.http.put(`/web-api/direction/classes/${id}`, corps) : this.http.post('/web-api/direction/classes', corps));
      this.retour.ok(id ? 'Classe modifiée.' : 'Classe créée.');
      this.router.navigateByUrl('/direction/classes');
    } catch (e) { this.retour.erreur(e); } finally { this.occupe.set(false); }
  }
}
