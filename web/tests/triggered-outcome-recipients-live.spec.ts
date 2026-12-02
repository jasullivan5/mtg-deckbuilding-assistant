import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('configured responses explain source counters and the player damage alternative', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Judith, the Scourge Diva');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  async function inspect(name: string) {
    await page.getByRole('textbox', {name: 'Filter by card name'}).fill(name);
    await page.getByRole('button', {name, exact: true}).click();
    await expect(detail.getByRole('heading', {name, exact: true})).toBeVisible();
  }
  await inspect('Black Market');
  await expect(detail.getByText(/put 1 charge counter/i)).toBeVisible();
  await expect(detail.getByText(/original source must still be the same battlefield object/)).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).click();
  await expect(detail.locator('pre')).toContainText('script.triggeredAbilities[0].effect');
  await expect(detail.locator('pre')).toContainText('PLACE_COUNTERS');
  await detail.getByText('Original objective evidence', {exact: true}).click();
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'black-market-response.jpg'), type: 'jpeg', quality: 88});
  }
  await page.setViewportSize({width: 390, height: 850});
  await inspect('Fear of Lost Teeth');
  await expect(detail.getByText(/choose a legal player at announcement/i)).toBeVisible();
  await expect(detail.locator('summary').filter({hasText: /you gain 1 life/i})).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (screenshots) await detail.screenshot({path: join(screenshots, 'fear-of-lost-teeth-narrow.jpg'), type: 'jpeg', quality: 87});
});
