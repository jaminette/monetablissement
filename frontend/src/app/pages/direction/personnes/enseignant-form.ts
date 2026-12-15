import { MotDePasseProvisoire } from '../../../partage/mot-de-passe-provisoire';
import { Component, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Enseignant, Ref } from '../../../core/modeles';
import { ChampsIdentite } from '../../../partage/champs-personne';

function vide(): Enseignant {
  return { id: null, prenom: '', nom: '', email: '', motDePasse: '', telephone: null, sexe: null, adresse: null, ville: null, pays: "Côte d'Ivoire",
    dateNaissance: null, lieuNaissance: null, profession: null, specialite: null, anneesExperience: null, salaire: null, dateEmbauche: null,
    numeroMatricule: null, typeDocumentIdentite: null, numeroDocumentIdentite: null, compteBancaireId: null, compteBancaireActif: null,
    dateCreationCompteBancaire: null, photo: null, classeIds: [], matiereIds: [], classes: [], matieres: [] };
}

@Component({
  selector: 'mt-enseignant-form',
  imports: [FormsModule, RouterLink, ChampsIdentite, MotDePasseProvisoire],
  template: `
<form (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/enseignants">Enseignants</a><span class="sep">/</span><span class="cur">{{ id() ? titre() : 'Nouveau' }}</span></div>
  <div class="mt-actions ms-auto">
    @if (id()) { <mt-mot-de-passe-provisoire [compte]="id()!" [nom]="e.prenom + ' ' + e.nom" /> }
    <a routerLink="/direction/enseignants" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="occupe()"><i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : "Créer l'enseignant" }}</button></div>
</div></div>
<main class="mt-page">
  <div class="mt-sheet">
    <div class="mt-sheet-title">
      <span class="mt-av" style="background:#0E7C86">@if (apercu() || e.photo) { <img [src]="apercu() || e.photo" alt=""> } @else { <i class="fas fa-chalkboard-user"></i> }</span>
      <div><div class="mt-k">Enseignant</div><h1>{{ id() ? titre() : 'Nouvel enseignant' }}</h1></div></div>
    <mt-champs-identite [p]="e" />
    <section class="mt-section"><h3><i class="fas fa-camera"></i>Photo et accès</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="photo">Photo</label>
          <input type="file" class="form-control" id="photo" accept="image/png,image/jpeg,image/webp" (change)="choisirPhoto($event)">
          <div class="help">JPG, PNG ou WebP.</div></div>
        @if (!id()) {
          <div class="mt-field"><label for="mdp">Mot de passe provisoire <span class="req">*</span></label>
            <input type="password" class="form-control" id="mdp" name="motDePasse" required minlength="8" autocomplete="new-password" [(ngModel)]="e.motDePasse">
            <div class="help">8 caractères minimum, à communiquer à l'enseignant.</div></div>
        }
      </div>
    </section>
    <section class="mt-section"><h3><i class="fas fa-chalkboard"></i>Enseignement</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="specialite">Spécialité</label><input class="form-control" id="specialite" name="specialite" [(ngModel)]="e.specialite"></div>
        <div class="mt-field"><label for="exp">Années d'expérience</label><input type="number" min="0" class="form-control mt-num" id="exp" name="anneesExperience" [(ngModel)]="e.anneesExperience"></div>
        <div class="mt-field full"><label>Matières enseignées</label>
          <div class="d-flex flex-wrap gap-2">@for (m of matieres(); track m.id) {
            <label class="mt-check"><input type="checkbox" [checked]="e.matiereIds.includes(m.id)" (change)="basculer(e.matiereIds, m.id)"> {{ m.nom }}</label>
          } @empty { <span class="mt-muted">Aucune matière : <a routerLink="/direction/matieres">en créer</a>.</span> }</div></div>
        <div class="mt-field full"><label>Classes</label>
          <div class="d-flex flex-wrap gap-2">@for (c of classes(); track c.id) {
            <label class="mt-check"><input type="checkbox" [checked]="e.classeIds.includes(c.id)" (change)="basculer(e.classeIds, c.id)"> {{ c.nom }}</label>
          } @empty { <span class="mt-muted">Aucune classe : <a routerLink="/direction/classes/nouvelle">en créer</a>.</span> }</div></div>
      </div>
    </section>
    <section class="mt-section"><h3><i class="fas fa-file-contract"></i>Contrat et rémunération</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="mat">Matricule</label><input class="form-control" id="mat" name="numeroMatricule" [(ngModel)]="e.numeroMatricule"></div>
        <div class="mt-field"><label for="emb">Date d'embauche</label><input type="date" class="form-control" id="emb" name="dateEmbauche" [(ngModel)]="e.dateEmbauche"></div>
        <div class="mt-field"><label for="sal">Salaire mensuel (FCFA)</label><input type="number" min="0" step="1" class="form-control mt-num" id="sal" name="salaire" [(ngModel)]="e.salaire"></div>
      </div>
    </section>
  </div>
</main>
</form>`,
})
export class EnseignantForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected e: Enseignant = vide();
  protected readonly classes = signal<Ref[]>([]);
  protected readonly matieres = signal<Ref[]>([]);
  protected readonly occupe = signal(false);
  protected readonly titre = signal('');
  protected readonly apercu = signal<string | null>(null);
  private photo: File | null = null;

  async ngOnInit() {
    const choix = await firstValueFrom(this.http.get<{ classes: Ref[]; matieres: Ref[] }>('/web-api/direction/enseignants/choix'));
    this.classes.set(choix.classes);
    this.matieres.set(choix.matieres);
    const id = Number(this.id());
    if (!id) return;
    try {
      this.e = await firstValueFrom(this.http.get<Enseignant>(`/web-api/direction/enseignants/${id}`));
      this.titre.set(`${this.e.prenom} ${this.e.nom}`);
    } catch (err) {
      this.retour.erreur(err);
      this.router.navigateByUrl('/direction/enseignants');
    }
  }

  protected basculer(liste: number[], id: number) {
    const i = liste.indexOf(id);
    if (i >= 0) liste.splice(i, 1); else liste.push(id);
  }

  protected choisirPhoto(ev: Event) {
    this.photo = (ev.target as HTMLInputElement).files?.[0] ?? null;
    this.apercu.set(this.photo ? URL.createObjectURL(this.photo) : null);
  }

  protected async enregistrer() {
    this.occupe.set(true);
    const donnees = new FormData();
    donnees.append('donnees', new Blob([JSON.stringify(this.e)], { type: 'application/json' }));
    if (this.photo) donnees.append('photo', this.photo);
    try {
      const id = Number(this.id());
      await firstValueFrom(this.http.post(id ? `/web-api/direction/enseignants/${id}` : '/web-api/direction/enseignants', donnees));
      this.retour.ok(id ? 'Enseignant enregistré.' : 'Enseignant créé.');
      this.router.navigateByUrl('/direction/enseignants');
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }
}
