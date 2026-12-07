import axe from 'axe-core';

/** jsdom computes neither layout nor colours: contrast must be checked in a real browser. */
const RULES_REQUIRING_RENDERING = { 'color-contrast': { enabled: false } };

export async function axeViolations(element: Element): Promise<string[]> {
  const { violations } = await axe.run(element, { rules: RULES_REQUIRING_RENDERING });
  return violations.map(
    (violation) => `${violation.id} : ${violation.help} → ${violation.nodes.map((node) => node.target.join(' ')).join(', ')}`,
  );
}
