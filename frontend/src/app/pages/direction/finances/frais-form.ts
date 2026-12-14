import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { Code, Frais, Ref } from '../../../core/modeles';

interface Choix { annee: string; debutAnnee: string; types: Code[]; classes: Ref[]; }

/** Création ou modification d'un frais : intitulé, type, classe, caractère obligatoire et tranches. */
@Component({
  selector: 'mt-frais-form',
  imports: [FormsModule, RouterLink, MontantPipe],
  template: `
<form #fm="ngForm" (ngSubmit)="enregistrer()">
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/scolarite">Scolarité</a><span class="sep">/</span>
    <a routerLink="/direction/scolarite/frais">Frais de l'année</a><span class="sep">/</span><span class="cur">{{ id() ? titre() : 'Nouveau frais' }}</span></div>
  <div class="mt-actions" style="margin-left:auto">
    <a class="mt-btn2" routerLink="/direction/scolarite/frais">Annuler</a>
    <button class="mt-btn" type="submit" [disabled]="!f() || fm.invalid || envoi()"><i class="fas fa-floppy-disk"></i>Enregistrer</button>
  </div>
</div></div>
<main class="mt-page" style="max-width:900px">
  @if (f(); as v) {
    <section class="mt-card">
      <div class="mt-card-h"><h2>{{ id() ? 'Modifier le frais' : 'Nouveau frais' }}</h2><span class="mt-t2 ms-auto">Année {{ choix()?.annee }}</span></div>
      <div class="mt-card-b">
        <div class="row g-3">
          <div class="col-sm-6 mt-field mb-0"><label for="lib">Intitulé <span class="text-danger">*</span></label>
            <input class="form-control" id="lib" name="libelle" required maxlength="80" placeholder="Scolarité {{ choix()?.annee }}" [(ngModel)]="v.libelle"></div>
          <div class="col-sm-3 mt-field mb-0"><label for="type">Type</label>
            <select class="form-select" id="type" name="type" [(ngModel)]="v.type">@for (t of choix()?.types; track t.code) { <option [value]="t.code">{{ t.libelle }}</option> }</select></div>
          <div class="col-sm-3 mt-field mb-0"><label for="classe">Classe</label>
            <select class="form-select" id="classe" name="classeId" [(ngModel)]="v.classeId"><option [ngValue]="null">Toutes les classes</option>
              @for (c of choix()?.classes; track c.id) { <option [ngValue]="c.id">{{ c.nom }}</option> }</select></div>
          <div class="col-12"><div class="form-check">
            <input class="form-check-input" type="checkbox" id="oblig" name="obligatoire" [(ngModel)]="v.obligatoire">
            <label class="form-check-label" for="oblig">Dû par tous les élèves de la classe (décochez pour un service facultatif : cantine, transport…)</label></div></div>
        </div>

        <h3 class="mt-t1 mt-4 mb-2" style="font-size:15px">Tranches</h3>
        <table class="mt-table mt-tranches">
          <thead><tr><th>Intitulé (facultatif)</th><th class="r">Montant</th><th>Date limite</th><th class="act"><span class="mt-sr">Actions</span></th></tr></thead>
          <tbody>@for (t of v.tranches; track $index; let i = $index) {
            <tr>
              <td><input class="form-control form-control-sm" [name]="'tl' + i" [placeholder]="(i + 1) + (i ? 'e' : 're') + ' tranche'" [(ngModel)]="t.libelle" aria-label="Intitulé"></td>
              <td><input class="form-control form-control-sm text-end mt-num" type="number" min="0" step="1" [name]="'tm' + i" placeholder="50000" [(ngModel)]="t.montant" (ngModelChange)="maj()" aria-label="Montant"></td>
              <td><input class="form-control form-control-sm" type="date" [name]="'td' + i" [required]="!!t.montant" [(ngModel)]="t.dateLimite" aria-label="Date limite"></td>
              <td class="act"><button type="button" class="mt-ib danger" (click)="retirer(i)" title="Retirer" aria-label="Retirer la tranche"><i class="fas fa-xmark"></i></button></td>
            </tr>
          }</tbody>
          <tfoot><tr><td><button type="button" class="mt-btn2 sm" (click)="ajouter()"><i class="fas fa-plus"></i>Ajouter une tranche</button></td>
            <td class="r mt-t1 mt-num">{{ total() | montant }}</td><td colspan="2" class="mt-t2">Total du frais</td></tr></tfoot>
        </table>
      </div>
    </section>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>
</form>`,
})
export class FraisForm {
  readonly id = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly f = signal<Frais | null>(null);
  protected readonly choix = signal<Choix | null>(null);
  protected readonly titre = signal('');
  protected readonly envoi = signal(false);
  private readonly version = signal(0);
  protected readonly total = computed(() => { this.version(); return (this.f()?.tranches ?? []).reduce((t, x) => t + (Number(x.montant) || 0), 0); });

  async ngOnInit() {
    try {
      const c = await firstValueFrom(this.http.get<Choix>('/web-api/direction/scolarite/frais/choix'));
      this.choix.set(c);
      if (this.id()) {
        const f = await firstValueFrom(this.http.get<Frais>(`/web-api/direction/scolarite/frais/${this.id()}`));
        this.titre.set(f.libelle);
        this.f.set({ ...f, tranches: f.tranches.length ? f.tranches.map(t => ({ ...t })) : [{ libelle: null, montant: null, dateLimite: c.debutAnnee }] });
      } else {
        this.f.set({ id: null, libelle: '', type: 'SCOLARITE', classeId: null, obligatoire: true, tranches: [{ libelle: null, montant: null, dateLimite: c.debutAnnee }] });
      }
    } catch (err) { this.retour.erreur(err); this.router.navigate(['/direction/scolarite/frais']); }
  }

  protected maj() { this.version.update(v => v + 1); }
  protected ajouter() { this.f()!.tranches.push({ libelle: null, montant: null, dateLimite: null }); this.maj(); }
  protected retirer(i: number) { this.f()!.tranches.splice(i, 1); this.maj(); }

  protected async enregistrer() {
    const v = this.f()!;
    this.envoi.set(true);
    try {
      const corps = { libelle: v.libelle, type: v.type, classeId: v.classeId, obligatoire: v.obligatoire,
        tranches: v.tranches.map(t => ({ libelle: t.libelle || null, montant: t.montant ?? 0, dateLimite: t.dateLimite || null })) };
      const r = await firstValueFrom(this.id()
        ? this.http.put<Frais>(`/web-api/direction/scolarite/frais/${this.id()}`, corps)
        : this.http.post<Frais>('/web-api/direction/scolarite/frais', corps));
      this.retour.ok(`Frais « ${r.libelle} » enregistré.`);
      this.router.navigate(['/direction/scolarite/frais']);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
