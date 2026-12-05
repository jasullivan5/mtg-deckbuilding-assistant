import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('Cordial Vampire explains per-member counters and resolution-time membership', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Cordial Vampire');
  await page.getByRole('button', {name: 'Cordial Vampire', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  const summary = detail.locator('summary').filter({hasText: /each eligible member at resolution/i});
  await expect(summary).toContainText(/1 .*counter.*Vampire permanent you control/i);
  if (!await summary.evaluate(element => (element.parentElement as HTMLDetailsElement).open)) await summary.click();
  await expect(detail.getByText(/projected battlefield when the instruction starts/i)).toBeVisible();
  await expect(detail.getByText(/affected object or its resolution checkpoint is unresolved/i)).toHaveCount(0);
  await expect(detail.getByText(/other instructions in this ability remain partial/i)).toHaveCount(0);
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'cordial-vampire-group-recipients.jpg'), type: 'jpeg', quality: 86});
  }
});
