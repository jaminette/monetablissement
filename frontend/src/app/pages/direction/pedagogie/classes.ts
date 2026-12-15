import { Component, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../../core/session';
import { Retour } from '../../../core/retour';
import { Classe, ContexteClasses } from '../../../core/modeles';

@Component({
  selector: 'mt-classes',
  imports: [RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <a routerLink="nouvelle" class="mt-btn"><i class="fas fa-plus"></i>Nouvelle</a>
  <div class="mt-crumbs"><span class="cur">Classes</span></div>
  <a routerLink="/direction/filieres" class="mt-btn2"><i class="fas fa-sitemap"></i>Filières</a>
  @if (classes(); as cs) { <span class="mt-count ms-auto">{{ cs.length }} {{ cs.length > 1 ? 'classes' : 'classe' }}</span> }
</div></div>
<main class="mt-page">
  @if (classes(); as cs) {
    @if (cs.length) {
      <div class="mt-kanban">
        @for (c of cs; track c.id) {
          <article class="mt-kcard">
            <div class="menu">
              <a class="mt-ib" [href]="'/dirigeant/classes/' + c.id + '/liste.csv'" title="Liste de classe (Excel)" aria-label="Liste de classe (Excel)"><i class="fas fa-file-csv"></i></a>
              <a class="mt-ib" [href]="'/dirigeant/bulletins?classe=' + c.id" title="Bulletins" aria-label="Bulletins"><i class="fas fa-file-lines"></i></a>
              <a class="mt-ib" [routerLink]="[c.id]" title="Modifier" aria-label="Modifier"><i class="fas fa-pen"></i></a>
              <button type="button" class="mt-ib danger" title="Supprimer" aria-label="Supprimer" (click)="supprimer(c)"><i class="fas fa-trash"></i></button>
            </div>
            <div class="top">
              <span class="mt-ico" style="--c:#D9822B;width:42px;height:42px;font-size:16px"><i class="fas fa-door-open"></i></span>
              <div>
                <h3>{{ c.nom }}</h3>
                <div class="mt-t2">{{ c.eleves.length }} {{ (c.eleves.length > 1 ? libEleves() : libEleve()).toLowerCase() }}</div>
                <div class="d-flex flex-wrap gap-1 mt-1">
                  @if (c.filiereNom) { <span class="mt-pill violet">{{ c.filiereCode || c.filiereNom }}</span> }
                  @if (c.niveau) { <span class="mt-pill">{{ c.niveau }}</span> }
                </div>
              </div>
            </div>
            <div class="foot">
              @if (c.eleves.length) {
                <div class="mt-avs">
                  @for (e of c.eleves.slice(0, 5); track e.id) {
                    <span class="mt-av" [class]="'c' + (e.id % 6 + 1)" [title]="e.prenom + ' ' + e.nom">{{ (e.prenom || '').charAt(0) }}{{ (e.nom || '').charAt(0) }}</span>
                  }
                </div>
                @if (c.eleves.length > 5) { <span>+{{ c.eleves.length - 5 }}</span> }
                <a class="ms-auto" [routerLink]="['/direction/classes', c.id, 'cartes']" title="Imprimer les cartes de la classe"><i class="fas fa-id-card"></i> Cartes</a>
              } @else { <span>Classe vide</span> }
              <a [class.ms-auto]="!c.eleves.length" [href]="'/dirigeant/cours/emploi-du-temps?classeId=' + c.id">Emploi du temps <i class="fas fa-arrow-right" style="font-size:10px"></i></a>
            </div>
          </article>
        }
      </div>
    } @else {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-door-open"></i></div>
        <h3>Aucune classe pour l'instant</h3>
        <p>Créez vos classes (6ème A, 5ème B…) pour y affecter {{ libEleves().toLowerCase() }}, enseignants et cours.</p>
        <a routerLink="nouvelle" class="mt-btn"><i class="fas fa-plus"></i>Nouvelle classe</a></div></section>
    }
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Classes {
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly session = inject(Session);
  protected readonly classes = signal<Classe[] | null>(null);
  protected readonly libEleve = computed(() => this.session.etat()?.libEleve ?? 'Élève');
  protected readonly libEleves = computed(() => this.libEleve() + 's');

  constructor() { this.charger(); }

  private charger() {
    this.http.get<ContexteClasses>('/web-api/direction/classes/detail').subscribe({
      next: c => this.classes.set(c.classes), error: e => { this.classes.set([]); this.retour.erreur(e); },
    });
  }

  protected async supprimer(c: Classe) {
    if (!(await this.retour.confirmerSuppression(c.nom))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/classes/${c.id}`));
      this.retour.ok(`Classe « ${c.nom} » supprimée.`);
      this.charger();
    } catch (e) { this.retour.erreur(e); }
  }
}
