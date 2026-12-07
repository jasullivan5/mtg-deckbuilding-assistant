import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('characteristic composition explains restricted and counter-based increases', async ({page}) => {
  await page.setViewportSize({width: 1420, height: 1000});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-characteristics');
  await expect(editor.getByText('Increase the power of creatures I control.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('configure-counters');
  await editor.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  const submit = editor.getByRole('button', {name: 'Find composed matches'});
  await submit.focus();
  await page.keyboard.press('Enter');
  await expect(editor.getByRole('status')).toHaveText('Evaluating composition…');
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  async function inspect(name: string) {
    await page.getByRole('textbox', {name: 'Filter by card name'}).fill(name);
    await page.getByRole('button', {name, exact: true}).click();
    await expect(detail.getByRole('heading', {name, exact: true})).toBeVisible();
  }
  await inspect('Hardened Scales');
  await expect(detail.getByText(/A separate qualifying placement must occur/)).toBeVisible();
  await expect(detail.getByRole('heading', {name: 'Require · Place +1/+1 counters on creatures I control'})).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await expect(detail.locator('pre').first()).toContainText('characteristics:POWER:INCREASE:CONTROLLED:ANY');
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await inspect('Steel Overseer');
  await expect(detail.getByText(/Eligible recipients.*artifact/i)).toBeVisible();
  await expect(detail.getByText(/start of battlefield iteration: artifact creature/i).first()).toBeVisible();
  const screenshots = process.env.CHARACTERISTIC_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'characteristics-composition.jpg'), type: 'jpeg', quality: 85, fullPage: true});
  }
});

test('ongoing restricted bonuses remain visible in the narrow editor', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Commander', exact: true}).fill('Krenko, Mob Boss');
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-characteristics');
  await editor.getByRole('combobox', {name: 'Component 1 duration'}).selectOption('ONGOING');
  await expect(editor.getByText('Increase the power of creatures I control · Ongoing.', {exact: true})).toBeVisible();
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Goblin Chieftain');
  await page.getByRole('button', {name: 'Goblin Chieftain', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByText(/Eligible recipients.*Goblin/i)).toBeVisible();
  await expect(detail.getByText('The source is excluded.')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  const screenshots = process.env.CHARACTERISTIC_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'characteristics-ongoing-narrow.jpg'), type: 'jpeg', quality: 85});
  }
});
