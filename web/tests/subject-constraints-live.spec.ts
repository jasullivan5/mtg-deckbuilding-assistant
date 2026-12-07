import {expect, test, type Page} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Requires the running Explorer.');

async function openEditor(page: Page, objective: string) {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption(objective);
  return editor;
}

async function inspect(page: Page, card: string) {
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill(card);
  await page.getByRole('button', {name: card, exact: true}).click();
  return page.getByRole('region', {name: 'Composed result inspection'});
}

test('one targeted subject combines artifact and token status on desktop', async ({page}) => {
  await page.setViewportSize({width: 1365, height: 950});
  const editor = await openEditor(page, 'configure-keywords');
  await expect(editor.getByRole('combobox', {name: 'Component 1 capability'}).locator('option[value="HASTE"]')).toHaveCount(1);
  await editor.getByRole('combobox', {name: 'Component 1 capability'}).selectOption('HASTE');
  const details = editor.getByText('Narrow the recipient', {exact: true});
  await details.focus();
  await page.keyboard.press('Enter');
  await editor.getByRole('combobox', {name: 'Component 1 artifact status'}).selectOption('ARTIFACT');
  await editor.getByRole('combobox', {name: 'Component 1 token status'}).selectOption('TOKEN');
  await expect(editor.getByText('Grant haste to artifact creature tokens I control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  const inspection = await inspect(page, 'Bitter Reunion');
  await expect(inspection.getByText('Requested recipient restriction: artifact creature tokens.')).toBeVisible();
  await expect(inspection.getByText(/Eligible recipients.*creature/i)).toBeVisible();
  const output = process.env.SUBJECT_SCREENSHOTS;
  if (output) {
    await mkdir(output, {recursive: true});
    await page.screenshot({path: join(output, 'artifact-creature-haste.jpg'), type: 'jpeg', quality: 86, fullPage: true});
  }
});

test('artifact tokens keep the counter recipient choice at 390 pixels', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  const editor = await openEditor(page, 'configure-counters');
  await editor.getByRole('combobox', {name: 'Component 1 counter type'}).selectOption('CHARGE');
  await editor.getByText('Narrow the recipient', {exact: true}).click();
  await editor.getByRole('combobox', {name: 'Component 1 artifact status'}).selectOption('NONARTIFACT');
  await editor.getByRole('combobox', {name: 'Component 1 token status'}).selectOption('TOKEN');
  await editor.getByRole('combobox', {name: 'Component 1 recipient type'}).selectOption('ARTIFACT');
  await expect(editor.getByRole('combobox', {name: 'Component 1 artifact status'})).toHaveCount(0);
  await expect(editor.getByText('Place charge counters on artifact tokens I control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  const inspection = await inspect(page, 'Doubling Season');
  await expect(inspection.getByText('Requested recipient restriction: artifact tokens.')).toBeVisible();
  await expect(inspection.getByText('Another operation must initiate the placement.')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  const output = process.env.SUBJECT_SCREENSHOTS;
  if (output) {
    await mkdir(output, {recursive: true});
    await page.screenshot({path: join(output, 'artifact-token-counters-narrow.jpg'), type: 'jpeg', quality: 86, fullPage: true});
  }
});
