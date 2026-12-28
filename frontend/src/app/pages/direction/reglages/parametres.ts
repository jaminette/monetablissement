import { Component, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule, NgForm } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Etablissement, PageParametres } from '../../../core/modeles';

/** Paramètres de l'établissement : identité, type, coordonnées, inscription, référentiels. */
@Component({
  selector: 'mt-parametres',
  imports: [FormsModule, RouterLink],
  template: `
<form #f="ngForm" (ngSubmit)="enregistrer(f)">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Paramètres</span></div>
  <div class="mt-actions ms-auto">
    <button type="button" class="mt-btn2" [disabled]="!f.dirty || envoi()" (click)="charger(f)">Annuler</button>
    <button type="submit" class="mt-btn" [disabled]="!p || envoi()"><i class="fas fa-floppy-disk"></i>Enregistrer</button></div>
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-settings d-grid gap-3" style="grid-template-columns: 220px minmax(0,1fr)">
      <nav class="mt-settings-nav" aria-label="Rubriques">
        @for (r of rubriques; track r.id) { <a href="#" (click)="$event.preventDefault(); aller(r.id)"><i class="fas" [class]="r.icone"></i>{{ r.titre }}</a> }
      </nav>
      <div class="mt-stack">
        <section class="mt-card mt-settings-bloc" id="identite">
          <h2>Établissement</h2>
          <div class="mt-setting">
            <div><div class="titre">Identité</div><div class="desc">Nom affiché dans la barre d'application et sur les documents.</div></div>
            <div class="mt-stack" style="gap:4px">
              <div class="mt-field"><label for="nom">Nom</label><input class="form-control" id="nom" name="nom" maxlength="150" placeholder="Lycée moderne de Cocody" [(ngModel)]="p!.nom"></div>
              <div class="mt-field"><label for="sigle">Sigle</label><input class="form-control" id="sigle" name="sigle" maxlength="30" placeholder="LMC" [(ngModel)]="p!.sigle"></div>
              <div class="mt-field"><label for="code">Code établissement</label><input class="form-control" id="code" name="codeEtablissement" placeholder="Code attribué par le ministère" [(ngModel)]="p!.codeEtablissement"></div>
              <div class="mt-field"><label for="drena">Direction régionale (DRENA)</label><input class="form-control" id="drena" name="directionRegionale" placeholder="DRENA Abidjan 1" [(ngModel)]="p!.directionRegionale"></div>
              <p class="mt-t2 mb-0">Le code et la DRENA sont imprimés sur les cartes scolaires.</p>
            </div>
          </div>
          <div class="mt-setting">
            <div><div class="titre">Type d'établissement</div><div class="desc">Dans le supérieur et le professionnel, chaque classe appartient à une filière et l'on parle d'étudiants.</div></div>
            <div class="mt-field"><label for="type">Type</label>
              <select class="form-select" id="type" name="typeEtablissement" [(ngModel)]="p!.typeEtablissement">
                @for (t of v.types; track t.code) { <option [value]="t.code">{{ t.libelle }}</option> }</select></div>
          </div>
          <div class="mt-setting">
            <div><div class="titre">Coordonnées</div><div class="desc">Adresse et contacts de l'établissement.</div></div>
            <div class="mt-stack" style="gap:4px">
              <div class="mt-field"><label for="adresse">Adresse</label><input class="form-control" id="adresse" name="adresse" [(ngModel)]="p!.adresse"></div>
              <div class="mt-field"><label for="ville">Ville</label><input class="form-control" id="ville" name="ville" [(ngModel)]="p!.ville"></div>
              <div class="mt-field"><label for="pays">Pays</label><input class="form-control" id="pays" name="pays" [(ngModel)]="p!.pays"></div>
              <div class="mt-field"><label for="tel">Téléphone</label><input class="form-control" id="tel" name="telephone" placeholder="+225 27 22 00 00 00" [(ngModel)]="p!.telephone"></div>
              <div class="mt-field"><label for="email">E-mail</label><input type="email" email class="form-control" id="email" name="email" [(ngModel)]="p!.email"></div>
              <div class="mt-field"><label for="site">Site web</label><input class="form-control" id="site" name="siteWeb" placeholder="https://" [(ngModel)]="p!.siteWeb"></div>
            </div>
          </div>
        </section>

        <section class="mt-card mt-settings-bloc" id="vitrine">
          <h2>Vitrine publique</h2>
          <div class="mt-setting">
            <div><div class="titre">Adresse de la vitrine</div><div class="desc">La page publique de l'établissement, à partager avec les familles : elle mène à la connexion.</div></div>
            <div>@if (v.vitrine) { <a [href]="v.vitrine" target="_blank" rel="noopener" class="mt-btn2 sm"><i class="fas fa-arrow-up-right-from-square"></i>{{ origine }}{{ v.vitrine }}</a> }
              @else { <span class="mt-t2">—</span> }</div>
          </div>
          <div class="mt-setting">
            <div><div class="titre">Logo</div><div class="desc">Affiché sur la vitrine et la page de connexion. JPG, PNG ou WebP, 2 Mo au plus.</div></div>
            <div class="d-flex align-items-center gap-3 flex-wrap">
              @if (p!.logo) { <img [src]="p!.logo" alt="Logo actuel" style="width:72px;height:72px;object-fit:contain;border:1px solid var(--mt-line);border-radius:12px;padding:4px;background:#fff"> }
              <label class="mt-btn2 sm mb-0"><i class="fas fa-upload"></i>{{ p!.logo ? 'Changer' : 'Choisir un logo' }}
                <input type="file" accept="image/png,image/jpeg,image/webp" hidden (change)="envoyerLogo($event)"></label>
              @if (p!.logo) { <button type="button" class="mt-btn2 sm" (click)="retirerLogo()"><i class="fas fa-trash"></i>Retirer</button> }
            </div>
          </div>
          <div class="mt-setting">
            <div><div class="titre">Présentation</div><div class="desc">Une phrase d'accroche sous le nom, puis quelques paragraphes (séparés par une ligne vide).</div></div>
            <div class="mt-stack" style="gap:4px">
              <div class="mt-field"><label for="accroche">Accroche</label><input class="form-control" id="accroche" name="accroche" maxlength="200" placeholder="Former des esprits libres et responsables depuis 1985" [(ngModel)]="p!.accroche"></div>
              <div class="mt-field"><label for="presentation">Présentation</label><textarea class="form-control" id="presentation" name="presentation" rows="6" maxlength="4000" [(ngModel)]="p!.presentation"></textarea></div>
            </div>
          </div>
        </section>

        <section class="mt-card mt-settings-bloc" id="annee">
          <h2>Année scolaire</h2>
          <div class="mt-setting">
            <div><div class="titre">Année en cours</div><div class="desc">Dates, trimestres ou semestres, verrouillage des notes et passage en classe supérieure.</div></div>
            <div class="d-flex align-items-center gap-3 flex-wrap"><b>{{ v.annee }}</b><span class="mt-t2">{{ v.nombrePeriodes }} {{ v.nomPeriode }}s</span>
              <a class="mt-btn2 sm" routerLink="/direction/annees"><i class="fas fa-calendar-days"></i>Gérer les années</a></div>
          </div>
          <div class="mt-setting">
            <div><div class="titre">Frais d'inscription</div><div class="desc">Montant demandé aux parents lors du paiement en ligne.</div></div>
            <div class="mt-stack" style="gap:4px">
              <div class="mt-field"><label for="frais">Montant</label><input type="number" min="0" step="1" class="form-control mt-num" id="frais" name="fraisInscription" [(ngModel)]="p!.fraisInscription"></div>
              <div class="mt-field"><label for="devise">Devise</label><input class="form-control" id="devise" name="devise" maxlength="3" placeholder="XOF" [(ngModel)]="p!.devise"></div>
            </div>
          </div>
        </section>

        <section class="mt-card mt-settings-bloc" id="referentiels">
          <h2>Référentiels</h2>
          <div class="mt-setting"><div><div class="titre">Filières</div><div class="desc">Formations proposées (Informatique, Gestion, Série D…) et leurs classes.</div></div>
            <div><a routerLink="/direction/filieres" class="mt-btn2 sm"><i class="fas fa-arrow-right"></i>Gérer les filières</a></div></div>
          <div class="mt-setting"><div><div class="titre">Classes</div><div class="desc">Niveaux et divisions de l'établissement.</div></div>
            <div><a routerLink="/direction/classes" class="mt-btn2 sm"><i class="fas fa-arrow-right"></i>Gérer les classes</a></div></div>
          <div class="mt-setting"><div><div class="titre">Matières et coefficients</div><div class="desc">Disciplines enseignées et leur poids dans chaque classe.</div></div>
            <div><a routerLink="/direction/matieres" class="mt-btn2 sm"><i class="fas fa-arrow-right"></i>Gérer les matières</a></div></div>
          <div class="mt-setting"><div><div class="titre">Utilisateurs</div><div class="desc">Personnel, enseignants, élèves et parents ayant accès à l'application.</div></div>
            <div class="d-flex flex-wrap gap-2"><a routerLink="/direction/personnel" class="mt-btn2 sm">Personnel</a><a routerLink="/direction/enseignants" class="mt-btn2 sm">Enseignants</a>
              <a routerLink="/direction/eleves" class="mt-btn2 sm">Élèves</a><a routerLink="/direction/parents" class="mt-btn2 sm">Parents</a></div></div>
        </section>
      </div>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
</form>`,
})
export class Parametres {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<PageParametres | null>(null);
  protected readonly envoi = signal(false);
  protected p: Etablissement | null = null;
  protected readonly rubriques = [
    { id: 'identite', titre: 'Établissement', icone: 'fa-school' }, { id: 'vitrine', titre: 'Vitrine publique', icone: 'fa-globe' }, { id: 'annee', titre: 'Année scolaire', icone: 'fa-calendar' },
    { id: 'referentiels', titre: 'Référentiels', icone: 'fa-list-check' },
  ];

