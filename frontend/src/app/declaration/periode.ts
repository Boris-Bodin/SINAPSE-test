export const MOIS = [
  'janvier',
  'février',
  'mars',
  'avril',
  'mai',
  'juin',
  'juillet',
  'août',
  'septembre',
  'octobre',
  'novembre',
  'décembre',
] as const;

const NOMBRE_ANNEES_DECLARABLES = 3;

export function anneesDeclarables(aujourdhui: Date): number[] {
  const anneeCourante = aujourdhui.getFullYear();
  return Array.from({ length: NOMBRE_ANNEES_DECLARABLES }, (_, decalage) => anneeCourante - decalage);
}

export function libellePeriode(mois: number, annee: number): string {
  return `${MOIS[mois - 1]} ${annee}`;
}
