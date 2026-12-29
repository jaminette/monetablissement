import { Component, computed, input } from '@angular/core';
import { montant } from '../../core/montant';

const MOIS = ['janv.', 'févr.', 'mars', 'avr.', 'mai', 'juin', 'juil.', 'août', 'sept.', 'oct.', 'nov.', 'déc.'];

/** Histogramme « facturé / encaissé » des 12 derniers mois (SVG, sans bibliothèque). */
@Component({
  selector: 'mt-graphique-revenus',
  template: `
<div class="mt-graph">
  <div class="mt-legende"><span><i class="fa"></i>Facturé</span><span><i class="en"></i>Encaissé</span></div>
  <svg [attr.viewBox]="'0 0 ' + L + ' ' + H" role="img" [attr.aria-label]="resume()">
    @for (g of graduations(); track g.y) {
      <line class="grille" [attr.x1]="G" [attr.x2]="L" [attr.y1]="g.y" [attr.y2]="g.y" />
      <text class="axe" [attr.x]="G - 8" [attr.y]="g.y + 4" text-anchor="end">{{ g.l }}</text>
    }
    @for (b of barres(); track b.mois) {
      <g>
        <title>{{ b.titre }}</title>
        <rect class="zone" [attr.x]="b.x - 4" y="0" [attr.width]="pas() - 2" [attr.height]="H - 22" />
        <rect class="fa" [attr.x]="b.x" [attr.y]="b.yf" [attr.width]="b.w" [attr.height]="b.hf" rx="3" />
        <rect class="en" [attr.x]="b.x + b.w + 3" [attr.y]="b.ye" [attr.width]="b.w" [attr.height]="b.he" rx="3" />
        <text class="axe" [class.cur]="$last" [attr.x]="b.x + b.w + 1.5" [attr.y]="H - 6" text-anchor="middle">{{ b.libelle }}</text>
      </g>
    }
  </svg>
</div>`,
})
export class GraphiqueRevenus {
  readonly mois = input.required<{ mois: string; facture: number; encaisse: number }[]>();
  protected readonly L = 720;
  protected readonly H = 230;
  /** Marge gauche (graduations). */
  protected readonly G = 56;
  private readonly haut = 12;
  private readonly bas = 24;

  private readonly max = computed(() => {
    const m = Math.max(1, ...this.mois().flatMap(x => [x.facture, x.encaisse]));
    const p = Math.pow(10, Math.floor(Math.log10(m)));
    return Math.ceil(m / p) * p;
  });
  protected readonly pas = computed(() => (this.L - this.G) / Math.max(1, this.mois().length));

  protected readonly graduations = computed(() => {
    const zone = this.H - this.haut - this.bas;
    return [0, 1, 2, 3, 4].map(i => {
      const v = (this.max() * i) / 4;
      return { y: this.H - this.bas - (zone * i) / 4, l: court(v) };
    });
  });

  protected readonly barres = computed(() => {
    const zone = this.H - this.haut - this.bas;
    const pas = this.pas();
    const w = Math.max(4, Math.min(20, (pas - 14) / 2));
    return this.mois().map((m, i) => {
      const hf = (m.facture / this.max()) * zone;
      const he = (m.encaisse / this.max()) * zone;
      const [a, mm] = m.mois.split('-').map(Number);
      const x = this.G + i * pas + (pas - 2 * w - 3) / 2;
      return {
        mois: m.mois, x, w, hf, he, yf: this.H - this.bas - hf, ye: this.H - this.bas - he,
        libelle: MOIS[mm - 1] + (mm === 1 || i === 0 ? ' ' + String(a).slice(2) : ''),
        titre: `${MOIS[mm - 1]} ${a} · facturé ${montant(m.facture, 'FCFA')} · encaissé ${montant(m.encaisse, 'FCFA')}`,
      };
    });
  });

  protected readonly resume = computed(() => {
    const f = this.mois().reduce((s, m) => s + m.facture, 0);
    const e = this.mois().reduce((s, m) => s + m.encaisse, 0);
    return `Sur 12 mois : ${montant(f, 'FCFA')} facturés, ${montant(e, 'FCFA')} encaissés.`;
  });
}

/** 1 250 000 → « 1,25 M » ; 45 000 → « 45 k ». */
function court(v: number): string {
  if (v >= 1e6) return (v / 1e6).toLocaleString('fr-FR', { maximumFractionDigits: 2 }) + ' M';
  if (v >= 1e3) return (v / 1e3).toLocaleString('fr-FR', { maximumFractionDigits: 1 }) + ' k';
  return String(Math.round(v));
}
