export type DepotOutcome =
  | 'cree'
  | 'deja-depose'
  | 'conflit'
  | 'montant-refuse'
  | 'session-expiree'
  | 'indisponible'
  | 'sans-reponse'
  | 'refuse';

export function depotOutcomeDepuisStatut(statut: number): DepotOutcome {
  switch (statut) {
    case 201:
      return 'cree';
    case 200:
      return 'deja-depose';
    case 409:
      return 'conflit';
    case 422:
      return 'montant-refuse';
    case 401:
    case 403:
      return 'session-expiree';
  }
  return statut === 0 || statut >= 500 ? 'indisponible' : 'refuse';
}
