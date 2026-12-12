import {expect, test} from '@playwright/test';
import {mkdir} from 'node:fs/promises';
import {join} from 'node:path';

test.skip(!process.env.EXPLORER_URL, 'Set EXPLORER_URL to a running Kotlin application.');
const capture = process.env.COMPOSITION_SCREENSHOTS;

test('composed Discover keeps two original inclusion reasons and unresolved pathways visible', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('button', {name: 'Add objective'}).click();
  await controls.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  await controls.getByRole('combobox', {name: 'Component 1 role'}).selectOption('REQUIRE');
  const submit = controls.getByRole('button', {name: 'Find composed matches'});
  await submit.click();
  await expect(controls.getByRole('alert')).toHaveText('Use Include for at least one component.');
  await controls.getByRole('combobox', {name: 'Component 1 role'}).selectOption('INCLUDE');
  await controls.getByRole('combobox', {name: 'Component 2 role'}).selectOption('INCLUDE');
  await controls.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('create-creature-tokens');
  const response = page.waitForResponse(r => r.url().endsWith('/api/v1/composition') && r.ok());
  await submit.focus();
  await page.keyboard.press('Enter');
  await expect(controls.getByRole('status')).toHaveText('Evaluating composition…');
  const summary = await (await response).json();
  // The retained stable reports confirmed 2,611 distinct cards. The same two
  // objectives confirm 2,839 across the full integrated Kenrith pool.
  expect(summary.report.counts.CONFIRMED).toBe(2839);
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible();
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  await filter.fill('Doomed Dissenter');
  const match = page.getByRole('button', {name: 'Doomed Dissenter', exact: true});
  await expect(match).toBeVisible();
  await match.focus();
  await page.keyboard.press('Enter');
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail).toBeFocused();
  await expect(detail.getByText('Inclusion reason', {exact: true})).toHaveCount(2);
  await expect(detail.getByRole('heading', {name: 'Include · Create creature tokens'})).toBeVisible();
  await expect(detail.getByRole('heading', {name: 'Include · My nontoken creatures die'})).toBeVisible();
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  await expect(detail.locator('pre').first()).toContainText('Doomed Dissenter|front|script.triggeredAbilities[0]');
  await detail.getByText('Original objective evidence', {exact: true}).first().click();
  if (capture) {
    await mkdir(capture, {recursive: true});
    await page.screenshot({path: join(capture, 'composed-desktop.jpg'), type: 'jpeg', quality: 86, fullPage: true});
  }
  await page.getByRole('button', {name: /Needs evidence/}).click();
  await filter.fill('Scute Swarm');
  await page.getByRole('button', {name: 'Scute Swarm', exact: true}).click();
  await expect(detail.getByText('An evaluated pathway has an unresolved objective decision.')).toBeVisible();
  await page.getByRole('button', {name: 'Single objective', exact: true}).click();
  await expect(page.getByRole('button', {name: 'Find cards', exact: true})).toBeVisible();
});

