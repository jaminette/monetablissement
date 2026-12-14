import { Component, computed, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { PageUes, Ue } from '../../../core/modeles';

/** Unités d'enseignement (LMD) d'une classe et rattachement de ses matières. */
@Component({
  selector: 'mt-ues',
  imports: [FormsModule, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a routerLink="/direction/bareme">Barème et notation</a><span class="sep">/</span><span class="cur">UE · {{ p()?.classe?.nom ?? '…' }}</span></div>
  @if (credits()) { <span class="mt-count">{{ credits() }} crédits</span> }
</div></div>
<main class="mt-page">
  @if (p(); as v) {
    @if (!v.lmd) { <div class="mt-alert warn mb-3"><i class="fas fa-circle-info"></i><div>Les UE ne comptent que si le barème utilise le système LMD (<a routerLink="/direction/bareme">Barème et notation</a>).</div></div> }
    <div class="mt-acc-grille">
      <form class="mt-card mt-acc-col" style="min-width:0" (ngSubmit)="affecter()">
        <div class="mt-card-h"><h2>Matières de la classe</h2></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Matière (ECUE)</th><th class="r">Coef.</th><th>Unité d'enseignement</th></tr></thead>
          <tbody>@for (m of v.matieres; track m.id) {
            <tr><td class="mt-t1">{{ m.matiere }}</td><td class="r mt-num">{{ m.coefficient ?? '—' }}</td>
              <td><select class="form-select form-select-sm" [name]="'ue' + m.id" [(ngModel)]="m.ueId" [attr.aria-label]="'UE de ' + m.matiere">
                <option [ngValue]="null">Aucune (unité à part)</option>
                @for (u of v.ues; track u.id) { <option [ngValue]="u.id">{{ u.code }} – {{ u.intitule }}</option> }</select></td></tr>
          }</tbody>
        </table>
        @if (!v.matieres.length) { <div class="mt-empty" style="padding:24px"><p class="mb-0">Aucune matière n'est affectée à cette classe (page <a routerLink="/direction/matieres">Matières</a>).</p></div> }</div>
        @if (v.matieres.length) { <div class="mt-card-b d-flex justify-content-end" style="border-top:1px solid var(--mt-line)"><button class="mt-btn" type="submit"><i class="fas fa-check"></i>Enregistrer</button></div> }
      </form>
      <aside class="mt-acc-col">
        <section class="mt-card">
          <div class="mt-card-h"><h2>Unités d'enseignement</h2></div>
          <ul class="mt-devoirs" style="padding:0 20px 8px">@for (u of v.ues; track u.id) {
            <li class="d-flex align-items-start gap-2"><div class="flex-grow-1"><div class="qd">{{ u.code }} · {{ u.credits }} crédits{{ u.periode ? ' · ' + nomPeriode(u.periode) : '' }}</div><div class="mat">{{ u.intitule }}</div></div>
              <button class="mt-ib danger" type="button" title="Supprimer" [attr.aria-label]="'Supprimer ' + u.code" (click)="supprimer(u)"><i class="fas fa-trash"></i></button></li>
          }</ul>
          @if (!v.ues.length) { <div class="mt-empty" style="padding:20px"><p class="mb-0">Aucune UE.</p></div> }
        </section>
        <form class="mt-card" #fn="ngForm" (ngSubmit)="creer(fn)">
          <div class="mt-card-h"><h2>Nouvelle UE</h2></div>
          <div class="mt-card-b">
            <div class="row g-2">
              <div class="col-5 mt-field"><label for="code">Code</label><input class="form-control" id="code" name="code" maxlength="20" required placeholder="UE1" [(ngModel)]="n.code"></div>
              <div class="col-3 mt-field"><label for="cr">Crédits</label><input class="form-control mt-num" type="number" id="cr" name="credits" min="1" max="60" required [(ngModel)]="n.credits"></div>
              <div class="col-4 mt-field"><label for="sem">Période</label>
                <select class="form-select" id="sem" name="periode" [(ngModel)]="n.periode"><option [ngValue]="null">Toutes</option>
                  @for (x of v.periodes; track x.ordre) { <option [ngValue]="x.ordre">{{ x.libelle }}</option> }</select></div>
            </div>
            <div class="mt-field"><label for="int">Intitulé</label><input class="form-control" id="int" name="intitule" maxlength="120" required placeholder="Fondamentaux de l'informatique" [(ngModel)]="n.intitule"></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="fn.invalid"><i class="fas fa-plus"></i>Créer l'UE</button>
          </div>
        </form>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Ues {
  readonly id = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly p = signal<PageUes | null>(null);
  protected readonly credits = computed(() => (this.p()?.ues ?? []).reduce((t, u) => t + u.credits, 0));
  protected n = { code: '', intitule: '', credits: 6, periode: null as number | null };

  ngOnInit() { this.charger(); }

  private charger() {
    this.http.get<PageUes>(`/web-api/direction/ues/classes/${this.id()}`).subscribe({
      next: v => this.p.set(v), error: e => { this.retour.erreur(e); this.router.navigate(['/direction/bareme']); },
    });
  }

  protected nomPeriode(o: number) { return this.p()?.periodes.find(x => x.ordre === o)?.libelle ?? 'période ' + o; }

  protected async affecter() {
    const corps: Record<number, number | null> = {};
    this.p()!.matieres.forEach(m => corps[m.id] = m.ueId);
    try {
      this.p.set(await firstValueFrom(this.http.put<PageUes>(`/web-api/direction/ues/classes/${this.id()}/affectations`, corps)));
      this.retour.ok('Matières rattachées aux UE.');
    } catch (err) { this.retour.erreur(err); }
  }

  protected async creer(f: { resetForm: (v?: object) => void }) {
    try {
      const u = await firstValueFrom(this.http.post<Ue>(`/web-api/direction/ues/classes/${this.id()}`, this.n));
      this.retour.ok(`UE ${u.code} créée : rattachez-lui ses matières.`);
      f.resetForm({ code: '', intitule: '', credits: 6, periode: null });
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }

  protected async supprimer(u: Ue) {
    if (!(await this.retour.confirmerSuppression(`${u.code} – ${u.intitule}`, 'Ses matières seront détachées.'))) return;
    try {
      await firstValueFrom(this.http.delete(`/web-api/direction/ues/${u.id}`));
      this.retour.ok(`UE ${u.code} supprimée ; ses matières sont détachées.`);
      this.charger();
    } catch (err) { this.retour.erreur(err); }
  }
}
