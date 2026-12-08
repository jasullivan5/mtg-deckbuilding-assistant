import {test,expect} from '@playwright/test';
import {mkdir,writeFile} from 'node:fs/promises';
test.skip(!process.env.EXPLORER_URL,'Requires real Kotlin Explorer with retained evidence resources.');

test('Verification separates reference cards partial scopes dated observations and adversarial method failures',async({page})=>{
  test.setTimeout(300_000);
  await page.goto('/#progress');
  const panel=page.locator('#verification-coverage');
  await expect(panel.getByText('Representation is broader than verification',{exact:true})).toBeVisible();
  await expect(panel.locator('progress')).toHaveCount(5,{timeout:220_000});
  await expect(page.getByRole('status')).toHaveCount(0);
  const response=await page.request.get('/api/v1/progress/verification');expect(response.ok()).toBe(true);
  const data=await response.json();
  const baselineResponse=await page.request.get('/api/v1/progress/verification-baseline');expect(baselineResponse.ok()).toBe(true);
  const baseline=await baselineResponse.json();
  expect(baseline.populationSha256).toBe(data.populationSha256);
  expect(baseline.counts.source_review_current_cards).toBe(9); // Immutable PR40 evidence depth is preserved.
  const costBaseline=await (await page.request.get('/api/v1/progress/verification-cost-baseline')).json();
  expect(costBaseline.counts.execution_observations_current).toBe(39); // Immutable Increment 4 baseline; fresh boundary observations are additive.
  expect(data.counts.commander_legal_physical_cards).toBe(32109);
  expect(baseline.counts.definition_available_cards).toBe(16927); // Frozen reference native availability is not rewritten.
  expect(data.counts.definition_available_cards).toBe(23717); // Current association on the same pinned source population.
  expect(data.counts.source_review_current_cards).toBe(14);
  expect(data.evidence).toContainEqual(expect.objectContaining({freshness:'CURRENT',record:expect.objectContaining({
    card:'Qasali Pridemage',kind:'SOURCE_REVIEW',reference:'src/test/resources/fidelity/sacrifice-challenge/requirements.json'
  })}));
  const sameEngine=data.engine===costBaseline.engine;
  expect(data.counts.execution_current_cards).toBe(sameEngine?13:0);
  expect(data.counts.execution_observations_current).toBe(sameEngine?53:0);
  expect(data.qualification.QUALIFIED).toBe(0);
  expect(data.completeness).toBe('NOT_ESTABLISHED_AT_CATALOG_SCALE');
  expect(data.challenge.executionState).toBe(sameEngine?'RECORDED_CURRENT_BINDINGS':'STALE');
  expect(data.challenge.adversarialExecution).toHaveLength(1);
  expect(data.challenge.adversarialExecution[0].state).toBe('DIFFERS');
  expect(data.evidence.some((e:{record:{id:string}})=>e.record.id.includes('mutant:'))).toBe(false);
  expect(data.evidence.filter((e:{record:{kind:string}})=>e.record.kind==='EXECUTION')).toHaveLength(54);
  if(!sameEngine) {
    const stale=data.evidence.filter((e:{freshness:string;record:{kind:string;historical:boolean}})=>e.record.kind==='EXECUTION'&&!e.record.historical);
    expect(stale).toHaveLength(53);
    expect(stale.every((e:{freshness:string})=>e.freshness==='STALE')).toBe(true);
  }
  await expect(panel).toContainText('Whole-card verification: Not established at catalog scale');
  const inspection=panel.getByText('Inspect physical cards, source scopes and execution records',{exact:true});
  await inspection.focus();await page.keyboard.press('Enter');
  await expect(panel.getByLabel('Verification card name')).toBeVisible();
  await panel.getByLabel('Evidence freshness').selectOption('HISTORICAL');
  await expect(panel.locator('summary').filter({hasText:'Spark Elemental · execution · HISTORICAL · FAIL'})).toHaveCount(1);
  await panel.locator('summary').filter({hasText:'Spark Elemental · execution · HISTORICAL · FAIL'}).click();
  await expect(panel).toContainText('Generation 100 was incorrectly sacrificed');
  await panel.getByLabel('Evidence freshness').selectOption('CURRENT');
  await panel.getByLabel('Verification card name').fill('Hapless Researcher');
  await panel.locator('summary').filter({hasText:'Hapless Researcher · source review · CURRENT'}).first().click();
  await expect(panel).toContainText('all other card behaviors outside review');
  await expect(panel).toContainText('OBJECT_GENERATION_IN_EXECUTION'.replaceAll('_',' ').toLowerCase());
  await mkdir('../generated/verification-coverage/screenshots',{recursive:true});
  await panel.locator('summary').filter({hasText:'Hapless Researcher · source review · CURRENT'}).first().locator('..').screenshot({path:'../generated/verification-coverage/screenshots/desktop-partial-card.png'});
  await inspection.click();
  const challenge=panel.getByText('Challenge findings: what the sacrifice method detects and misses',{exact:true});await challenge.click();
  await expect(panel.locator('#verification-challenge')).toContainText('2 missed adversarial defects');
  await expect(panel.locator('#verification-challenge')).toContainText('DIFFERS');
  await panel.locator('#verification-challenge summary').filter({hasText:'Remove required {1}{G} mana payment'}).click();
  await expect(panel.locator('#verification-challenge')).toContainText('no full-cost requirement');
  await panel.locator('#verification-challenge summary').filter({hasText:'Remove required {1}{G} mana payment'}).click();
  await panel.locator('#verification-challenge').screenshot({path:'../generated/verification-coverage/screenshots/desktop-challenge.png'});
  await challenge.click();
  await mkdir('../generated/verification-coverage/screenshots',{recursive:true});
  await writeFile('../generated/verification-coverage/browser-measurements.json',JSON.stringify({application:data.applicationRevision,engine:data.engine,snapshot:data.snapshot,populationSha256:data.populationSha256,counts:data.counts,qualification:data.qualification,challenge:data.challenge.counts,adverseExecution:data.challenge.adversarialExecution},null,2));
  for(const width of [1440,390]){
    await page.setViewportSize({width,height:width===390?844:1000});
    expect(await page.evaluate(()=>document.documentElement.scrollWidth)).toBe(width);
    await panel.screenshot({path:`../generated/verification-coverage/screenshots/${width}-verification.png`});
    await panel.evaluate(el=>el.scrollIntoView({block:'start'}));
    await page.screenshot({path:`../generated/verification-coverage/screenshots/${width}-trust-viewport.png`});
    await page.evaluate(()=>window.scrollTo(0,0));await page.screenshot({path:`../generated/verification-coverage/screenshots/${width}-overview.png`});
    await page.getByRole('button',{name:'Discover',exact:true}).click();await expect(page.getByRole('button',{name:'Find cards',exact:true})).toBeVisible();
    await page.getByRole('button',{name:'Progress',exact:true}).click();await expect(panel.locator('progress')).toHaveCount(5,{timeout:120_000});
  }
});
