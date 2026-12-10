import { Component, input } from '@angular/core';
import { FormsModule, ControlContainer, NgForm } from '@angular/forms';
import { Personne } from '../core/modeles';

/** Sections communes aux fiches : identité, coordonnées, compte bancaire. */
@Component({
  selector: 'mt-champs-identite',
  imports: [FormsModule],
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
  template: `
<section class="mt-section"><h3><i class="fas fa-id-card"></i>Identité</h3>
  <div class="mt-fields">
    <div class="mt-field"><label for="prenom">Prénom <span class="req">*</span></label>
      <input class="form-control" id="prenom" name="prenom" required maxlength="100" [(ngModel)]="p().prenom"></div>
    <div class="mt-field"><label for="nom">Nom <span class="req">*</span></label>
      <input class="form-control" id="nom" name="nom" required maxlength="100" [(ngModel)]="p().nom"></div>
    <div class="mt-field"><label for="sexe">Sexe</label>
      <select class="form-select" id="sexe" name="sexe" [(ngModel)]="p().sexe">
        <option [ngValue]="null">Non renseigné</option><option value="M">Masculin</option><option value="F">Féminin</option></select></div>
    <div class="mt-field"><label for="dateNaissance">Date de naissance</label>
      <input type="date" class="form-control" id="dateNaissance" name="dateNaissance" [(ngModel)]="p().dateNaissance"></div>
    <div class="mt-field"><label for="lieuNaissance">Lieu de naissance</label>
      <input class="form-control" id="lieuNaissance" name="lieuNaissance" [(ngModel)]="p().lieuNaissance"></div>
    <div class="mt-field"><label for="profession">Profession</label>
      <input class="form-control" id="profession" name="profession" [(ngModel)]="p().profession"></div>
    <div class="mt-field"><label for="typeDoc">Pièce d'identité</label>
      <input class="form-control" id="typeDoc" name="typeDocumentIdentite" placeholder="CNI, passeport…" [(ngModel)]="p().typeDocumentIdentite"></div>
    <div class="mt-field"><label for="numDoc">Numéro de la pièce</label>
      <input class="form-control" id="numDoc" name="numeroDocumentIdentite" [(ngModel)]="p().numeroDocumentIdentite"></div>
  </div>
</section>
<section class="mt-section"><h3><i class="fas fa-address-book"></i>Coordonnées</h3>
  <div class="mt-fields">
    <div class="mt-field"><label for="email">Adresse e-mail <span class="req">*</span></label>
      <input type="email" class="form-control" id="email" name="email" required [(ngModel)]="p().email"></div>
    <div class="mt-field"><label for="telephone">Téléphone</label>
      <input type="tel" class="form-control" id="telephone" name="telephone" placeholder="+225 07 00 00 00 00" [(ngModel)]="p().telephone"></div>
    <div class="mt-field"><label for="adresse">Adresse</label>
      <input class="form-control" id="adresse" name="adresse" [(ngModel)]="p().adresse"></div>
    <div class="mt-field"><label for="ville">Ville</label>
      <input class="form-control" id="ville" name="ville" [(ngModel)]="p().ville"></div>
    <div class="mt-field"><label for="pays">Pays</label>
      <input class="form-control" id="pays" name="pays" [(ngModel)]="p().pays"></div>
  </div>
</section>
<section class="mt-section"><h3><i class="fas fa-building-columns"></i>Compte bancaire</h3>
  <div class="mt-fields">
    <div class="mt-field"><label for="cbId">Identifiant du compte</label>
      <input class="form-control" id="cbId" name="compteBancaireId" [(ngModel)]="p().compteBancaireId"></div>
    <div class="mt-field"><label for="cbActif">Compte actif</label>
      <select class="form-select" id="cbActif" name="compteBancaireActif" [(ngModel)]="p().compteBancaireActif">
        <option [ngValue]="null">Non renseigné</option><option [ngValue]="true">Oui</option><option [ngValue]="false">Non</option></select></div>
    <div class="mt-field"><label for="cbDate">Date d'ouverture</label>
      <input type="date" class="form-control" id="cbDate" name="dateCreationCompteBancaire" [(ngModel)]="p().dateCreationCompteBancaire"></div>
  </div>
</section>`,
})
export class ChampsIdentite {
  readonly p = input.required<Personne>();
}
