import { Injector, afterNextRender } from '@angular/core';

export function focusAfterRender(target: () => HTMLElement | null | undefined, injector: Injector): void {
  afterNextRender(() => target()?.focus(), { injector });
}

/** Relies on Angular's validity class: Material leaves aria-invalid off empty required inputs. */
export function focusFirstInvalidField(container: HTMLElement, injector: Injector): void {
  focusAfterRender(
    () => container.querySelector<HTMLElement>('[formcontrolname].ng-invalid'),
    injector,
  );
}
