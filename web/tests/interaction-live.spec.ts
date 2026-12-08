import {expect, test} from '@playwright/test';
import {mkdir, readFile} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('live searches preserve revision-bound evidence, a token exclusion, and an uninterpreted event', async ({page}) => {
  const capture = process.env.INTERACTION_SCREENSHOTS;
  if (capture) await mkdir(capture, {recursive: true});
  await page.goto('/');
  await page.getByText('Developer research index', {exact: true}).click();
  await page.getByRole('button', {name: 'Interaction Investigator', exact: true}).click();
  const investigator = page.getByRole('region', {name: 'Interaction Investigator', exact: true});
  const name = investigator.getByRole('textbox', {name: 'Producing card'});
  await name.fill('Viscera Seer');
  await name.press('Enter');
  await expect(investigator.getByRole('button', {name: 'Find responders'})).toBeEnabled();
  await investigator.getByRole('combobox', {name: 'Sacrificed creature'}).selectOption('OTHER');
  await investigator.getByRole('combobox', {name: 'Token status'}).selectOption('TOKEN');
  await investigator.getByRole('combobox', {name: 'Creature owner'}).selectOption('PAYER');
  await investigator.getByRole('button', {name: 'Find responders'}).click();
  const results = investigator.getByRole('region', {name: 'Responder results'});
  await expect(results.getByRole('heading', {name: 'Death responders'})).toBeVisible({timeout: 120_000});
  const filter = results.getByRole('textbox', {name: 'Filter responders by name'});
  async function find(card: string) {
    await filter.fill(card);
    await filter.press('Enter');
    const row = results.locator('article').filter({has: page.getByRole('heading', {name: card, exact: true})});
    await expect(row).toBeVisible();
    await row.locator('summary').first().click();
    return row;
  }
  const pitiless = await find('Pitiless Plunderer');
  await expect(pitiless.getByText(/create 1 Treasure token/)).toBeVisible();
  const health = await page.request.get('/api/v1/health');
  expect(health.ok()).toBe(true);
  const frozen = JSON.parse(await readFile(new URL('../../src/test/resources/regression/interaction-investigator-controls.json', import.meta.url), 'utf8'));
  if ((await health.json()).argentumCommit === frozen.engine) {
    await pitiless.getByText('Recorded native examples (1)', {exact: true}).click();
    await expect(pitiless.getByText('Treasure entered the battlefield.', {exact: false})).toBeVisible();
  } else {
    await expect(pitiless.getByText('Recorded native examples', {exact: false})).toHaveCount(0);
  }
  await pitiless.getByText('Technical provenance', {exact: true}).click();
  await expect(pitiless.getByText('script.activatedAbilities[0].cost.atom', {exact: true}).filter({visible: true})).toBeVisible();
  if (capture) await investigator.screenshot({path: join(capture, 'interaction-match.jpg'), type: 'jpeg', quality: 87});

  await results.getByRole('button', {name: /Known incompatibilities/}).click();
  const grim = await find('Grim Haruspex');
  await expect(grim.getByText('The trigger excludes this token status.', {exact: true})).toBeVisible();
  await expect(grim.getByText('Recorded native examples', {exact: false})).toHaveCount(0);
  await page.setViewportSize({width: 390, height: 850});
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (capture) await results.screenshot({path: join(capture, 'interaction-incompatibility.jpg'), type: 'jpeg', quality: 87});

  await results.getByRole('button', {name: /Needs interpretation/}).click();
  const devil = await find('Mayhem Devil');
  await expect(devil.getByText('This native event is outside the interpreted battlefield-to-graveyard trigger family.', {exact: true})).toBeVisible();
  await expect(page.getByRole('button', {name: 'Back to Commander discovery'})).toBeVisible();
});
