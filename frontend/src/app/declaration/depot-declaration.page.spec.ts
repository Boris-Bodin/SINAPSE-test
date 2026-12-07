import { LiveAnnouncer } from '@angular/cdk/a11y';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { axeViolations } from '../../testing/accessibility';
import { SessionStore } from '../session/session.store';
import { DELAI_REPONSE_SERVEUR_MS } from '../shared/delai-reponse';
import { provideFormulaires } from '../shared/formulaires';
import { BrouillonDeclaration } from './brouillon-declaration';
import { DepotDeclarationPage } from './depot-declaration.page';

const URL_DEPOT = '/api/employeurs/EMP-001/declarations';

describe('DepotDeclarationPage', () => {
  let fixture: ComponentFixture<DepotDeclarationPage>;
  let http: HttpTestingController;
  let page: HTMLElement;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [DepotDeclarationPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideFormulaires(),
      ],
    });
    TestBed.inject(SessionStore).ouvrir('EMP-001');
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DepotDeclarationPage);
    page = fixture.nativeElement;
    await fixture.whenStable();
  });

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  const champ = <T extends HTMLElement>(selecteur: string) => page.querySelector<T>(selecteur)!;

  function choisir(selecteur: string, libelle: string): void {
    const select = champ<HTMLSelectElement>(selecteur);
    select.selectedIndex = Array.from(select.options).findIndex((o) => o.text.trim() === libelle);
    select.dispatchEvent(new Event('change'));
  }

  function saisirMontant(valeur: string): void {
    const input = champ<HTMLInputElement>('#montant');
    input.value = valeur;
    input.dispatchEvent(new Event('input'));
  }

  function remplirDeclarationValide(): void {
    choisir('#mois', 'mars');
    choisir('#annee', String(new Date().getFullYear()));
    saisirMontant('12 500,50');
  }

  function boutonNomme(libelle: string): HTMLButtonElement {
    return Array.from(page.querySelectorAll('button')).find((bouton) => bouton.textContent?.trim() === libelle)!;
  }

  async function deposer(): Promise<void> {
    champ<HTMLButtonElement>('button[type="submit"]').click();
    await fixture.whenStable();
  }

  it('ne présente aucune violation axe à l’ouverture', async () => {
    expect(await axeViolations(page)).toEqual([]);
  });

  it('ne présente aucune violation axe quand les erreurs sont affichées', async () => {
    await deposer();

    expect(await axeViolations(page)).toEqual([]);
  });

  it.each([
    [201, 'Created'],
    [409, 'Conflict'],
  ])('ne présente aucune violation axe après une réponse %i', async (status, statusText) => {
    remplirDeclarationValide();
    await deposer();

    http.expectOne(URL_DEPOT).flush({}, { status, statusText });
    await fixture.whenStable();

    expect(await axeViolations(page)).toEqual([]);
  });

  it('place le focus sur le premier champ invalide, le mois, quand le formulaire est vide', async () => {
    await deposer();

    expect(document.activeElement).toBe(champ('#mois'));
    expect(champ('#mois').getAttribute('aria-invalid')).toBe('true');
    http.expectNone(URL_DEPOT);
  });

  it('place le focus sur le montant quand seule sa saisie est invalide', async () => {
    choisir('#mois', 'mars');
    choisir('#annee', String(new Date().getFullYear()));
    saisirMontant('1 250,505');

    await deposer();

    expect(document.activeElement).toBe(champ('#montant'));
    expect(page.textContent).toContain('Le montant ne peut pas avoir plus de deux décimales.');
    http.expectNone(URL_DEPOT);
  });

  it('place le focus sur le montant quand il est vide', async () => {
    choisir('#mois', 'mars');
    choisir('#annee', String(new Date().getFullYear()));

    await deposer();

    expect(document.activeElement).toBe(champ('#montant'));
    http.expectNone(URL_DEPOT);
  });

  it('n’affiche aucune erreur avant le premier envoi', async () => {
    champ('#mois').focus();
    champ('#mois').dispatchEvent(new Event('blur'));
    champ('#montant').focus();
    champ('#montant').dispatchEvent(new Event('blur'));
    await fixture.whenStable();

    expect(page.querySelector('mat-error')).toBeNull();
  });

  it('annonce les champs à corriger sans doubler les messages des champs', async () => {
    const annonce = vi.spyOn(TestBed.inject(LiveAnnouncer), 'announce');

    await deposer();

    expect(annonce).toHaveBeenCalledWith('3 champs à corriger : Mois, Année, Montant.', 'polite');
    expect(page.querySelector('mat-form-field [aria-live]')).toBeNull();
  });

  it('annonce seulement le champ restant à corriger', async () => {
    const annonce = vi.spyOn(TestBed.inject(LiveAnnouncer), 'announce');
    choisir('#mois', 'mars');
    choisir('#annee', String(new Date().getFullYear()));

    await deposer();

    expect(annonce).toHaveBeenCalledWith('1 champ à corriger : Montant.', 'polite');
  });

  it('décrit la période sur le groupe plutôt que sur chacun de ses champs', () => {
    expect(champ('fieldset').getAttribute('aria-describedby')).toBe('periode-aide');
    expect(champ('#mois').getAttribute('aria-describedby') ?? '').not.toContain('periode-aide');
    expect(champ('#annee').getAttribute('aria-describedby') ?? '').not.toContain('periode-aide');
  });

  it('envoie une seule requête malgré plusieurs envois successifs', async () => {
    remplirDeclarationValide();

    await deposer();
    await deposer();

    const requete = http.expectOne(URL_DEPOT);
    expect(requete.request.body).toEqual({ mois: 3, annee: new Date().getFullYear(), montant: '12500.50' });
    expect(champ('button[type="submit"]').getAttribute('aria-disabled')).toBe('true');
    expect(champ('button[type="submit"]').textContent).toContain('Envoi en cours…');
    expect(champ('[role="status"]').textContent).toContain('Envoi de la déclaration en cours');
    expect(champ('[role="status"]').closest('[aria-busy="true"]')).toBeNull();
    expect(champ('#montant').closest('[aria-busy="true"]')).not.toBeNull();
    expect(champ<HTMLInputElement>('#montant').readOnly).toBe(true);
    expect(champ('#montant').closest('mat-form-field')!.classList).toContain('montant--fige');
    requete.flush({}, { status: 201, statusText: 'Created' });
  });

  it('n’envoie qu’une requête quand le formulaire est soumis deux fois pendant l’envoi', async () => {
    remplirDeclarationValide();
    const formulaire = champ<HTMLFormElement>('form');

    formulaire.requestSubmit();
    formulaire.requestSubmit();
    await fixture.whenStable();

    http.expectOne(URL_DEPOT).flush({}, { status: 201, statusText: 'Created' });
  });

  it('explique l’assiette près du montant', () => {
    const description = champ('#montant').closest('fieldset')!.getAttribute('aria-describedby');

    expect(champ(`#${description}`).textContent).toContain('Montant servant au calcul de vos cotisations.');
  });

  it('confirme le dépôt et place le focus sur la confirmation', async () => {
    remplirDeclarationValide();
    await deposer();

    http.expectOne(URL_DEPOT).flush({}, { status: 201, statusText: 'Created' });
    await fixture.whenStable();

    expect(document.activeElement?.textContent).toContain('Déclaration déposée');
    expect(page.textContent?.replace(/\s/g, ' ')).toContain('12 500,50 €');
  });

  it('conserve la saisie et explique le conflit quand la période est déjà déclarée', async () => {
    remplirDeclarationValide();
    await deposer();

    http.expectOne(URL_DEPOT).flush({}, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();

    expect(document.activeElement?.textContent).toContain('Une autre déclaration existe déjà pour mars');
    expect(champ<HTMLInputElement>('#montant').value).toBe('12 500,50');
    expect(champ<HTMLSelectElement>('#mois').selectedOptions[0].text.trim()).toBe('mars');
  });

  it('conserve la saisie et propose de réessayer en cas de panne réseau', async () => {
    remplirDeclarationValide();
    await deposer();

    http.expectOne(URL_DEPOT).error(new ProgressEvent('error'));
    await fixture.whenStable();

    expect(document.activeElement?.textContent).toContain('Envoi impossible');
    expect(document.activeElement?.textContent).toContain("Nous n'avons pas reçu la confirmation du dépôt.");
    expect(champ<HTMLInputElement>('#montant').value).toBe('12 500,50');
  });

  it('renvoie la même déclaration quand le service ne répond pas, puis confirme celle déjà enregistrée', async () => {
    vi.useFakeTimers({
      shouldAdvanceTime: true,
      toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval'],
    });
    remplirDeclarationValide();
    await deposer();
    const premierEnvoi = http.expectOne(URL_DEPOT);

    await vi.advanceTimersByTimeAsync(DELAI_REPONSE_SERVEUR_MS);
    await fixture.whenStable();

    expect(premierEnvoi.cancelled).toBe(true);
    expect(document.activeElement?.textContent).toContain("Le service n'a pas répondu à temps");

    choisir('#mois', 'avril');
    boutonNomme('Renvoyer la déclaration').click();
    await fixture.whenStable();

    expect(document.activeElement).toBe(champ('button[type="submit"]'));
    expect(champ<HTMLSelectElement>('#mois').selectedOptions[0].text.trim()).toBe('mars');
    const renvoi = http.expectOne(URL_DEPOT);
    expect(renvoi.request.body).toEqual(premierEnvoi.request.body);

    renvoi.flush({}, { status: 200, statusText: 'OK' });
    await fixture.whenStable();

    expect(document.activeElement?.textContent).toContain('Déclaration déjà enregistrée');
  });

  it('conserve la saisie et renvoie vers la connexion quand la session a expiré', async () => {
    const navigation = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    remplirDeclarationValide();
    await deposer();

    http.expectOne(URL_DEPOT).flush({}, { status: 401, statusText: 'Unauthorized' });
    await fixture.whenStable();

    expect(navigation).toHaveBeenCalledWith('/connexion');
    expect(TestBed.inject(BrouillonDeclaration).reprendre('EMP-001')).toEqual({
      mois: 3,
      annee: new Date().getFullYear(),
      montant: '12 500,50',
    });
  });
});
