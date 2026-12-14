import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Identifiants, MembrePersonnel, PagePersonnel } from '../../../core/modeles';

/** Personnel administratif : comptes, fonction, domaines ouverts dans l'espace Direction, mot de passe provisoire. */
@Component({
  selector: 'mt-personnel',
  imports: [FormsModule],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Personnel et accès</span></div>
  @if (d(); as v) { <span class="mt-count">{{ v.personnels.length }} compte(s)</span> }
</div></div>
<main class="mt-page">
  @if (identifiants(); as i) {
    <div class="mt-alert ok mb-3" role="status"><i class="fas fa-key"></i>
      <div>Identifiants de <b>{{ i.nom }}</b> : <b>{{ i.email }}</b> / mot de passe provisoire <code style="font-size:15px">{{ i.motDePasse }}</code>.
        Notez-le maintenant : il ne sera plus affiché. La personne pourra le changer depuis son profil.</div>
      <button type="button" class="btn-close ms-auto" aria-label="Masquer" (click)="identifiants.set(null)"></button></div>
  }
  @if (d(); as v) {
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Personnel administratif</h2>
          <span class="mt-t2 ms-auto">Chaque personne n'accède qu'aux domaines cochés. Paramètres et comptes restent réservés au chef d'établissement.</span></div>
        <ul class="mt-devoirs" style="padding:0 20px 8px">@for (p of v.personnels; track p.id) {
          <li><form (ngSubmit)="modifier(p)">
            <div class="d-flex flex-wrap gap-2 align-items-center">
              <div class="flex-grow-1"><span class="mat">{{ p.prenom }} {{ p.nom }}</span>
                @if (!p.actif) { <span class="mt-pill late ms-1">Désactivé</span> }
                <div class="mt-t2">{{ p.email }}{{ p.telephone ? ' · ' + p.telephone : '' }}</div></div>
              <select class="form-select form-select-sm" style="width:auto" [name]="'f' + p.id" [(ngModel)]="p.fonction" [attr.aria-label]="'Fonction de ' + p.prenom">
                @for (f of v.fonctions; track f.code) { <option [value]="f.code">{{ f.libelle }}</option> }</select>
            </div>
            <div class="d-flex flex-wrap gap-3 mt-2">@for (m of v.modules; track m.code) {
              <div class="form-check"><input class="form-check-input" type="checkbox" [id]="'m' + p.id + m.code" [checked]="p.modules.includes(m.code)" (change)="basculer(p.modules, m.code)">
                <label class="form-check-label" [for]="'m' + p.id + m.code">{{ m.libelle }}</label></div>
            }</div>
            <div class="d-flex flex-wrap gap-2 align-items-center mt-2">
              <div class="form-check me-auto"><input class="form-check-input" type="checkbox" [id]="'a' + p.id" [name]="'a' + p.id" [(ngModel)]="p.actif">
                <label class="form-check-label" [for]="'a' + p.id">Compte actif</label></div>
              <button class="mt-btn2 sm" type="button" [disabled]="envoi()" (click)="reinitialiser(p)"><i class="fas fa-key"></i>Nouveau mot de passe</button>
              <button class="mt-btn sm" type="submit" [disabled]="envoi()">Enregistrer</button>
            </div>
          </form></li>
        }</ul>
        @if (!v.personnels.length) { <div class="mt-empty"><div class="ic"><i class="fas fa-id-badge"></i></div>
          <h3>Aucun membre du personnel</h3><p>Créez les comptes du censeur, de la secrétaire, de l'économe, des éducateurs…</p></div> }
      </section>
      <aside class="mt-acc-col">
        <form class="mt-card" #fn="ngForm" (ngSubmit)="creer(fn)">
          <div class="mt-card-h"><h2>Nouveau compte</h2></div>
          <div class="mt-card-b">
            <div class="row g-2">
              <div class="col-6 mt-field"><label for="pp">Prénom</label><input class="form-control" id="pp" name="prenom" required maxlength="60" [(ngModel)]="n.prenom"></div>
              <div class="col-6 mt-field"><label for="pn">Nom</label><input class="form-control" id="pn" name="nom" required maxlength="60" [(ngModel)]="n.nom"></div>
            </div>
            <div class="mt-field"><label for="pe">E-mail (identifiant)</label><input class="form-control" type="email" id="pe" name="email" required email [(ngModel)]="n.email"></div>
            <div class="mt-field"><label for="pt">Téléphone</label><input class="form-control" id="pt" name="telephone" maxlength="30" [(ngModel)]="n.telephone"></div>
            <div class="mt-field"><label for="pf">Fonction</label>
              <select class="form-select" id="pf" name="fonction" [ngModel]="n.fonction" (ngModelChange)="choisirFonction($event)">
                @for (f of v.fonctions; track f.code) { <option [value]="f.code">{{ f.libelle }}</option> }</select></div>
            <fieldset class="mb-3"><legend class="mt-t2" style="font-size:13px;font-weight:600">Domaines ouverts</legend>
              @for (m of v.modules; track m.code) {
                <div class="form-check"><input class="form-check-input" type="checkbox" [id]="'n' + m.code" [checked]="n.modules.includes(m.code)" (change)="basculer(n.modules, m.code)">
                  <label class="form-check-label" [for]="'n' + m.code">{{ m.libelle }}</label></div>
              }
            </fieldset>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="fn.invalid || envoi()"><i class="fas fa-user-plus"></i>Créer le compte</button>
            <p class="mt-t2 mt-2 mb-0">Un mot de passe provisoire est créé et affiché une seule fois.</p>
          </div>
        </form>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Personnel {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PagePersonnel | null>(null);
  protected readonly identifiants = signal<Identifiants | null>(null);
  protected readonly envoi = signal(false);
  protected n = this.vierge();

  constructor() {
    this.http.get<PagePersonnel>('/web-api/direction/personnel').subscribe({
      next: v => { this.d.set(v); this.choisirFonction(this.n.fonction); },
      error: e => this.retour.erreur(e),
    });
  }

  private vierge() { return { prenom: '', nom: '', email: '', telephone: '', fonction: 'SECRETAIRE', modules: [] as string[] }; }

  /** Les domaines suivent la fonction choisie (modifiables ensuite). */
  protected choisirFonction(code: string) {
    this.n.fonction = code;
    this.n.modules = [...(this.d()?.fonctions.find(f => f.code === code)?.modulesParDefaut ?? [])];
  }

  protected basculer(liste: string[], code: string) {
    const i = liste.indexOf(code);
    if (i >= 0) liste.splice(i, 1); else liste.push(code);
  }

  protected async creer(f: NgForm) {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<Identifiants>('/web-api/direction/personnel', this.n));
      this.d.set(r.page);
      this.identifiants.set(r);
      f.resetForm(this.vierge());
      this.n = this.vierge();
      this.choisirFonction(this.n.fonction);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async modifier(p: MembrePersonnel) {
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.put<PagePersonnel>(`/web-api/direction/personnel/${p.id}`, { fonction: p.fonction, modules: p.modules, actif: p.actif })));
      this.retour.ok('Accès mis à jour ; ils s\'appliquent à la prochaine connexion de la personne.');
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async reinitialiser(p: MembrePersonnel) {
    if (!await this.retour.confirmer('Nouveau mot de passe', `Créer un nouveau mot de passe provisoire pour ${p.prenom} ${p.nom} ? L'ancien ne fonctionnera plus.`, 'Créer', 'fa-key')) return;
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<Identifiants>(`/web-api/direction/personnel/${p.id}/mot-de-passe`, null));
      this.d.set(r.page);
      this.identifiants.set(r);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
