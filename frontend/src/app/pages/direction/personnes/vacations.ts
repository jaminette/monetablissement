import { Component, inject, input, signal } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { MontantPipe } from '../../../core/montant';
import { Vacations as Donnees } from '../../../core/modeles';

/** Mois décalé de n (format AAAA-MM). */
export function moisDecale(mois: string, n: number): string {
  const [a, m] = mois.split('-').map(Number);
  const d = new Date(Date.UTC(a, m - 1 + n, 1));
  return d.toISOString().slice(0, 7);
}

/** Vacations du mois : vacataires, montants à valider, validés et payés ; statut et taux horaire des enseignants. */
@Component({
  selector: 'mt-vacations',
  imports: [DecimalPipe, FormsModule, RouterLink, MontantPipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Vacations</span></div>
  @if (d(); as v) {
    <div class="mt-seg" role="group" aria-label="Mois">
      <button type="button" aria-label="Mois précédent" (click)="charger(decale(v.mois, -1))"><i class="fas fa-chevron-left"></i></button>
      <button type="button" class="on">{{ v.libelleMois }}</button>
      <button type="button" aria-label="Mois suivant" (click)="charger(decale(v.mois, 1))"><i class="fas fa-chevron-right"></i></button>
    </div>
    <button class="mt-btn ms-auto" type="button" [disabled]="envoi()" (click)="relever(v.mois)"><i class="fas fa-wand-magic-sparkles"></i>Relever depuis l'emploi du temps</button>
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Vacataires du mois</h2>
          <span class="mt-t2 ms-auto">Les séances relevées sont « à valider » : retirez celles qui n'ont pas eu lieu (congés, absence), puis validez.</span></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Enseignant</th><th class="r">Taux</th><th class="r">Heures</th><th class="r">À valider</th><th class="r">Validé</th><th class="r">Payé</th><th class="act"></th></tr></thead>
          <tbody>@for (e of v.etats; track e.enseignantId) {
            <tr><td class="mt-t1">{{ e.enseignant }}</td>
              <td class="r mt-num">{{ e.taux | montant }} /h</td>
              <td class="r mt-num">{{ e.heures | number: '1.0-1' }} h</td>
              <td class="r mt-num" [class.text-warning-emphasis]="e.minutesAValider > 0">{{ e.montantAValider | montant }}</td>
              <td class="r mt-num mt-t1">{{ e.montantValide | montant }}</td>
              <td class="r mt-num">{{ e.montantPaye | montant }}</td>
              <td class="act"><a class="mt-btn2 sm" [routerLink]="['/direction/vacations', e.enseignantId]" [queryParams]="{ mois: v.mois }">Détail</a></td></tr>
          }</tbody>
        </table>
        @if (!v.etats.length) { <div class="mt-empty"><div class="ic"><i class="fas fa-business-time"></i></div>
          <h3>Aucun vacataire</h3><p>Déclarez les enseignants payés à l'heure avec le formulaire à droite.</p></div> }</div>
      </section>
      <aside class="mt-acc-col">
        <form class="mt-card" (ngSubmit)="enregistrerStatut(v.mois)">
          <div class="mt-card-h"><h2>Statut d'un enseignant</h2></div>
          <div class="mt-card-b">
            <div class="mt-field"><label for="ens">Enseignant</label>
              <select class="form-select" id="ens" name="enseignantId" [ngModel]="s.enseignantId" (ngModelChange)="choisir($event)">
                <option [ngValue]="null">Choisir…</option>
                @for (e of v.enseignants; track e.id) { <option [ngValue]="e.id">{{ e.nom }}{{ e.vacataire ? ' (vacataire)' : '' }}</option> }</select></div>
            <div class="form-check mb-2"><input class="form-check-input" type="checkbox" id="vac" name="vacataire" [(ngModel)]="s.vacataire">
              <label class="form-check-label" for="vac">Vacataire (payé à l'heure)</label></div>
            <div class="mt-field"><label for="taux">Taux horaire ({{ v.devise }})</label>
              <input class="form-control mt-num" type="number" min="0" step="100" id="taux" name="taux" placeholder="5000" [(ngModel)]="s.taux"></div>
            <button class="mt-btn w-100 justify-content-center" type="submit" [disabled]="!s.enseignantId || envoi()">Enregistrer</button>
          </div>
        </form>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Vacations {
  readonly mois = input<string>();
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  private readonly router = inject(Router);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);
  protected s = { enseignantId: null as number | null, vacataire: false, taux: null as number | null };
  protected readonly decale = moisDecale;

  ngOnInit() { this.charger(this.mois() ?? null, false); }

  protected charger(mois: string | null, maj = true) {
    if (maj) this.router.navigate([], { queryParams: { mois }, replaceUrl: true });
    this.http.get<Donnees>('/web-api/direction/vacations', { params: mois ? { mois } : {} }).subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  protected choisir(id: number | null) {
    const e = this.d()?.enseignants.find(x => x.id === id);
    this.s = { enseignantId: id, vacataire: e?.vacataire ?? false, taux: e?.taux ?? null };
  }

  protected async enregistrerStatut(mois: string) {
    this.envoi.set(true);
    try {
      this.d.set(await firstValueFrom(this.http.post<Donnees>('/web-api/direction/vacations/statut', this.s, { params: { mois } })));
      this.retour.ok(this.s.vacataire ? 'Enseignant enregistré comme vacataire.' : 'Enseignant enregistré comme permanent.');
      this.s = { enseignantId: null, vacataire: false, taux: null };
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }

  protected async relever(mois: string) {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ seances: number; vacations: Donnees }>('/web-api/direction/vacations/relever', null, { params: { mois } }));
      this.d.set(r.vacations);
      this.retour.ok(r.seances === 0 ? 'Aucune nouvelle séance à relever.' : `${r.seances} séance(s) relevée(s) depuis l'emploi du temps : vérifiez-les avant de valider.`);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
