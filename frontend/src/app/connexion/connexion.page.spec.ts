import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { axeViolations } from '../../testing/accessibility';
import { SessionStore } from '../session/session.store';
import { DELAI_REPONSE_SERVEUR_MS } from '../shared/delai-reponse';
import { provideFormulaires } from '../shared/formulaires';
import { ConnexionPage } from './connexion.page';

describe('ConnexionPage', () => {
  let fixture: ComponentFixture<ConnexionPage>;
  let http: HttpTestingController;
  let page: HTMLElement;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      imports: [ConnexionPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideFormulaires(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ConnexionPage);
    page = fixture.nativeElement;
    await fixture.whenStable();
  });

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  const identifiant = () => page.querySelector<HTMLInputElement>('input')!;

  async function seConnecter(valeur: string): Promise<void> {
    identifiant().value = valeur;
    identifiant().dispatchEvent(new Event('input'));
    page.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await fixture.whenStable();
  }

  it('ne présente aucune violation axe à l’ouverture', async () => {
    expect(await axeViolations(page)).toEqual([]);
  });

  it('ne présente aucune violation axe quand l’erreur est affichée', async () => {
    await seConnecter('');

    expect(await axeViolations(page)).toEqual([]);
  });

  it.each(['', '   '])('place le focus sur l’identifiant quand il vaut « %s »', async (valeur) => {
    await seConnecter(valeur);

    expect(document.activeElement).toBe(identifiant());
    expect(page.textContent).toContain('Saisissez votre identifiant employeur.');
    http.expectNone('/api/connexion');
  });

  it('signale un employeur inconnu en conservant la saisie', async () => {
    await seConnecter('EMP-999');

    http.expectOne('/api/connexion').flush({}, { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(document.activeElement).toBe(identifiant());
    expect(identifiant().value).toBe('EMP-999');
    expect(page.textContent).toContain('Aucun employeur ne correspond à « EMP-999 »');
  });

  it('cesse d’attendre et signale le service indisponible quand il ne répond pas', async () => {
    vi.useFakeTimers({
      shouldAdvanceTime: true,
      toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval'],
    });
    await seConnecter('EMP-001');
    const requete = http.expectOne('/api/connexion');

    await vi.advanceTimersByTimeAsync(DELAI_REPONSE_SERVEUR_MS);
    await fixture.whenStable();

    expect(requete.cancelled).toBe(true);
    expect(document.activeElement?.textContent).toContain('Connexion impossible : le service ne répond pas');
  });

  it('ouvre la session et mène au dépôt', async () => {
    const navigation = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    await seConnecter(' EMP-001 ');
    const requete = http.expectOne('/api/connexion');
    expect(requete.request.body).toEqual({ employeurId: 'EMP-001' });
    requete.flush({ employeurId: 'EMP-001' });

    expect(TestBed.inject(SessionStore).employeurId()).toBe('EMP-001');
    expect(navigation).toHaveBeenCalledWith('/declaration');
  });
});
