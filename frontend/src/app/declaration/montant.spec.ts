import { analyserMontant } from './montant';

describe('analyserMontant', () => {
  it.each([
    ['12 500,50', 12500.5],
    ['12 500,5', 12500.5],
    ['1000.00', 1000],
    ['0', 0],
  ])('accepte « %s »', (saisie, montant) => {
    expect(analyserMontant(saisie)).toEqual({ montant });
  });

  it.each([
    ['12a', 'format'],
    ['12,5,0', 'format'],
    ['-10', 'negatif'],
    ['10,505', 'decimales'],
  ])('refuse « %s » (%s)', (saisie, invalide) => {
    expect(analyserMontant(saisie)).toEqual({ invalide });
  });
});
