import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('Fireblade Charger explains the quantity checkpoint and keeps positive potential unresolved', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('button', {name: /Needs evidence/}).click();
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Fireblade Charger');
  await page.getByRole('button', {name: 'Fireblade Charger', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByRole('heading', {name: 'Fireblade Charger'})).toBeVisible();
  const boundPower = detail.getByText(/the source creature's power as it last existed on the battlefield/i);
  if (!(await boundPower.isVisible())) await detail.locator('summary').filter({hasText: /deals.*damage/i}).click();
  await expect(boundPower).toBeVisible();
  await expect(detail.getByText(/a positive amount depends on the creature's characteristics/i)).toBeVisible();
  const evidence = detail.getByText('Original objective evidence', {exact: true});
  await evidence.click();
  await expect(detail.locator('pre')).toContainText('DEPARTING_BATTLEFIELD_OBJECT');
  await evidence.click();
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'fireblade-charger-quantity.jpg'), type: 'jpeg', quality: 86});
  }
});
