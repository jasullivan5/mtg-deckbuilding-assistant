import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');
const screenshots = process.env.CONFIGURED_SCREENSHOTS;

test('distinct configured token subjects keep independent evidence', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-tokens');
  await editor.getByRole('combobox', {name: 'Component 1 token subtype'}).selectOption('TREASURE');
  await expect(editor.getByText('Create Treasure tokens under my control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('configure-tokens');
  await editor.getByRole('combobox', {name: 'Component 2 token type'}).selectOption('CREATURE');
  await editor.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  const submit = editor.getByRole('button', {name: 'Find composed matches'});
  await submit.focus();
  await page.keyboard.press('Enter');
  await expect(editor.getByRole('status')).toHaveText('Evaluating composition…');
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await filter.fill('Magma Opus');
  const result = page.getByRole('button', {name: 'Magma Opus', exact: true});
  await result.focus();
  await page.keyboard.press('Enter');
  await expect(detail).toBeFocused();
  await expect(detail.getByRole('heading', {name: 'Include · Create Treasure tokens under my control'})).toBeVisible();
  await expect(detail.getByRole('heading', {name: 'Require · Create creature tokens under my control'})).toBeVisible();
  await expect(detail.getByText('Requirement met', {exact: true})).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await expect(detail.locator('pre').first()).toContainText('tokens:ANY:TREASURE');
  await expect(detail.locator('pre').first()).toContainText('script.activatedAbilities[0].effect');
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'configured-tokens-desktop.jpg'), type: 'jpeg', quality: 84, fullPage: true});
  }
});

test('configured artifact placements and modifiers remain distinct at 390 pixels', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-counters');
  await editor.getByRole('combobox', {name: 'Component 1 counter type'}).selectOption('CHARGE');
  await editor.getByRole('combobox', {name: 'Component 1 recipient type'}).selectOption('ARTIFACT');
  await expect(editor.getByText('Place charge counters on artifacts I control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  async function inspect(name: string) {
    await filter.fill(name);
    await page.getByRole('button', {name, exact: true}).click();
    await expect(detail.getByRole('heading', {name, exact: true})).toBeVisible();
  }
  await inspect('Necrogen Censer');
  await expect(detail.getByText('The qualifying recipient is an artifact you control at the placement checkpoint.')).toBeVisible();
  await inspect('Doubling Season');
  await expect(detail.getByText('Another operation must initiate the placement.')).toBeVisible();
  await expect(detail.getByText(/Only placements from effects qualify/)).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'configured-counters-narrow.jpg'), type: 'jpeg', quality: 86});
  }
  await page.getByRole('button', {name: /Needs evidence/}).click();
  await inspect('Power Conduit');
  await expect(detail.getByText('An evaluated pathway has an unresolved objective decision.')).toBeVisible();
  await inspect('Astral Cornucopia');
  await expect(detail.getByText('An evaluated pathway has an unresolved objective decision.')).toBeVisible();
});
