import { Pipe, PipeTransform } from '@angular/core';

/** 125000 → « 125 000 » (espaces fines comme sur les reçus) ; avec une devise : « 125 000 FCFA ». */
export function montant(v: number | null | undefined, devise?: string): string {
  if (v == null) return '—';
  const s = Math.round(Math.abs(v)).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
  return (v < 0 ? '-' : '') + s + (devise ? ' ' + devise : '');
}

@Pipe({ name: 'montant' })
export class MontantPipe implements PipeTransform {
  transform(v: number | null | undefined, devise?: string): string { return montant(v, devise); }
}
