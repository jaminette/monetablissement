import { Component, OnDestroy, computed, effect, inject, input, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { DatePipe, UpperCasePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DomSanitizer, SafeHtml } from '@angular/platform-browser';
import { firstValueFrom } from 'rxjs';
import { Retour } from '../core/retour';

interface Entete {
  etablissement: string; sigle: string | null; ville: string | null; telephone: string | null; anneeScolaire: string; validite: string;
  intitule: string; adresse: string | null; email: string | null; ivoirien: boolean; ministere: string | null;
  directionRegionale: string | null; codeEtablissement: string | null;
}
interface Carte {
  id: number; prenom: string; nom: string; initiales: string; photoUrl: string | null; dateNaissance: string | null; lieuNaissance: string | null;
  nationalite: string | null; numero: string; classe: string | null; filiere: string | null; niveau: string | null; qrSvg: string;
  sexe: string | null; contactNom: string | null; contactTelephone: string | null;
}
interface PageCartes { titre: string; entete: Entete; cartes: Carte[]; aujourdhui: string; }

/**
 * Cartes scolaires imprimables (recto / verso, format carte bancaire), avec changement de photo.
 * La route fournit dans data : « mode » = eleve | parent | eleve-direction | classe, et « retour » (lien du fil d'Ariane).
 */
@Component({
  selector: 'mt-cartes-scolaires',
  imports: [DatePipe, UpperCasePipe, RouterLink],
  template: `
<div class="mt-control"><div class="in">
  <div class="mt-crumbs"><a [routerLink]="retour">Retour</a><span class="sep">/</span><span class="cur">{{ d()?.titre ?? 'Cartes scolaires' }}</span></div>
  @if (d(); as v) { <span class="mt-count">{{ v.cartes.length }} carte{{ v.cartes.length > 1 ? 's' : '' }}</span> }
  @if (d()?.cartes?.length) {
    <div class="mt-actions" style="margin-left:auto"><button type="button" class="mt-btn" (click)="imprimer()"><i class="fas fa-print"></i>Imprimer</button></div>
  }
</div></div>
<main class="mt-page">
  @if (erreur()) { <div class="mt-alert err"><i class="fas fa-triangle-exclamation"></i><div>{{ erreur() }}</div></div> }
  @if (d(); as v) {
    @if (!v.cartes.length) {
      <section class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-id-card"></i></div>
        <h3>Aucune carte à imprimer</h3><p>Aucun inscrit ne correspond.</p></div></section>
    }
    <div class="mt-cartes-liste">
      @for (c of v.cartes; track c.id) {
        <section class="mt-carte-bloc">
          <div class="mt-carte-faces">
            <article class="mt-carte recto" [class.ci]="v.entete.ivoirien" [attr.aria-label]="v.entete.intitule + ' de ' + c.prenom + ' ' + c.nom">
              @if (v.entete.ivoirien) {
                <header class="ci-tete">
                  <div class="g"><b>{{ v.entete.ministere }}</b>@if (v.entete.directionRegionale) { <span>{{ v.entete.directionRegionale }}</span> }</div>
                  <span class="drapeau" aria-hidden="true"><i></i><i></i><i></i></span>
                  <div class="d"><b>République de Côte d'Ivoire</b><span>Union – Discipline – Travail</span></div>
                </header>
                <div class="ci-etab"><span class="logo"><i class="fas fa-graduation-cap"></i></span><b>{{ v.entete.etablissement }}</b>
                  @if (v.entete.codeEtablissement) { <span class="code">Code {{ v.entete.codeEtablissement }}</span> }</div>
                <div class="ci-titre"><span>{{ v.entete.intitule }}</span><span>{{ v.entete.anneeScolaire }}</span></div>
              } @else {
                <header class="bande"><span class="logo"><i class="fas fa-graduation-cap"></i></span>
                  <div class="etab"><b>{{ v.entete.etablissement }}</b><span>{{ v.entete.ville || v.entete.intitule }}</span></div>
                  <span class="annee">{{ v.entete.anneeScolaire }}</span></header>
                <div class="intitule">{{ v.entete.intitule }}</div>
              }
              <div class="corps">
                <div class="photo" [class.vide]="!c.photoUrl">
                  @if (c.photoUrl) { <img [src]="c.photoUrl" [alt]="'Photo de ' + c.prenom"> } @else { <span>{{ c.initiales }}</span> }
                </div>
                <div class="infos"><dl>
                  <dt>Matricule</dt><dd class="mono fort">{{ c.numero }}</dd>
                  <dt>Nom</dt><dd class="fort">{{ c.nom | uppercase }}</dd>
                  <dt>Prénoms</dt><dd>{{ c.prenom }}</dd>
                  <dt>Né(e) le</dt><dd>{{ c.dateNaissance ? (c.dateNaissance | date:'dd/MM/yyyy') : '—' }}{{ c.lieuNaissance ? ' à ' + c.lieuNaissance : '' }}</dd>
                  <dt>Sexe</dt><dd>{{ c.sexe || '—' }}{{ c.nationalite ? '  ·  ' + c.nationalite : '' }}</dd>
                  <dt>{{ c.filiere ? 'Filière' : 'Classe' }}</dt>
                  <dd class="fort">{{ c.filiere ? c.filiere + (c.niveau ? ' · ' + c.niveau : '') : (c.classe || '—') }}</dd>
                </dl></div>
                <div class="qr" [innerHTML]="qr(c)"></div>
              </div>
              <footer class="pied"><span>Valable jusqu'au {{ v.entete.validite | date:'dd/MM/yyyy' }}</span></footer>
            </article>
            <article class="mt-carte verso" [class.ci]="v.entete.ivoirien" aria-label="Verso de la carte">
              <div class="v-haut"><b>{{ v.entete.etablissement }}</b>
                @if (v.entete.adresse) { <span>{{ v.entete.adresse }}{{ v.entete.ville ? ', ' + v.entete.ville : '' }}</span> }
                @if (v.entete.telephone) { <span>Tél. {{ v.entete.telephone }}{{ v.entete.email ? ' · ' + v.entete.email : '' }}</span> }
              </div>
              <dl class="v-contact"><dt>En cas d'urgence, prévenir</dt>
                <dd>{{ c.contactNom ? c.contactNom + (c.contactTelephone ? ' · ' + c.contactTelephone : '') : '……………………………………' }}</dd></dl>
              <p class="v-texte">Cette carte est strictement personnelle. Elle doit être présentée à toute réquisition. Toute personne qui la trouve est priée de la rapporter à l'établissement.</p>
              <div class="v-bas"><span>Fait à {{ v.entete.ville || '…………' }}, le {{ v.aujourdhui | date:'dd/MM/yyyy' }}</span>
                <div class="v-sign"><span>Le Chef d'établissement</span><i class="cachet" aria-hidden="true"></i></div></div>
            </article>
          </div>
          @if (photoPermise) {
            <div class="mt-carte-photo">
              <div><b>{{ c.prenom }} {{ c.nom }}</b>
                <span>{{ c.photoUrl ? "Photo d'identité de face, sur fond clair." : 'Pas encore de photo : ajoutez-en une, de face, sur fond clair.' }}</span></div>
              <label class="mt-btn2" [for]="'photo' + c.id">
                @if (envoi() === c.id) { <i class="fas fa-circle-notch fa-spin"></i>Envoi… } @else { <i class="fas fa-camera"></i>{{ c.photoUrl ? 'Changer la photo' : 'Ajouter une photo' }} }</label>
              <input type="file" class="mt-sr" [id]="'photo' + c.id" accept="image/jpeg,image/png,image/webp" (change)="changerPhoto(c, $event)">
            </div>
          }
        </section>
      }
    </div>
    @if (v.cartes.length) {
      <p class="mt-carte-aide"><i class="fas fa-circle-info"></i>
        Format carte bancaire (85,6 × 54 mm), recto et verso. Imprimez à 100 % (sans « ajuster à la page ») sur papier cartonné, puis découpez et collez les deux faces.</p>
    }
  } @else if (!erreur()) {
    <div class="mt-card"><div class="mt-empty"><div class="ic"><i class="fas fa-circle-notch fa-spin"></i></div><p>Chargement…</p></div></div>
  }
</main>`,
})
export class CartesScolaires implements OnDestroy {
  /** Identifiant de la fiche ou de la classe (paramètre de route), selon le mode. */
  readonly id = input<string>();

  private readonly http = inject(HttpClient);
  private readonly retourMsg = inject(Retour);
  private readonly sanitizer = inject(DomSanitizer);
  private readonly donnees = inject(ActivatedRoute).snapshot.data;
  private readonly mode = this.donnees['mode'] as 'eleve' | 'parent' | 'eleve-direction' | 'classe';
  protected readonly retour = this.donnees['retour'] as string;
  /** Classe : impression seulement (la photo se change depuis la carte de chaque élève). */
  protected readonly photoPermise = this.mode !== 'classe';

  protected readonly d = signal<PageCartes | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly envoi = signal<number | null>(null);
  private readonly qrs = new Map<number, SafeHtml>();

  private readonly source = computed(() => {
    switch (this.mode) {
      case 'eleve': return '/web-api/eleve/carte';
      case 'parent': return '/web-api/parent/cartes';
      case 'eleve-direction': return `/web-api/direction/eleves/${this.id()}/carte`;
      default: return `/web-api/direction/classes/${this.id()}/cartes`;
    }
  });

  constructor() {
    // Les règles d'impression (masquer menus et boutons, mise en page A4) s'appuient sur cette classe
    document.body.classList.add('mt-impression-cartes');
    effect(() => {
      const url = this.source();
      this.http.get<PageCartes>(url).subscribe({
        next: v => this.afficher(v),
        error: e => this.erreur.set(e.error?.message ?? (e.status === 404 ? 'Fiche introuvable.' : 'Impossible de charger les cartes.')),
      });
    });
  }

  ngOnDestroy() { document.body.classList.remove('mt-impression-cartes'); }

  /** QR code généré par le serveur (SVG) : affiché tel quel. */
  protected qr(c: Carte): SafeHtml {
    let h = this.qrs.get(c.id);
    if (!h) { h = this.sanitizer.bypassSecurityTrustHtml(c.qrSvg ?? ''); this.qrs.set(c.id, h); }
    return h;
  }

  protected imprimer() { window.print(); }

  protected async changerPhoto(c: Carte, ev: Event) {
    const champ = ev.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    const url = this.mode === 'eleve' ? '/web-api/eleve/carte/photo'
      : this.mode === 'parent' ? `/web-api/parent/cartes/${c.id}/photo` : `/web-api/direction/eleves/${c.id}/carte/photo`;
    const f = new FormData();
    f.append('photo', fichier);
    this.envoi.set(c.id);
    try {
      this.afficher(await firstValueFrom(this.http.post<PageCartes>(url, f)));
      this.retourMsg.ok('Photo enregistrée.');
    } catch (e) {
      this.retourMsg.erreur(e);
    } finally {
      this.envoi.set(null);
    }
  }

  private afficher(v: PageCartes) {
    this.qrs.clear();
    this.d.set(v);
    this.erreur.set(null);
  }
}
