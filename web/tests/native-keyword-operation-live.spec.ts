import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');

test('Boromir shows the separate group keyword change on its sacrifice ability', async ({page}) => {
  await page.goto('/');
  await page.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await page.getByRole('button', {name: /^Find cards/}).click();
  const results = page.getByRole('region', {name: 'Discovery results', exact: true});
  await expect(results).toBeVisible({timeout: 125_000});
  await page.getByLabel('Card name').fill('Boromir, Warden of the Tower');
  await results.getByRole('button', {name: 'Boromir, Warden of the Tower', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Result inspection'});
  const technical = detail.locator('summary').getByText('Technical investigation', {exact: true});
  await technical.click();
  await expect(detail.getByText(/Grant indestructible to each eligible permanent at resolution.*until end of turn/i, {exact: false}).first()).toBeVisible();
  await expect(detail).toContainText(/Sacrifice Boromir:/i);
  const screenshots = process.env.OUTCOME_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await detail.screenshot({path: join(screenshots, 'boromir-keyword-operations.jpg'), type: 'jpeg', quality: 86});
  }
});

