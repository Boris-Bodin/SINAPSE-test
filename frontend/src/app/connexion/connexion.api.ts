import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of, timeout } from 'rxjs';
import { DELAI_REPONSE_SERVEUR_MS } from '../shared/delai-reponse';

export type ConnexionOutcome = 'connecte' | 'employeur-inconnu' | 'indisponible';

@Injectable({ providedIn: 'root' })
export class ConnexionApi {
  private readonly http = inject(HttpClient);

  connecter(employeurId: string): Observable<ConnexionOutcome> {
    return this.http.post('/api/connexion', { employeurId }).pipe(
      timeout(DELAI_REPONSE_SERVEUR_MS),
      map((): ConnexionOutcome => 'connecte'),
      catchError((erreur: unknown) =>
        of<ConnexionOutcome>(
          erreur instanceof HttpErrorResponse && erreur.status === 404 ? 'employeur-inconnu' : 'indisponible',
        ),
      ),
    );
  }
}