  constructor() { this.charger(); }

  private afficher(v: PageParametres) { this.p = { ...v.p }; this.d.set(v); }

  protected charger(f?: NgForm) {
    this.http.get<PageParametres>('/web-api/direction/parametres').subscribe({
      next: v => { this.afficher(v); setTimeout(() => f?.form.markAsPristine()); },
      error: e => this.retour.erreur(e),
    });
  }

  protected readonly origine = location.origin;

  protected async envoyerLogo(ev: Event) {
    const champ = ev.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    const donnees = new FormData();
    donnees.append('fichier', fichier);
    try {
      const v = await firstValueFrom(this.http.post<PageParametres>('/web-api/direction/parametres/logo', donnees));
      this.d.set(v);
      if (this.p) this.p.logo = v.p.logo;
      this.retour.ok('Logo enregistré.');
    } catch (err) { this.retour.erreur(err); }
  }

  protected async retirerLogo() {
    try {
      const v = await firstValueFrom(this.http.delete<PageParametres>('/web-api/direction/parametres/logo'));
      this.d.set(v);
      if (this.p) this.p.logo = null;
      this.retour.ok('Logo retiré.');
    } catch (err) { this.retour.erreur(err); }
  }

  protected aller(id: string) { document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' }); }

  protected async enregistrer(f: NgForm) {
    this.envoi.set(true);
    try {
      this.afficher(await firstValueFrom(this.http.put<PageParametres>('/web-api/direction/parametres', this.p)));
      setTimeout(() => f.form.markAsPristine());
      this.retour.ok('Paramètres enregistrés.');
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
