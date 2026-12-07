import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, TimeoutError, catchError, map, of, timeout } from 'rxjs';
import { DELAI_REPONSE_SERVEUR_MS } from '../shared/delai-reponse';
import { DepotOutcome, depotOutcomeDepuisStatut } from './depot-outcome';

export interface Declaration {
  mois: number;
  annee: number;
  /** Decimal string: a JavaScript number could change the cents of a large amount before it is sent. */
  montant: string;
}

@Injectable({ providedIn: 'root' })
export class DeclarationApi {
  private readonly http = inject(HttpClient);

  deposer(employeurId: string, declaration: Declaration): Observable<DepotOutcome> {
    const url = `/api/employeurs/${encodeURIComponent(employeurId)}/declarations`;
    return this.http.post(url, declaration, { observe: 'response' }).pipe(
      timeout(DELAI_REPONSE_SERVEUR_MS),
      map((reponse) => depotOutcomeDepuisStatut(reponse.status)),
      catchError((erreur: unknown) => of(depotOutcomeDepuisErreur(erreur))),
    );
  }
}

function depotOutcomeDepuisErreur(erreur: unknown): DepotOutcome {
  if (erreur instanceof TimeoutError) {
    return 'sans-reponse';
  }
  return depotOutcomeDepuisStatut(erreur instanceof HttpErrorResponse ? erreur.status : 0);
}
