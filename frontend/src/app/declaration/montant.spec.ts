import { analyserMontant, formaterMontant } from './montant';

describe('analyserMontant', () => {
  it.each([
    ['12 500,50', '12500.50'],
    ['12 500,5', '12500.5'],
    ['1000.00', '1000.00'],
    ['0', '0'],
    ['12 345 678 901 234 567,89', '12345678901234567.89'],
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

  it('affiche un grand montant sans changer ses centimes', () => {
    expect(formaterMontant('12345678901234567.89').replace(/\s/g, ' ')).toBe('12 345 678 901 234 567,89 €');
  });
});
