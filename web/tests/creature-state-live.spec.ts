import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('state and token components keep independent evidence at a configurable threshold', async ({page}) => {
  await page.setViewportSize({width: 1400, height: 980});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-creature-state');
  await expect(editor.getByText('My creature has power 4+ · contributes or depends.', {exact: true})).toBeVisible();
  await editor.getByRole('checkbox', {name: 'Depends on the state'}).uncheck();
  await editor.getByRole('combobox', {name: 'Component 1 threshold'}).selectOption('3');
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('create-creature-tokens');
  await editor.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  await editor.getByRole('button', {name: 'Find composed matches'}).focus();
  await page.keyboard.press('Enter');
  await expect(editor.getByRole('status')).toHaveText('Evaluating composition…');
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Call of the Herd');
  await page.getByRole('button', {name: 'Call of the Herd', exact: true}).click();
  const details = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(details.getByText(/The token template has base power 3/)).toBeVisible();
  await expect(details.getByText('Requirement met', {exact: true})).toBeVisible();
  await details.getByText('Original objective evidence', {exact: true}).first().click();
  await expect(details.locator('pre').first()).toContainText('creature-state:POWER:3:CONTRIBUTES');
  await details.getByText('Original objective evidence', {exact: true}).first().click();
  const screenshots = process.env.CREATURE_STATE_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'creature-state-composition.jpg'), type: 'jpeg', quality: 85, fullPage: true});
  }
});

test('the graveyard trigger explains both checks at 390 pixels', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Krenko, Mob Boss');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-creature-state');
  await editor.getByRole('checkbox', {name: 'Contributes to the state'}).uncheck();
  await expect(editor.getByRole('checkbox', {name: 'Depends on the state'})).toBeDisabled();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Flamewake Phoenix');
  await page.getByRole('button', {name: 'Flamewake Phoenix', exact: true}).click();
  const details = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(details.getByText(/Requires a creature you control with power 4 or greater/)).toBeVisible();
  await expect(details.getByText(/would trigger and again at resolution/)).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  const screenshots = process.env.CREATURE_STATE_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await details.screenshot({path: join(screenshots, 'creature-state-dependency-narrow.jpg'), type: 'jpeg', quality: 85});
  }
});
