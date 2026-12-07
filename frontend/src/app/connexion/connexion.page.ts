import { LiveAnnouncer } from '@angular/cdk/a11y';
import { Component, ElementRef, Injector, inject, signal, viewChild } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { SessionStore } from '../session/session.store';
import { focusAfterRender, focusFirstInvalidField } from '../shared/focus';
import { MessagesSansRegionLive, annonceChampsACorriger } from '../shared/formulaires';
import { ConnexionApi, ConnexionOutcome } from './connexion.api';

@Component({
  selector: 'app-connexion-page',
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MessagesSansRegionLive,
  ],
  templateUrl: './connexion.page.html',
})
export class ConnexionPage {
  private readonly api = inject(ConnexionApi);
  private readonly session = inject(SessionStore);
  private readonly router = inject(Router);
  private readonly annonceur = inject(LiveAnnouncer);
  private readonly injector = inject(Injector);
  private readonly host: HTMLElement = inject(ElementRef).nativeElement;
  private readonly bandeau = viewChild<ElementRef<HTMLElement>>('bandeau');

  protected readonly sessionExpiree = this.session.sessionExpiree;
  protected readonly connexionEnCours = signal(false);
  protected readonly serviceIndisponible = signal(false);
  protected readonly form = new FormGroup({
    identifiant: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, Validators.pattern(/\S/)],
    }),
  });

  constructor() {
    if (this.sessionExpiree()) {
      this.focusBandeau();
    }
  }

  protected connecter(): void {
    if (this.connexionEnCours()) {
      return;
    }
    if (this.form.invalid) {
      this.signalerChampACorriger();
      return;
    }
    const employeurId = this.form.controls.identifiant.value.trim();
    this.connexionEnCours.set(true);
    this.serviceIndisponible.set(false);
    this.api.connecter(employeurId).subscribe((outcome) => this.traiter(outcome, employeurId));
  }

  private traiter(outcome: ConnexionOutcome, employeurId: string): void {
    this.connexionEnCours.set(false);
    switch (outcome) {
      case 'connecte':
        this.session.ouvrir(employeurId);
        void this.router.navigateByUrl('/declaration');
        break;
      case 'employeur-inconnu':
        this.form.controls.identifiant.setErrors({ inconnu: employeurId });
        void this.annonceur.announce(`Aucun employeur ne correspond à « ${employeurId} ».`, 'polite');
        focusFirstInvalidField(this.host, this.injector);
        break;
      case 'indisponible':
        this.serviceIndisponible.set(true);
        this.focusBandeau();
        break;
    }
  }

  private signalerChampACorriger(): void {
    void this.annonceur.announce(annonceChampsACorriger(['Identifiant employeur']), 'polite');
    focusFirstInvalidField(this.host, this.injector);
  }

  private focusBandeau(): void {
    focusAfterRender(() => this.bandeau()?.nativeElement, this.injector);
  }
}
