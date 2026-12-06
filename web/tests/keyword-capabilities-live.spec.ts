import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('keyword and characteristic contributions keep separate reasons', async ({page}) => {
  await page.setViewportSize({width: 1370, height: 940});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-keywords');
  const capabilities = editor.getByRole('combobox', {name: 'Component 1 capability'});
  await expect(capabilities.getByRole('option')).toHaveCount(35);
  await expect(capabilities.getByRole('option', {name: 'Ward', exact: true})).toHaveCount(0);
  await expect(editor.getByText('Grant flying to creatures I control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('configure-characteristics');
  await editor.getByRole('button', {name: 'Find composed matches'}).focus();
  await page.keyboard.press('Enter');
  await expect(editor.getByRole('status')).toHaveText('Evaluating composition…');
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  async function inspect(name: string) {
    await page.getByRole('textbox', {name: 'Filter by card name'}).fill(name);
    await page.getByRole('button', {name, exact: true}).click();
    await expect(detail.getByRole('heading', {name, exact: true})).toBeVisible();
  }
  await inspect('Mighty Leap');
  await expect(detail.getByText(/Can grant flying.*until end of turn/)).toBeVisible();
  await expect(detail.getByText(/can receive \+2\/\+2 until end of turn/)).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await expect(detail.locator('pre').first()).toContainText('keywords:FLYING:GRANT:CONTROLLED:ANY');
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await inspect('Levitation');
  await expect(detail.getByText(/Can grant flying.*static ability is active/)).toBeVisible();
  const screenshots = process.env.KEYWORD_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'configured-keyword-composition.jpg'), type: 'jpeg', quality: 85, fullPage: true});
  }
});

test('opposing hexproof removal explains possession and duration at 390 pixels', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Krenko, Mob Boss');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-keywords');
  await editor.getByRole('combobox', {name: 'Component 1 capability'}).selectOption('HEXPROOF');
  await editor.getByRole('combobox', {name: 'Component 1 modification'}).selectOption('REMOVE');
  await editor.getByRole('combobox', {name: 'Component 1 affected creatures'}).selectOption('OPPOSING');
  await editor.getByRole('combobox', {name: 'Component 1 duration'}).selectOption('END_OF_TURN');
  await expect(editor.getByText('Remove hexproof from opposing creatures · Until end of turn.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Shadowspear');
  await page.getByRole('button', {name: 'Shadowspear', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  const removal = detail.locator('details').filter({
    has: page.locator('summary').filter({hasText: /Can remove hexproof.*until end of turn/}),
  });
  await expect(removal.getByText(/needs to have hexproof/)).toBeVisible();
  await expect(removal.getByText(/Eligible recipients.*opponent/)).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  const screenshots = process.env.KEYWORD_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'configured-keyword-removal-narrow.jpg'), type: 'jpeg', quality: 85});
  }
});
