import {expect, test} from '@playwright/test';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('Reanimate exposes the exact numeric capture and later read in existing card evidence', async ({page}) => {
  await page.goto('/');
  await page.getByRole('combobox', {name: 'Objective', exact: true}).selectOption('reanimate-own-creatures');
  await page.getByRole('button', {name: 'Find cards', exact: true}).click();
  await page.getByRole('textbox', {name: 'Card name'}).fill('Reanimate');
  const inspector = page.getByRole('region', {name: 'Result inspection'});
  await expect(inspector.getByRole('heading', {name: 'Reanimate', exact: true})).toBeVisible();
  await inspector.getByText('Technical investigation', {exact: true}).click();
  await inspector.getByText('Whole authored ability and related checks', {exact: true}).click();
  const record = inspector.locator('pre');
  await expect(record).toContainText('STORE_NUMBER_EXECUTION');
  await expect(record).toContainText('STORED_NUMBER_READ_AT_CONSUMER');
  await expect(record).toContainText('MANA_VALUE');
  await expect(record).toContainText('CHOSEN_TARGET');
});
