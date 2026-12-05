import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('Dragonfly Swarm keeps the graveyard prerequisite separate from both the death and the draw', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Dragonfly Swarm');
  await page.getByRole('button', {name: 'Dragonfly Swarm', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByRole('heading', {name: 'Dragonfly Swarm'})).toBeVisible();
  const prerequisite = detail.getByText(/must be in your graveyard when the creature dies and again when the ability resolves/i);
  const summary = detail.locator('summary').filter({hasText: /draw/i});
  await expect(summary).toBeVisible();
  if (!await summary.evaluate(element => (element.parentElement as HTMLDetailsElement).open)) await summary.click();
  await expect(prerequisite).toBeVisible();
  await expect(detail.getByText(/intervening condition.*not fully interpreted/i)).toHaveCount(0);
  await expect(detail.getByText('Trigger/branch/receiver context is not fully interpreted')).toHaveCount(0);
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'dragonfly-population-prerequisite.jpg'), type: 'jpeg', quality: 86});
  }
});
