import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('configured death response shows the collection bound and the exact native input', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-deaths');
  await controls.getByRole('checkbox', {name: 'Causes qualifying creatures to die'}).uncheck();
  await controls.getByRole('checkbox', {name: 'Supplies or replenishes qualifying creatures'}).uncheck();
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Unlucky Witness');
  await page.getByRole('button', {name: 'Unlucky Witness', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByRole('heading', {name: 'Unlucky Witness'})).toBeVisible();
  const collection = detail.locator('summary').filter({hasText: /up to 2 members of the collection, if present, from the library to exile/i});
  await expect(collection).toBeVisible();
  await expect(detail.getByText(/a replacement or entry restriction may change or prevent arrival/i)).toBeVisible();
  const evidence = detail.getByText('Original objective evidence', {exact: true});
  await evidence.click();
  await expect(detail.locator('pre')).toContainText('inputStageId');
  await expect(detail.locator('pre')).toContainText('RESOLUTION_COLLECTION');
  await evidence.click();
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'unlucky-witness-bounded-collection.jpg'), type: 'jpeg', quality: 86});
  }
});
