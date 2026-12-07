import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SessionStore } from './session.store';

export const sessionOuverte: CanActivateFn = () =>
  inject(SessionStore).estOuverte() || inject(Router).createUrlTree(['/connexion']);
