import { AbstractControl, ValidationErrors } from '@angular/forms';

export type MontantInvalide = 'format' | 'negatif' | 'decimales';
export type AnalyseMontant = { montant: string } | { invalide: MontantInvalide };

const SEPARATEURS_DE_MILLIERS = /[\s  ]/g;

export function analyserMontant(saisie: string): AnalyseMontant {
  const normalise = saisie.replace(SEPARATEURS_DE_MILLIERS, '').replace(',', '.');
  if (!/^-?\d+(\.\d+)?$/.test(normalise)) {
    return { invalide: 'format' };
  }
  if (normalise.startsWith('-')) {
    return { invalide: 'negatif' };
  }
  if (/\.\d{3,}$/.test(normalise)) {
    return { invalide: 'decimales' };
  }
  return { montant: normalise };
}

export function montantValide(control: AbstractControl<string>): ValidationErrors | null {
  if (!control.value) {
    return null;
  }
  const analyse = analyserMontant(control.value);
  return 'invalide' in analyse ? { montant: analyse.invalide } : null;
}

const FORMAT_EUROS = new Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR' });

export function formaterMontant(montant: string): string {
  // Intl formats a decimal string without going through a float; the ES2022 typings only declare numbers.
  return FORMAT_EUROS.format(montant as unknown as number);
}
