import { Component, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../../../core/retour';
import { Sauvegardes as Donnees } from '../../../core/modeles';

/** Sauvegardes de la base : liste, téléchargement, sauvegarde immédiate, marche à suivre pour restaurer. */
@Component({
  selector: 'mt-sauvegardes',
  imports: [DatePipe],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><span class="cur">Sauvegardes</span></div>
  @if (d(); as v) {
    <span class="mt-count">{{ v.fichiers.length }} sauvegarde(s)</span>
    @if (v.disponible) {
      <button class="mt-btn ms-auto" type="button" [disabled]="envoi()" (click)="sauvegarder()">
        @if (envoi()) { <i class="fas fa-circle-notch fa-spin"></i>Sauvegarde en cours… } @else { <i class="fas fa-database"></i>Sauvegarder maintenant }</button>
    }
  }
</div></div>
<main class="mt-page">
  @if (d(); as v) {
    @if (!v.disponible) {
      <div class="mt-alert warn mb-3"><i class="fas fa-triangle-exclamation"></i>
        <div>La base utilisée n'est pas PostgreSQL : les sauvegardes ne sont pas disponibles dans cet environnement.</div></div>
    }
    <div class="mt-acc-grille">
      <section class="mt-card mt-acc-col" style="min-width:0">
        <div class="mt-card-h"><h2>Sauvegardes disponibles</h2><span class="mt-t2 ms-auto">Les {{ v.conserver }} plus récentes sont gardées</span></div>
        <div class="mt-scroll"><table class="mt-table">
          <thead><tr><th>Fichier</th><th>Date</th><th class="r">Taille</th><th class="act"></th></tr></thead>
          <tbody>@for (f of v.fichiers; track f.nom) {
            <tr><td class="mt-t1 mt-num">{{ f.nom }}</td><td>{{ f.date ? (f.date | date: 'dd/MM/yyyy HH:mm') : '—' }}</td><td class="r mt-num">{{ f.tailleLisible }}</td>
              <td class="act"><a class="mt-btn2 sm" [href]="telechargement() + f.nom"><i class="fas fa-download"></i>Télécharger</a></td></tr>
          }</tbody>
        </table>
        @if (!v.fichiers.length) { <div class="mt-empty"><div class="ic"><i class="fas fa-database"></i></div>
          <h3>Aucune sauvegarde</h3><p>Créez la première avec « Sauvegarder maintenant ».</p></div> }</div>
      </section>
      <aside class="mt-acc-col">
        <section class="mt-card"><div class="mt-card-h"><h2>Réglages</h2></div>
          <div class="mt-card-b mt-t2" style="font-size:14px">
            <p><b class="text-body">Sauvegarde automatique :</b> {{ v.auto ? 'chaque nuit à 2 h 30' : 'désactivée' }}</p>
            <p><b class="text-body">Base :</b> {{ v.base ?? '—' }}</p>
            <p><b class="text-body">Dossier :</b> <code>{{ v.dossier }}</code></p>
            <p class="mb-0">Réglages dans <code>application.properties</code> : <code>app.sauvegarde.auto=true</code>, <code>app.sauvegarde.dossier</code>,
              <code>app.sauvegarde.conserver</code>, <code>app.sauvegarde.cron</code>. Copiez aussi régulièrement ce dossier sur un autre support
              (disque externe, cloud) : une sauvegarde sur le même serveur ne protège pas d'une panne du disque.</p>
          </div></section>
        <section class="mt-card"><div class="mt-card-h"><h2>Restaurer</h2></div>
          <div class="mt-card-b mt-t2" style="font-size:14px">
            <p>La restauration remplace toutes les données actuelles : elle se fait sur le serveur, application arrêtée.</p>
            <ol class="ps-3"><li>Arrêter Smart Academy.</li>
              <li>Lancer (mot de passe de la base demandé) :<br><code style="word-break:break-all">{{ v.restauration }}</code></li>
              <li>Redémarrer Smart Academy et vérifier quelques fiches.</li></ol>
          </div></section>
      </aside>
    </div>
  } @else { <div class="mt-chargement"><i class="fas fa-circle-notch fa-spin"></i></div> }
</main>`,
})
export class Sauvegardes {
  /** Adresse de l'API (donnée de la route) : direction d'un établissement seul, ou plateforme. */
  readonly api = input('/web-api/direction/sauvegardes');
  readonly telechargement = input('/dirigeant/sauvegardes/');
  private readonly http = inject(HttpClient);
  private readonly retour = inject(Retour);
  protected readonly d = signal<Donnees | null>(null);
  protected readonly envoi = signal(false);

  ngOnInit() {
    this.http.get<Donnees>(this.api()).subscribe({ next: v => this.d.set(v), error: e => this.retour.erreur(e) });
  }

  protected async sauvegarder() {
    this.envoi.set(true);
    try {
      const r = await firstValueFrom(this.http.post<{ message: string; page: Donnees }>(this.api(), null));
      this.d.set(r.page);
      this.retour.ok(r.message);
    } catch (err) { this.retour.erreur(err); }
    this.envoi.set(false);
  }
}
