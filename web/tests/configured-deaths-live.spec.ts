import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');
const screenshots = process.env.DEATH_SCREENSHOTS;

test('death modes and independent contribution evidence in the desktop Explorer', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await expect(editor.getByRole('checkbox', {checked: true})).toHaveCount(3);
  const generation = editor.getByRole('checkbox', {name: 'Causes qualifying creatures to die'});
  await generation.focus();
  await page.keyboard.press('Space');
  await expect(generation).not.toBeChecked();
  await expect(editor.getByText('My creatures die · respond or supply inputs.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await filter.fill('Doomed Dissenter');
  await page.getByRole('button', {name: 'Doomed Dissenter', exact: true}).click();
  await expect(detail.getByText(/^Responds to qualifying deaths ·/)).toBeVisible();
  await expect(detail.getByText(/^Supplies creature inputs ·/)).toBeVisible();
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'deaths-desktop.jpg'), type: 'jpeg', quality: 87, fullPage: true});
  }
});

test('token response constraints and an unresolved result at narrow width', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await editor.getByRole('combobox', {name: 'Component 1 dying creature'}).selectOption('TOKEN');
  await editor.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await editor.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await expect(editor.getByRole('checkbox', {name: 'Responds when qualifying creatures die'})).toBeDisabled();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await filter.fill('Zulaport Cutthroat');
  await page.getByRole('button', {name: 'Zulaport Cutthroat', exact: true}).click();
  await expect(detail.getByText(/^Responds to qualifying deaths ·/)).toHaveCount(2);
  await expect(detail.getByText(/For this objective, a creature token you control must actually reach the graveyard/)).toHaveCount(2);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'deaths-narrow.jpg'), type: 'jpeg', quality: 86});
  }
  await page.getByRole('button', {name: /Needs evidence/}).click();
  await filter.fill("Transmogrant's Crown");
  await page.getByRole('button', {name: "Transmogrant's Crown", exact: true}).click();
  await expect(detail.getByText('An evaluated pathway has an unresolved objective decision.')).toBeVisible();
});