test('composed Discover supports attribute-only inclusion and basic-land scope at 390 pixels', async ({page}) => {
  await page.setViewportSize({width: 390, height: 850});
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  await controls.getByRole('combobox', {name: 'Commander', exact: true}).fill('Kenrith, the Returned King');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('create-creature-tokens');
  await controls.getByRole('button', {name: 'Add attribute'}).click();
  await controls.getByRole('combobox', {name: 'Component 2 role'}).selectOption('INCLUDE');
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  await expect(page.getByRole('heading', {name: 'Composed results'})).toBeVisible({timeout: 125_000});
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  await filter.fill('Walking Corpse');
  await page.getByRole('button', {name: 'Walking Corpse', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByText('Inclusion reason · Printed attribute', {exact: true})).toBeVisible();
  await expect(detail.getByText('Inclusion reason', {exact: true})).toHaveCount(1);
  await expect(detail.getByText('The objective emitted no relevant pathway for this card.')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (capture) {
    await mkdir(capture, {recursive: true});
    await detail.screenshot({path: join(capture, 'composed-narrow.jpg'), type: 'jpeg', quality: 88});
  }
  await page.getByRole('button', {name: /Outside scope/}).click();
  await filter.fill('Forest');
  await page.getByRole('button', {name: 'Forest', exact: true}).click();
  await expect(detail.getByText('Basic lands are outside composed Discover.')).toBeVisible();
});

test('objective-first composition preserves the expression when selecting, changing and clearing a commander', async ({page}) => {
  test.setTimeout(180_000);
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  const commander = controls.getByRole('combobox', {name: 'Commander', exact: true});
  await expect(commander).toHaveValue('');
  await controls.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('create-creature-tokens');
  await controls.getByRole('button', {name: 'Add attribute'}).click();
  await expect(controls.getByRole('combobox', {name: 'Component 2 role'})).toHaveValue('REQUIRE');
  const submit = controls.getByRole('button', {name: 'Find composed matches'});
  const summary = page.getByRole('region', {name: 'Completed composition'});
  async function evaluate(name: string | null) {
    const response = page.waitForResponse(r => r.url().endsWith('/api/v1/composition') && r.request().method() === 'POST');
    await submit.click();
    const result = await response;
    expect(result.ok()).toBe(true);
    const run = await result.json();
    expect(result.request().postDataJSON().commander).toBe(name);
    expect(run.report.request.commander).toBe(name);
    await expect(summary.getByText(name ?? /No commander selected/)).toBeVisible();
    return run.report;
  }
  const global = await evaluate(null);
  expect(global.allowedIdentity).toBeNull();
  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const dissenter = page.getByRole('button', {name: 'Doomed Dissenter', exact: true});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await filter.fill('Doomed Dissenter');
  await dissenter.click();
  await expect(detail.getByText('Deck eligibility unassessed.')).toBeVisible();
  await expect(detail.getByText(/Color identity black/)).toBeVisible();
  const screenshots = process.env.OBJECTIVE_FIRST_SCREENSHOTS;
  if (screenshots) {
    await mkdir(screenshots, {recursive: true});
    await page.screenshot({path: join(screenshots, 'objective-first-desktop.jpg'), type: 'jpeg', quality: 86, fullPage: true});
  }

  await commander.fill('Krenko, Mob Boss');
  await expect(controls.getByText('Find composed matches to apply the changed Commander selection.')).toBeVisible();
  expect((await evaluate('Krenko, Mob Boss')).request.terms).toEqual(global.request.terms);
  await page.getByRole('button', {name: /Outside scope/}).click();
  await filter.fill('Doomed Dissenter');
  await dissenter.click();
  await expect(detail.getByText('Outside the selected Commander’s color identity.', {exact: true})).toBeVisible();
  await commander.fill('Judith, the Scourge Diva');
  expect((await evaluate('Judith, the Scourge Diva')).request.terms).toEqual(global.request.terms);
  await filter.fill('Doomed Dissenter');
  await dissenter.click();
  await expect(detail.getByText('Inclusion reason', {exact: true})).toBeVisible();
  await page.setViewportSize({width: 390, height: 850});
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (screenshots) {
    await page.screenshot({path: join(screenshots, 'selected-commander-narrow.jpg'), type: 'jpeg', quality: 86, fullPage: true});
  }
  await controls.getByRole('button', {name: 'Clear commander'}).click();
  const cleared = await evaluate(null);
  expect(cleared).toEqual(global);
});

test('commander candidates keep own evidence, compatible pools and the completed expression separate', async ({page}) => {
  test.setTimeout(240_000);
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const controls = page.getByRole('region', {name: 'Composed discovery controls'});
  const objective = controls.getByRole('combobox', {name: 'Component 1 objective'});
  await objective.selectOption('create-creature-tokens');
  await controls.getByRole('button', {name: 'Add attribute'}).click();
  const globalResponse = page.waitForResponse(r => r.url().endsWith('/api/v1/composition') && r.ok(), {timeout: 125_000});
  await controls.getByRole('button', {name: 'Find composed matches'}).click();
  const global = await (await globalResponse).json();
  await page.getByRole('button', {name: 'Commander candidates', exact: true}).click();
  const list = page.getByRole('region', {name: 'Commander candidates'});
  const name = list.getByRole('textbox', {name: 'Filter by commander name'});
  const show = list.getByRole('combobox', {name: 'Show'});
  await expect(list.getByRole('button', {name: 'Next commanders'})).toBeEnabled({timeout: 20_000});
  await name.fill('Kenrith, the Returned King');
  await expect(list.getByRole('button', {name: 'Kenrith, the Returned King', exact: true})).toBeVisible();
  await show.selectOption('focused');
  await expect(list.getByText('No commanders in this view.')).toBeVisible();
  await name.fill('Krenko, Mob Boss');
  const pick = list.getByRole('button', {name: 'Krenko, Mob Boss', exact: true});
  await expect(pick).toContainText('Confirmed own focused contribution');
  await pick.focus();
  await page.keyboard.press('Enter');
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail).toBeFocused();
  await expect(detail.getByText('Inclusion reason', {exact: true})).toBeVisible();
  await expect(detail.getByText('Requirement met', {exact: true})).toBeVisible();
  await expect(detail.getByText(/Counts include the commander’s own card/)).toBeVisible();
  const apply = detail.getByRole('button', {name: 'Select Krenko, Mob Boss as commander'});
  await controls.getByRole('combobox', {name: 'Component 2 role'}).selectOption('INCLUDE');
  await expect(apply).toBeDisabled();
  await controls.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  await expect(apply).toBeEnabled();
  const shots = process.env.COMMANDER_CANDIDATE_SCREENSHOTS;
  if (shots) {
    const picture = detail.locator('figure.picture');
    await picture.scrollIntoViewIfNeeded();
    await expect.poll(() => picture.evaluate(figure => {
      const image = figure.querySelector('img');
      return image ? image.complete && image.naturalWidth > 0
        : !!figure.querySelector('.image-fallback') && !figure.textContent?.includes('Checking image');
    }), {timeout: 25_000}).toBe(true);
    await mkdir(shots, {recursive: true});
    await page.screenshot({path: join(shots, 'commander-candidates-desktop.jpg'), quality: 86, fullPage: true});
    await page.setViewportSize({width: 390, height: 850});
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    await page.screenshot({path: join(shots, 'commander-candidates-narrow.jpg'), quality: 86, fullPage: true});
  }
  const selected = page.waitForResponse(r => r.url().endsWith('/select') && r.ok(), {timeout: 125_000});
  await apply.click();
  const scoped = await (await selected).json();
  expect(scoped.report.request).toEqual({...global.report.request, commander: 'Krenko, Mob Boss'});
  const returned = page.waitForResponse(r => r.url().endsWith('/api/v1/composition') && r.ok(), {timeout: 125_000});
  await page.getByRole('button', {name: 'Explore without a commander'}).click();
  expect((await (await returned).json()).report).toEqual(global.report);
});

test('mana composition shows gross colorless output and activation cost on the same pathway', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-mana');
  await editor.getByRole('combobox', {name: 'Component 1 mana type'}).selectOption('COLORLESS');
  await editor.getByRole('combobox', {name: 'Component 1 minimum amount'}).selectOption('2');
  await editor.getByRole('button', {name: 'Add attribute'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 attribute'}).selectOption('ARTIFACT');
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  const run = page.getByRole('region', {name: 'Completed composition'});
  await expect(run.getByText('Include Add at least 2 colorless mana to my mana pool')).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Sol Ring');
  await page.getByRole('button', {name: 'Sol Ring', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByText('Activated ability · Add 2 mana to your mana pool · MATCH')).toBeVisible();
  await expect(detail.getByText('Output type: colorless.')).toBeVisible();
  await expect(detail.getByText(/^Tap this source/)).toBeVisible();
  await expect(detail.getByText('Requirement met', {exact: true})).toBeVisible();
  const directory = process.env.MANA_OBJECTIVE_SCREENSHOTS;
  if (directory) {
    await mkdir(directory, {recursive: true});
    await page.screenshot({path: join(directory, 'mana-objective-desktop.jpg'), quality: 87, fullPage: true});
    await page.setViewportSize({width: 390, height: 850});
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    await page.screenshot({path: join(directory, 'mana-objective-narrow.jpg'), quality: 87, fullPage: true});
  }
  await page.getByRole('button', {name: 'Commander candidates', exact: true}).click();
  await expect(page.getByRole('button', {name: 'Next commanders'})).toBeEnabled({timeout: 20_000});
  await page.getByRole('textbox', {name: 'Filter by commander name'}).fill('Krenko, Mob Boss');
  await expect(page.getByRole('button', {name: 'Krenko, Mob Boss', exact: true})).toContainText('confirmed compatible cards');
});

test('draw and life gain show separate native operations on desktop and narrow layouts', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-draw');
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('configure-life-gain');
  await editor.getByRole('combobox', {name: 'Component 2 role'}).selectOption('REQUIRE');
  await editor.getByRole('combobox', {name: 'Component 2 minimum life gained'}).selectOption('3');
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  const run = page.getByRole('region', {name: 'Completed composition'});
  await expect(run.getByText('Require Gain at least 3 life')).toBeVisible({timeout: 125_000});
  await page.getByRole('textbox', {name: 'Filter by card name'}).fill('Revitalize');
  await page.getByRole('button', {name: 'Revitalize', exact: true}).click();
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await expect(detail.getByText('Draw 1 card · MATCH')).toBeVisible();
  await expect(detail.getByText('Gain 3 life · MATCH')).toBeVisible();
  await expect(detail.getByText('Recipient: you.').first()).toBeVisible();
  const directory = process.env.PLAYER_EVENT_SCREENSHOTS;
  if (directory) {
    await mkdir(directory, {recursive: true});
    await page.screenshot({path: join(directory, 'draw-life-desktop.jpg'), quality: 87, fullPage: true});
    await page.setViewportSize({width: 390, height: 850});
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
    await page.screenshot({path: join(directory, 'draw-life-narrow.jpg'), quality: 87, fullPage: true});
  }
  await page.getByRole('button', {name: 'Commander candidates', exact: true}).click();
  await expect(page.getByRole('button', {name: 'Next commanders'})).toBeEnabled({timeout: 20_000});
  await page.getByRole('textbox', {name: 'Filter by commander name'}).fill('Kenrith, the Returned King');
  await expect(page.getByRole('button', {name: 'Kenrith, the Returned King', exact: true})).toContainText('confirmed compatible cards');
});

test('opponent damage and explicit loss show separate native pathways on desktop and narrow layouts', async ({page}) => {
  await page.goto('/');
  await page.getByRole('button', {name: 'Compose objectives'}).click();
  const editor = page.getByRole('region', {name: 'Composed discovery controls'});
  await editor.getByRole('combobox', {name: 'Component 1 objective'}).selectOption('configure-damage');
  await editor.getByRole('combobox', {name: 'Component 1 minimum damage'}).selectOption('3');
  await editor.getByRole('button', {name: 'Add objective'}).click();
  await editor.getByRole('combobox', {name: 'Component 2 objective'}).selectOption('configure-life-loss');
  await editor.getByRole('button', {name: 'Find composed matches'}).click();
  const run = page.getByRole('region', {name: 'Completed composition'});
  await expect(run.getByText('Include Deal at least 3 noncombat damage to an opponent')).toBeVisible({timeout: 125_000});

  const filter = page.getByRole('textbox', {name: 'Filter by card name'});
  const detail = page.getByRole('region', {name: 'Composed result inspection'});
  await filter.fill('Lightning Bolt');
  await page.getByRole('button', {name: 'Lightning Bolt', exact: true}).click();
  await expect(detail.getByText('Deal 3 noncombat damage · MATCH')).toBeVisible();
  await expect(detail.getByText('Damage source: the resolving spell.')).toBeVisible();
  await expect(detail.getByText('Choose a legal opposing player on announcement and retain that legal target at resolution.')).toBeVisible();

  const directory = process.env.OPPONENT_EVENT_SCREENSHOTS;
  if (directory) {
    await mkdir(directory, {recursive: true});
    await page.screenshot({path: join(directory, 'opponent-events-desktop.jpg'), quality: 87, fullPage: true});
  }
  await page.setViewportSize({width: 390, height: 850});
  await filter.fill('Blood Artist');
  await page.getByRole('button', {name: 'Blood Artist', exact: true}).click();
  await expect(detail.getByText('Lose 1 life · MATCH')).toBeVisible();
  await expect(detail.getByText('Recipient: the targeted player.')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
  if (directory) await page.screenshot({path: join(directory, 'opponent-events-narrow.jpg'), quality: 87, fullPage: true});

  await page.getByRole('button', {name: 'Commander candidates', exact: true}).click();
  await expect(page.getByRole('button', {name: 'Next commanders'})).toBeEnabled({timeout: 20_000});
  await page.getByRole('textbox', {name: 'Filter by commander name'}).fill('Kenrith, the Returned King');
  await expect(page.getByRole('button', {name: 'Kenrith, the Returned King', exact: true})).toContainText('confirmed compatible cards');
});
