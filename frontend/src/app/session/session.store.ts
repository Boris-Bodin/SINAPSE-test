import { Injectable, computed, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class SessionStore {
  private readonly employeur = signal<string | null>(null);
  private readonly expiree = signal(false);

  readonly employeurId = this.employeur.asReadonly();
  readonly sessionExpiree = this.expiree.asReadonly();
  readonly estOuverte = computed(() => this.employeur() !== null);

  ouvrir(employeurId: string): void {
    this.employeur.set(employeurId);
    this.expiree.set(false);
  }

  expirer(): void {
    this.employeur.set(null);
    this.expiree.set(true);
  }
}
