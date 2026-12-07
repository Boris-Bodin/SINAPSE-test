import { anneesDeclarables, libellePeriode } from './periode';

describe('période', () => {
  it('propose l’année en cours et les deux précédentes', () => {
    expect(anneesDeclarables(new Date(2026, 0, 15))).toEqual([2026, 2025, 2024]);
  });

  it('nomme la période en toutes lettres', () => {
    expect(libellePeriode(8, 2026)).toBe('août 2026');
  });
});
