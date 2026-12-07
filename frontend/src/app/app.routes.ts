import { Routes } from '@angular/router';
import { ConnexionPage } from './connexion/connexion.page';
import { DepotDeclarationPage } from './declaration/depot-declaration.page';
import { sessionOuverte } from './session/session.guard';

export const routes: Routes = [
  { path: 'connexion', title: 'Connexion – SINAPSE', component: ConnexionPage },
  {
    path: 'declaration',
    title: 'Déposer une déclaration – SINAPSE',
    component: DepotDeclarationPage,
    canActivate: [sessionOuverte],
  },
  { path: '**', redirectTo: 'declaration' },
];
