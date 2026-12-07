import {
  Directive,
  ElementRef,
  EnvironmentProviders,
  Injectable,
  afterNextRender,
  inject,
  makeEnvironmentProviders,
} from '@angular/core';
import { AbstractControl, FormGroupDirective, NgForm } from '@angular/forms';
import { ErrorStateMatcher } from '@angular/material/core';
import { MAT_FORM_FIELD_DEFAULT_OPTIONS } from '@angular/material/form-field';

@Injectable()
class ErreursApresEnvoi implements ErrorStateMatcher {
  isErrorState(control: AbstractControl | null, form: FormGroupDirective | NgForm | null): boolean {
    return !!control?.invalid && !!form?.submitted;
  }
}

export function provideFormulaires(): EnvironmentProviders {
  return makeEnvironmentProviders([
    { provide: ErrorStateMatcher, useClass: ErreursApresEnvoi },
    {
      provide: MAT_FORM_FIELD_DEFAULT_OPTIONS,
      useValue: { appearance: 'outline', subscriptSizing: 'dynamic' },
    },
  ]);
}

/**
 * Material announces every hint and error change through a live region. Focus already lands on
 * the invalid field, whose description carries the error, so screen readers read it twice and
 * re-read the hint on each keystroke. The page announces a summary through LiveAnnouncer instead.
 */
@Directive({ selector: 'mat-form-field' })
export class MessagesSansRegionLive {
  constructor() {
    const champ: HTMLElement = inject(ElementRef).nativeElement;
    afterNextRender(() => champ.querySelector('[aria-live]')?.removeAttribute('aria-live'));
  }
}

export function annonceChampsACorriger(libelles: readonly string[]): string {
  const nombre = libelles.length > 1 ? `${libelles.length} champs à corriger` : '1 champ à corriger';
  return `${nombre} : ${libelles.join(', ')}.`;
}
