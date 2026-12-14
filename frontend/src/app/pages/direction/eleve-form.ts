import { Component, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../core/retour';
import { ChoixEleve, FicheEleve } from '../../core/modeles';

interface Saisie {
  prenom: string; nom: string; sexe: string | null; nationalite: string; dateNaissance: string | null; lieuNaissance: string | null; classeId: number | null;
  matricule: string | null; eleveCode: string | null; email: string; motDePasse: string; telephone: string | null; adresse: string | null; ville: string | null;
  pays: string | null; profession: string | null; modeParent: 'existant' | 'nouveau' | 'aucun'; parentId: number | null; parent: Record<string, any>;
}

function vide(): Saisie {
  return { prenom: '', nom: '', sexe: null, nationalite: 'Ivoirienne', dateNaissance: null, lieuNaissance: null, classeId: null, matricule: null, eleveCode: null,
    email: '', motDePasse: '', telephone: null, adresse: null, ville: null, pays: "Côte d'Ivoire", profession: null, modeParent: 'existant', parentId: null,
    parent: { prenom: '', nom: '', email: '', motDePasse: '', sexe: null, telephone: null, dateNaissance: null, lieuNaissance: null, profession: null,
      adresse: null, ville: null, pays: "Côte d'Ivoire", typeDocumentIdentite: null, numeroDocumentIdentite: null, compteBancaireId: null,
      compteBancaireActif: null, dateCreationCompteBancaire: null } };
}

/** Fiche élève : inscription (avec parent existant, nouveau ou plus tard) et modification ; parcours des années précédentes. */
@Component({
  selector: 'mt-eleve-form',
  imports: [DecimalPipe, FormsModule, RouterLink],
  template: `
<form #f="ngForm" (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/eleves">{{ lib() }}s</a><span class="sep">/</span><span class="cur">{{ fiche()?.prenom ?? 'Nouveau' }} {{ fiche()?.nom ?? '' }}</span></div>
  <div class="mt-actions ms-auto">
    @if (fiche(); as e) {
      <a class="mt-btn2" [href]="'/dirigeant/eleves/' + e.id + '/carte'"><i class="fas fa-id-card"></i>Carte scolaire</a>
      @if (e.classeId) { <a class="mt-btn2" target="_blank" [href]="'/dirigeant/eleves/' + e.id + '/certificat'"><i class="fas fa-file-signature"></i>Certificat</a> }
      <a class="mt-btn2" [routerLink]="['/direction/scolarite/eleves', e.id]"><i class="fas fa-coins"></i>Scolarité</a>
    }
    <a routerLink="/direction/eleves" class="mt-btn2">Annuler</a>
    <button type="submit" class="mt-btn" [disabled]="f.invalid || occupe()">
      @if (occupe()) { <i class="fas fa-circle-notch fa-spin"></i>Enregistrement… } @else { <i class="fas fa-floppy-disk"></i>{{ id() ? 'Enregistrer' : 'Créer la fiche' }} }</button>
  </div>
</div></div>
<main class="mt-page">
  <div class="mt-sheet">
    <div class="mt-sheet-title">
      <span class="mt-av c5">@if (apercu() || fiche()?.photo) { <img [src]="apercu() || fiche()?.photo" alt=""> }
        @else if (fiche(); as e) { {{ e.prenom.charAt(0) }}{{ e.nom.charAt(0) }} } @else { <i class="fas fa-user-graduate"></i> }</span>
      <div><div class="mt-k">Fiche {{ lib().toLowerCase() }}</div>
        <h1>{{ fiche() ? fiche()!.prenom + ' ' + fiche()!.nom : (lib() === 'Étudiant' ? 'Nouvel étudiant' : 'Nouvel élève') }}</h1>
        @if (fiche(); as e) {
          <div class="d-flex gap-2 mt-1">
            @if (e.classe) { <span class="mt-pill info">{{ e.classe }}</span> }
            @if (e.compteOuvert) { <span class="mt-pill ok"><i class="fas fa-building-columns"></i>Compte ouvert</span> }
            @if (e.parentId) { <a class="mt-pill" [routerLink]="['/direction/parents', e.parentId]"><i class="fas fa-people-roof"></i>{{ e.parent }}</a> }
          </div>
        }</div>
    </div>

    <section class="mt-section"><h3><i class="fas fa-id-card"></i>Identité</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="prenom">Prénom <span class="req">*</span></label><input class="form-control" id="prenom" name="prenom" required maxlength="100" [(ngModel)]="s.prenom"></div>
        <div class="mt-field"><label for="nom">Nom <span class="req">*</span></label><input class="form-control" id="nom" name="nom" required maxlength="100" [(ngModel)]="s.nom"></div>
        <div class="mt-field"><label for="sexe">Sexe</label><select class="form-select" id="sexe" name="sexe" [(ngModel)]="s.sexe">
          <option [ngValue]="null">Non renseigné</option><option value="M">Masculin</option><option value="F">Féminin</option></select></div>
        <div class="mt-field"><label for="nationalite">Nationalité <span class="req">*</span></label><input class="form-control" id="nationalite" name="nationalite" required placeholder="Ivoirienne" [(ngModel)]="s.nationalite"></div>
        <div class="mt-field"><label for="dn">Date de naissance</label><input type="date" class="form-control" id="dn" name="dateNaissance" [max]="aujourdhui" [(ngModel)]="s.dateNaissance"></div>
        <div class="mt-field"><label for="ln">Lieu de naissance</label><input class="form-control" id="ln" name="lieuNaissance" [(ngModel)]="s.lieuNaissance"></div>
      </div>
    </section>

    <section class="mt-section"><h3><i class="fas fa-school"></i>Scolarité</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="classe">Classe <span class="req">*</span></label>
          <select class="form-select" id="classe" name="classeId" required [(ngModel)]="s.classeId"><option [ngValue]="null">Choisir une classe…</option>
            @for (c of choix()?.classes ?? []; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select>
          <div class="help">Modifiable à tout moment.</div></div>
        <div class="mt-field"><label for="matricule">Matricule</label><input class="form-control" id="matricule" name="matricule" [(ngModel)]="s.matricule"></div>
        <div class="mt-field"><label for="code">Code élève</label><input class="form-control" id="code" name="eleveCode" placeholder="STU2026001" [(ngModel)]="s.eleveCode">
          <div class="help">Identifiant unique utilisé par la banque.</div></div>
        <div class="mt-field"><label for="photo">Photo</label><input type="file" class="form-control" id="photo" accept="image/png,image/jpeg,image/webp" (change)="choisirPhoto($event)"></div>
      </div>
    </section>

    <section class="mt-section"><h3><i class="fas fa-address-book"></i>Coordonnées et accès</h3>
      <div class="mt-fields">
        <div class="mt-field"><label for="email">Adresse e-mail <span class="req">*</span></label><input type="email" email class="form-control" id="email" name="email" required [(ngModel)]="s.email">
          <div class="help">Sert d'identifiant de connexion.</div></div>
        @if (!id()) {
          <div class="mt-field"><label for="mdp">Mot de passe <span class="req">*</span></label>
            <input type="password" class="form-control" id="mdp" name="motDePasse" required minlength="8" autocomplete="new-password" [(ngModel)]="s.motDePasse">
            <div class="help">8 caractères minimum, à communiquer à l'élève.</div></div>
        }
        <div class="mt-field"><label for="tel">Téléphone</label><input type="tel" class="form-control" id="tel" name="telephone" placeholder="+225 07 00 00 00 00" [(ngModel)]="s.telephone"></div>
        <div class="mt-field"><label for="adresse">Adresse</label><input class="form-control" id="adresse" name="adresse" [(ngModel)]="s.adresse"></div>
        <div class="mt-field"><label for="ville">Ville</label><input class="form-control" id="ville" name="ville" [(ngModel)]="s.ville"></div>
        <div class="mt-field"><label for="pays">Pays</label><input class="form-control" id="pays" name="pays" [(ngModel)]="s.pays"></div>
        <div class="mt-field"><label for="prof">Profession du responsable légal</label><input class="form-control" id="prof" name="profession" [(ngModel)]="s.profession"></div>
      </div>
    </section>

    @if (!id()) {
      <section class="mt-section"><h3><i class="fas fa-people-roof"></i>Parent ou tuteur</h3>
        <div class="mt-seg mb-3" role="radiogroup" aria-label="Parent de l'élève">
          @for (o of modes; track o.v) {
            <button type="button" role="radio" [attr.aria-checked]="s.modeParent === o.v" [class.on]="s.modeParent === o.v" (click)="s.modeParent = o.v">{{ o.l }}</button>
          }
        </div>
        @switch (s.modeParent) {
          @case ('existant') {
            <div class="mt-fields"><div class="mt-field"><label for="parentId">Parent <span class="req">*</span></label>
              <select class="form-select" id="parentId" name="parentId" required [(ngModel)]="s.parentId"><option [ngValue]="null">Choisir un parent…</option>
                @for (p of choix()?.parents ?? []; track p.id) { <option [ngValue]="p.id">{{ p.nom }}{{ p.email ? ' — ' + p.email : '' }}</option> }</select></div></div>
          }
          @case ('nouveau') {
            <div class="mt-fields">
              <div class="mt-field"><label for="pPrenom">Prénom <span class="req">*</span></label><input class="form-control" id="pPrenom" name="pPrenom" required [(ngModel)]="s.parent['prenom']"></div>
              <div class="mt-field"><label for="pNom">Nom <span class="req">*</span></label><input class="form-control" id="pNom" name="pNom" required [(ngModel)]="s.parent['nom']"></div>
              <div class="mt-field"><label for="pEmail">Adresse e-mail <span class="req">*</span></label><input type="email" email class="form-control" id="pEmail" name="pEmail" required [(ngModel)]="s.parent['email']"></div>
              <div class="mt-field"><label for="pMdp">Mot de passe <span class="req">*</span></label><input type="password" class="form-control" id="pMdp" name="pMdp" required minlength="8" autocomplete="new-password" [(ngModel)]="s.parent['motDePasse']"></div>
              <div class="mt-field"><label for="pSexe">Sexe</label><select class="form-select" id="pSexe" name="pSexe" [(ngModel)]="s.parent['sexe']">
                <option [ngValue]="null">Non renseigné</option><option value="M">Masculin</option><option value="F">Féminin</option></select></div>
              <div class="mt-field"><label for="pTel">Téléphone</label><input type="tel" class="form-control" id="pTel" name="pTel" placeholder="+225 07 00 00 00 00" [(ngModel)]="s.parent['telephone']"></div>
              <div class="mt-field"><label for="pDn">Date de naissance</label><input type="date" class="form-control" id="pDn" name="pDn" [(ngModel)]="s.parent['dateNaissance']"></div>
              <div class="mt-field"><label for="pLn">Lieu de naissance</label><input class="form-control" id="pLn" name="pLn" [(ngModel)]="s.parent['lieuNaissance']"></div>
              <div class="mt-field"><label for="pProf">Profession</label><input class="form-control" id="pProf" name="pProf" [(ngModel)]="s.parent['profession']"></div>
              <div class="mt-field"><label for="pAdr">Adresse</label><input class="form-control" id="pAdr" name="pAdr" [(ngModel)]="s.parent['adresse']"></div>
              <div class="mt-field"><label for="pVille">Ville</label><input class="form-control" id="pVille" name="pVille" [(ngModel)]="s.parent['ville']"></div>
              <div class="mt-field"><label for="pPays">Pays</label><input class="form-control" id="pPays" name="pPays" [(ngModel)]="s.parent['pays']"></div>
              <div class="mt-field"><label for="pDoc">Pièce d'identité</label><input class="form-control" id="pDoc" name="pDoc" placeholder="CNI, passeport…" [(ngModel)]="s.parent['typeDocumentIdentite']"></div>
              <div class="mt-field"><label for="pNumDoc">Numéro de la pièce</label><input class="form-control" id="pNumDoc" name="pNumDoc" [(ngModel)]="s.parent['numeroDocumentIdentite']"></div>
              <div class="mt-field"><label for="pCb">Identifiant du compte bancaire</label><input class="form-control" id="pCb" name="pCb" [(ngModel)]="s.parent['compteBancaireId']">
                <div class="help">À renseigner si le parent a déjà un compte.</div></div>
              <div class="mt-field"><label for="pCbA">Compte actif</label><select class="form-select" id="pCbA" name="pCbA" [(ngModel)]="s.parent['compteBancaireActif']">
                <option [ngValue]="null">Non renseigné</option><option [ngValue]="true">Oui</option><option [ngValue]="false">Non</option></select></div>
              <div class="mt-field"><label for="pCbD">Date d'ouverture du compte</label><input type="date" class="form-control" id="pCbD" name="pCbD" [(ngModel)]="s.parent['dateCreationCompteBancaire']"></div>
            </div>
          }
          @case ('aucun') {
            <div class="mt-alert mb-0"><i class="fas fa-circle-info"></i><div>L'élève sera créé sans parent. Vous pourrez le rattacher depuis la fiche du parent.</div></div>
          }
        }
      </section>
    }

    @if (fiche()?.parcours?.length) {
      <section class="mt-card">
        <div class="mt-card-h"><h2>Parcours</h2></div>
        <table class="mt-table">
          <thead><tr><th>Année</th><th>Classe</th><th>Moyenne</th><th>Rang</th><th>Décision</th><th>Année suivante</th></tr></thead>
          <tbody>@for (a of fiche()!.parcours; track a.annee) {
            <tr><td class="mt-t1">{{ a.annee }}</td><td>{{ a.classe ?? '—' }}</td><td class="mt-num">{{ a.moyenne !== null ? (a.moyenne | number: '1.2-2') : '—' }}</td>
              <td>{{ a.rang ?? '—' }}</td>
              <td>@if (a.decision) { <span class="mt-pill" [class.ok]="a.decision === 'ADMIS'" [class.warn]="a.decision === 'REDOUBLE'">{{ a.decisionLibelle }}</span> }</td>
              <td>{{ a.classeSuivante ?? '—' }}</td></tr>
          }</tbody>
        </table>
      </section>
    }
  </div>
</main>
</form>`,
})
export class EleveForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly retour = inject(Retour);
  protected readonly choix = signal<ChoixEleve | null>(null);
  protected readonly fiche = signal<FicheEleve | null>(null);
  protected readonly lib = signal('Élève');
  protected readonly occupe = signal(false);
  protected readonly apercu = signal<string | null>(null);
  protected readonly aujourdhui = new Date().toISOString().slice(0, 10);
  protected readonly modes = [{ v: 'existant' as const, l: 'Parent déjà enregistré' }, { v: 'nouveau' as const, l: 'Nouveau parent' }, { v: 'aucun' as const, l: 'Plus tard' }];
  protected s: Saisie = vide();
  private photo: File | null = null;

  async ngOnInit() {
    try {
      const c = await firstValueFrom(this.http.get<ChoixEleve>('/web-api/direction/eleves/choix'));
      this.choix.set(c);
      this.lib.set(c.libelle);
      const id = Number(this.id());
      if (id) this.afficher(await firstValueFrom(this.http.get<FicheEleve>(`/web-api/direction/eleves/${id}`)));
    } catch (err) {
      this.retour.erreur(err);
      this.router.navigateByUrl('/direction/eleves');
    }
  }

  private afficher(e: FicheEleve) {
    this.fiche.set(e);
    this.s = { ...vide(), prenom: e.prenom, nom: e.nom, sexe: e.sexe, nationalite: e.nationalite ?? '', dateNaissance: e.dateNaissance,
      lieuNaissance: e.lieuNaissance, classeId: e.classeId, matricule: e.matricule, eleveCode: e.eleveCode, email: e.email, telephone: e.telephone,
      adresse: e.adresse, ville: e.ville, pays: e.pays, profession: e.profession };
  }

  protected choisirPhoto(ev: Event) {
    this.photo = (ev.target as HTMLInputElement).files?.[0] ?? null;
    this.apercu.set(this.photo ? URL.createObjectURL(this.photo) : null);
  }

  protected async enregistrer() {
    this.occupe.set(true);
    const id = Number(this.id());
    const corps = { ...this.s, parent: this.s.modeParent === 'nouveau' ? this.s.parent : null, motDePasse: id ? null : this.s.motDePasse };
    const donnees = new FormData();
    donnees.append('donnees', new Blob([JSON.stringify(corps)], { type: 'application/json' }));
    if (this.photo) donnees.append('photo', this.photo);
    try {
      const e = await firstValueFrom(this.http.post<FicheEleve>(id ? `/web-api/direction/eleves/${id}` : '/web-api/direction/eleves', donnees));
      if (id) {
        this.afficher(e);
        this.photo = null;
        this.retour.ok(`Fiche de ${e.prenom} ${e.nom} enregistrée.`);
      } else {
        this.retour.ok(`${e.prenom} ${e.nom} est inscrit(e)${this.s.modeParent === 'nouveau' ? ' ; le compte du parent est créé' : ''}.`);
        this.router.navigate(['/direction/eleves', e.id]);
      }
    } catch (err) { this.retour.erreur(err); } finally { this.occupe.set(false); }
  }
}
