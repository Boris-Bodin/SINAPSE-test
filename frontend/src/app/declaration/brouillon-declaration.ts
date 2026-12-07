import { Injectable } from '@angular/core';

export interface SaisieDeclaration {
  mois: number | null;
  annee: number | null;
  montant: string;
}

@Injectable({ providedIn: 'root' })
export class BrouillonDeclaration {
  private brouillon: { employeurId: string; saisie: SaisieDeclaration } | null = null;

  conserver(employeurId: string, saisie: SaisieDeclaration): void {
    this.brouillon = { employeurId, saisie };
  }

  reprendre(employeurId: string): SaisieDeclaration | null {
    const brouillon = this.brouillon;
    this.brouillon = null;
    return brouillon?.employeurId === employeurId ? brouillon.saisie : null;
  }
}
