import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { SessionStore } from './session/session.store';

describe('App', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [App], providers: [provideRouter([])] });
  });

  it('affiche l’employeur connecté dans l’en-tête', async () => {
    TestBed.inject(SessionStore).ouvrir('EMP-001');
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('header').textContent).toContain('Connecté : EMP-001');
  });
});
