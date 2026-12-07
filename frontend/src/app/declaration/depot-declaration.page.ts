import {
  Component,
  ElementRef,
  Injector,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { LiveAnnouncer } from '@angular/cdk/a11y';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router } from '@angular/router';
import { SessionStore } from '../session/session.store';
import { focusAfterRender, focusFirstInvalidField } from '../shared/focus';
import { MessagesSansRegionLive, annonceChampsACorriger } from '../shared/formulaires';
import { BrouillonDeclaration, SaisieDeclaration } from './brouillon-declaration';
import { Declaration, DeclarationApi } from './declaration.api';
import { DepotOutcome } from './depot-outcome';
import { analyserMontant, formaterMontant, montantValide } from './montant';
import { MOIS, anneesDeclarables, libellePeriode } from './periode';

const LIBELLES_CHAMPS = { mois: 'Mois', annee: 'Année', montant: 'Montant' } as const;

@Component({
  selector: 'app-depot-declaration-page',
  imports: [
    ReactiveFormsModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MessagesSansRegionLive,
  ],
  templateUrl: './depot-declaration.page.html',
  styleUrl: './depot-declaration.page.scss',
})
export class DepotDeclarationPage {
  private readonly api = inject(DeclarationApi);
  private readonly session = inject(SessionStore);
  private readonly brouillon = inject(BrouillonDeclaration);
  private readonly router = inject(Router);
  private readonly annonceur = inject(LiveAnnouncer);
  private readonly injector = inject(Injector);
  private readonly host: HTMLElement = inject(ElementRef).nativeElement;
  private readonly titre = viewChild<ElementRef<HTMLElement>>('titre');
  private readonly bandeau = viewChild<ElementRef<HTMLElement>>('bandeau');
  private readonly champMois = viewChild<ElementRef<HTMLElement>>('champMois');
  private readonly boutonDeposer = viewChild('boutonDeposer', { read: ElementRef });
  private saisieEnvoyee: SaisieDeclaration | null = null;

  protected readonly mois = MOIS;
  protected readonly annees = anneesDeclarables(new Date());
  protected readonly envoiEnCours = signal(false);
  protected readonly resultat = signal<DepotOutcome | null>(null);
  protected readonly declarationEnvoyee = signal<Declaration | null>(null);
  protected readonly depotReussi = computed(
    () => this.resultat() === 'cree' || this.resultat() === 'deja-depose',
  );
  protected readonly periodeEnvoyee = computed(() => {
    const declaration = this.declarationEnvoyee();
    return declaration ? libellePeriode(declaration.mois, declaration.annee) : '';
  });
  protected readonly montantEnvoye = computed(() => {
    const declaration = this.declarationEnvoyee();
    return declaration ? formaterMontant(declaration.montant) : '';
  });
  protected readonly employeurId = computed(() => this.session.employeurId() ?? '');

  protected readonly form = new FormGroup({
    mois: new FormControl<number | null>(null, Validators.required),
    annee: new FormControl<number | null>(null, Validators.required),
    montant: new FormControl('', {
      nonNullable: true,
      validators: [Validators.required, montantValide],
    }),
  });

  constructor() {
    const saisieConservee = this.brouillon.reprendre(this.employeurId());
    if (saisieConservee) {
      this.form.setValue(saisieConservee);
    }
    focusAfterRender(() => this.titre()?.nativeElement, this.injector);
  }

  protected deposer(): void {
    if (this.envoiEnCours()) {
      return;
    }
    if (this.form.invalid) {
      this.signalerChampsACorriger();
      return;
    }
    this.envoyer(this.form.getRawValue(), this.declarationSaisie());
  }

  protected renvoyer(): void {
    const saisie = this.saisieEnvoyee;
    const declaration = this.declarationEnvoyee();
    if (this.envoiEnCours() || !saisie || !declaration) {
      return;
    }
    this.form.setValue(saisie);
    this.envoyer(saisie, declaration);
    focusAfterRender(() => this.boutonDeposer()?.nativeElement, this.injector);
  }

  protected deposerUneAutre(): void {
    this.form.reset();
    this.resultat.set(null);
    this.declarationEnvoyee.set(null);
    focusAfterRender(() => this.champMois()?.nativeElement, this.injector);
  }

  protected messageMontant(): string {
    const montant = this.form.controls.montant;
    if (montant.hasError('required')) {
      return "Saisissez le montant de l'assiette.";
    }
    if (montant.hasError('refuseParLeServeur')) {
      return 'Le montant a été refusé : il doit être positif ou nul.';
    }
    switch (montant.getError('montant')) {
      case 'negatif':
        return 'Le montant ne peut pas être négatif.';
      case 'decimales':
        return 'Le montant ne peut pas avoir plus de deux décimales.';
      default:
        return 'Saisissez un montant en chiffres, par exemple 12 500,00.';
    }
  }

  private signalerChampsACorriger(): void {
    const noms = Object.keys(LIBELLES_CHAMPS) as (keyof typeof LIBELLES_CHAMPS)[];
    const champsInvalides = noms.filter((nom) => this.form.controls[nom].invalid);
    void this.annonceur.announce(
      annonceChampsACorriger(champsInvalides.map((nom) => LIBELLES_CHAMPS[nom])),
      'polite',
    );
    focusFirstInvalidField(this.host, this.injector);
  }

  private envoyer(saisie: SaisieDeclaration, declaration: Declaration): void {
    this.saisieEnvoyee = saisie;
    this.envoiEnCours.set(true);
    this.figerPeriode();
    this.resultat.set(null);
    this.declarationEnvoyee.set(declaration);
    this.api
      .deposer(this.employeurId(), declaration)
      .subscribe((outcome) => this.traiter(outcome));
  }

  private figerPeriode(): void {
    this.form.controls.mois.disable();
    this.form.controls.annee.disable();
  }

  private libererPeriode(): void {
    this.form.controls.mois.enable();
    this.form.controls.annee.enable();
  }

  private declarationSaisie(): Declaration {
    const { mois, annee, montant } = this.form.getRawValue();
    const analyse = analyserMontant(montant);
    if (mois === null || annee === null || !('montant' in analyse)) {
      throw new Error('La déclaration ne peut être construite que depuis un formulaire valide');
    }
    return { mois, annee, montant: analyse.montant };
  }

  private traiter(outcome: DepotOutcome): void {
    this.envoiEnCours.set(false);
    this.libererPeriode();
    switch (outcome) {
      case 'montant-refuse':
        this.form.controls.montant.setErrors({ refuseParLeServeur: true });
        this.signalerChampsACorriger();
        return;
      case 'session-expiree':
        this.brouillon.conserver(this.employeurId(), this.form.getRawValue());
        this.session.expirer();
        void this.router.navigateByUrl('/connexion');
        return;
      default:
        this.resultat.set(outcome);
        focusAfterRender(() => this.bandeau()?.nativeElement, this.injector);
    }
  }
}
