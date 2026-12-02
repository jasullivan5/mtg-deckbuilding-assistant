import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('configured death responses explain an original-card return with native provenance', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Luminous Broodmoth');
  await page.getByRole('button', {name: 'Luminous Broodmoth', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByRole('heading', {name: 'Luminous Broodmoth'})).toBeVisible();
  await expect(detail.getByText(/that original card from the graveyard to the battlefield under its owner's control/i)).toBeVisible();
  await expect(detail.getByText(/successful zone change creates a distinct game object/i)).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).click();
  await expect(detail.locator('pre')).toContainText('script.triggeredAbilities[0].effect');
  await expect(detail.locator('pre')).toContainText('EVENT_ARRIVAL');
  await detail.getByText('Original objective evidence', {exact: true}).click();
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'luminous-broodmoth-response.jpg'), type: 'jpeg', quality: 86});
  }
});
