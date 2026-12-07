import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, of } from 'rxjs';

export type ConnexionOutcome = 'connecte' | 'employeur-inconnu' | 'indisponible';

@Injectable({ providedIn: 'root' })
export class ConnexionApi {
  private readonly http = inject(HttpClient);

  connecter(employeurId: string): Observable<ConnexionOutcome> {
    return this.http.post('/api/connexion', { employeurId }).pipe(
      map((): ConnexionOutcome => 'connecte'),
      catchError((erreur: HttpErrorResponse) =>
        of<ConnexionOutcome>(erreur.status === 404 ? 'employeur-inconnu' : 'indisponible'),
      ),
    );
  }
}
