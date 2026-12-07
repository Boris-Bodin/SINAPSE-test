import { depotOutcomeDepuisStatut } from './depot-outcome';

describe('depotOutcomeDepuisStatut', () => {
  it.each([
    [201, 'cree'],
    [200, 'deja-depose'],
    [409, 'conflit'],
    [422, 'montant-refuse'],
    [401, 'session-expiree'],
    [403, 'session-expiree'],
    [0, 'indisponible'],
    [503, 'indisponible'],
    [400, 'refuse'],
  ])('traduit le statut %i en « %s »', (statut, outcome) => {
    expect(depotOutcomeDepuisStatut(statut)).toBe(outcome);
  });
});
