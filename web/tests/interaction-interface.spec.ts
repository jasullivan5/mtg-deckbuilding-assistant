import {expect, test} from '@playwright/test';

test('the research index supports keyboard entry, loading and recoverable errors at 390 px', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.route('**/api/v1/health', route => route.fulfill({json: {
    applicationRevision: 'fixture', argentumCommit: 'fixture', engineMode: 'app-stable',
  }}));
  await page.route('**/api/v1/objectives', route => route.fulfill({json: []}));
  let release!: () => void;
  const delay = new Promise<void>(resolve => { release = resolve; });
  await page.route('**/api/v1/interactions/producer', async route => {
    const {producer} = route.request().postDataJSON();
    if (producer === 'Murder') {
      await delay;
      await route.fulfill({status: 422, json: {message: 'Murder has no supported sacrifice payment for this investigation.'}});
    } else {
      await route.fulfill({json: {card: 'Mogg Fanatic', actions: [{
        id: 'test-action', face: 'front', path: 'action', paymentPath: 'action.cost',
        description: 'Sacrifice this permanent as an activation cost.', effect: 'Deal 1 damage to any target',
        targets: ['any target'], requirements: ['Pay the sacrifice cost.'],
      }] }});
    }
  });
  await page.goto('/');
  await page.getByText('Developer research index', {exact: true}).click();
  const entry = page.getByRole('button', {name: 'Interaction Investigator', exact: true});
  await entry.focus();
  await page.keyboard.press('Enter');
  const investigator = page.getByRole('region', {name: 'Interaction Investigator', exact: true});
  await expect(investigator).toBeVisible();
  const name = investigator.getByRole('textbox', {name: 'Producing card'});
  await name.fill('Murder');
  await name.press('Enter');
  await expect(investigator.getByRole('status')).toHaveText('Reading sacrifice abilities…');
  release();
  await expect(investigator.getByRole('alert')).toContainText('Murder has no supported sacrifice payment');
  await name.fill('Mogg Fanatic');
  await name.press('Enter');
  await expect(investigator.getByRole('button', {name: 'Find responders'})).toBeEnabled();
  await expect(investigator.getByText('Legal activation targets required:', {exact: false})).toBeVisible();
  await expect(investigator.getByRole('alert')).toHaveCount(0);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
});
