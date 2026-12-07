import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';
import { DepotOutcome, depotOutcomeDepuisStatut } from './depot-outcome';

export interface Declaration {
  mois: number;
  annee: number;
  montant: number;
}

@Injectable({ providedIn: 'root' })
export class DeclarationApi {
  private readonly http = inject(HttpClient);

  deposer(employeurId: string, declaration: Declaration): Observable<DepotOutcome> {
    const url = `/api/employeurs/${encodeURIComponent(employeurId)}/declarations`;
    return this.http.post(url, declaration, { observe: 'response' }).pipe(
      map((reponse) => depotOutcomeDepuisStatut(reponse.status)),
      catchError((erreur: HttpErrorResponse) => of(depotOutcomeDepuisStatut(erreur.status))),
    );
  }
}
