import { Component, computed, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpParams } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { PagePassage } from '../../../core/modeles';

/** Décisions de fin d'année d'une classe : proposition selon la moyenne annuelle, puis décision et classe de l'an prochain pour chaque élève. */
@Component({
  selector: 'mt-passage',
  imports: [DecimalPipe, FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/annees">Années scolaires</a><span class="sep">/</span><span class="cur">Fin d'année · {{ p()?.classe?.nom ?? '…' }}</span></div>
  @if (p(); as v) {
    <span class="mt-count">{{ v.lignes.length }} élève(s) · {{ admis() }} admis</span>
    <div class="mt-actions" style="margin-left:auto"><button type="submit" form="fPassage" class="mt-btn" [disabled]="envoi()"><i class="fas fa-check"></i>Enregistrer les décisions</button></div>
  }
</div></div>
<main class="mt-page">
  @if (p(); as v) {
    @if (!v.suivantePreparee) { <div class="mt-alert warn"><i class="fas fa-circle-info"></i>
      <div>L'année suivante n'est pas encore préparée : vous pouvez enregistrer les décisions maintenant et la préparer avant la clôture.</div></div> }

    @if (!v.dejaEnregistre) {
      <form class="mt-card mt-card-b d-flex flex-wrap align-items-end gap-3 mb-4" (ngSubmit)="proposer()">
        <div class="mt-field mb-0"><label for="seuil">Moyenne d'admission</label>
          <input type="number" class="form-control mt-num" id="seuil" name="seuil" min="0" [max]="v.echelle" step="0.25" style="width:120px" [(ngModel)]="seuil"></div>
        <div class="mt-field mb-0"><label for="vers">Classe des admis l'an prochain</label>
          <select class="form-select" id="vers" name="vers" [(ngModel)]="vers"><option [ngValue]="null">Choisir…</option>
            @for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select></div>
        <button type="submit" class="mt-btn2">Appliquer aux propositions</button>
        <p class="mt-t2 mb-0 w-100">Proposition automatique : admis si la moyenne annuelle atteint le seuil, redoublant sinon. Chaque ligne reste modifiable.</p>
      </form>
    }

    <form id="fPassage" #f="ngForm" (ngSubmit)="enregistrer()">
      <section class="mt-card mt-scroll"><table class="mt-table">
        <thead><tr><th>Élève</th><th>Moyenne annuelle</th><th>Rang</th><th>Décision</th><th>Classe l'an prochain</th></tr></thead>
        <tbody>@for (l of v.lignes; track l.eleveId) {
          <tr>
            <td><div class="mt-who"><span class="mt-av sm" [class]="'c' + (l.eleveId % 6 + 1)">@if (l.photo) { <img [src]="l.photo" alt=""> } @else { {{ (l.prenom || '').charAt(0) }}{{ (l.nom || '').charAt(0) }} }</span>
              <span class="mt-t1">{{ l.prenom }} {{ l.nom }}</span></div></td>
            <td class="mt-num" [class.text-danger]="l.moyenne !== null && l.moyenne < v.seuil">{{ l.moyenne !== null ? (l.moyenne | number: '1.2-2') : 'Sans note' }}</td>
            <td>{{ l.rang ? l.rang + (l.rang === 1 ? 'er' : 'e') : '—' }}</td>
            <td><select class="form-select" [name]="'d' + l.eleveId" required [(ngModel)]="l.decision" (ngModelChange)="changer(l, $event)" [attr.aria-label]="'Décision pour ' + l.prenom">
              @for (d of v.decisions; track d.code) { <option [value]="d.code">{{ d.libelle }}</option> }</select></td>
            <td><select class="form-select" [name]="'c' + l.eleveId" [required]="reste(l.decision)" [disabled]="!reste(l.decision)" [(ngModel)]="l.classeSuivanteId" [attr.aria-label]="'Classe de l\\'an prochain pour ' + l.prenom">
              <option [ngValue]="null">—</option>@for (c of v.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select></td>
          </tr>
        }</tbody>
      </table></section>
    </form>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Passage {
  readonly classeId = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly p = signal<PagePassage | null>(null);
  protected readonly envoi = signal(false);
  private readonly version = signal(0);
  protected readonly admis = computed(() => { this.version(); return (this.p()?.lignes ?? []).filter(l => l.decision === 'ADMIS').length; });
  protected seuil: number | null = null;
  protected vers: number | null = null;

  ngOnInit() { this.charger(); }

  protected reste(code: string | null) { return !!this.p()?.decisions.find(d => d.code === code)?.resteInscrit; }

  protected changer(l: PagePassage['lignes'][number], code: string) {
    l.decision = code;
    if (!this.reste(code)) l.classeSuivanteId = null;
    this.version.update(v => v + 1);
  }

  private charger(seuil?: number | null, vers?: number | null) {
    let q = new HttpParams();
    if (seuil != null) q = q.set('seuil', seuil);
    if (vers != null) q = q.set('vers', vers);
    this.http.get<PagePassage>(`/web-api/direction/annees/passage/${this.classeId()}`, { params: q }).subscribe({
      next: v => { this.p.set(v); this.version.update(x => x + 1); this.seuil = v.seuil; this.vers = v.vers; },
      error: e => { this.retour.erreur(e); this.router.navigate(['/direction/annees']); },
    });
  }

  protected proposer() { this.charger(this.seuil, this.vers); }

  protected async enregistrer() {
    const v = this.p()!;
    const manque = v.lignes.find(l => this.reste(l.decision) && l.classeSuivanteId === null);
    if (manque) { this.retour.erreur({ error: { message: `Choisissez la classe de l'an prochain pour ${manque.prenom} ${manque.nom}.` } }); return; }
    this.envoi.set(true);
    try {
      await firstValueFrom(this.http.put(`/web-api/direction/annees/passage/${this.classeId()}`,
        v.lignes.map(l => ({ eleveId: l.eleveId, decision: l.decision, classeSuivanteId: this.reste(l.decision) ? l.classeSuivanteId : null }))));
      this.retour.ok(`Décisions de fin d'année enregistrées pour ${v.classe.nom}.`);
      this.router.navigate(['/direction/annees']);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
