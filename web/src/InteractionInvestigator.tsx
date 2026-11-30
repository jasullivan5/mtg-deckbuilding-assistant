import {useState} from 'react';
import {api} from './api';

type Verdict = 'MATCH' | 'NO_MATCH' | 'UNKNOWN';
type Conditions = {
  responderController: 'SAME' | 'OPPONENT';
  subject: 'ANY' | 'PRODUCER' | 'RESPONDER' | 'OTHER';
  token: 'ANY' | 'TOKEN' | 'NONTOKEN';
  owner: 'ANY' | 'PAYER' | 'OPPONENT';
};
type Action = {id: string; face: string; path: string; paymentPath: string; description: string; effect: string; targets: string[]; requirements: string[]};
type Producer = {card: string; actions: Action[]};
type Count = {cards: number; declarations: number};
type Recording = {
  scenario: string; application: string; engine: string; evidenceUrl: string; conditions: Conditions;
  producerPath: string; responderPath: string; resolution: Verdict | null; outcomes: string[];
};
type Path = {
  actionId: string; face: string; path: string; verdict: Verdict; event: string; binding: string; zones: string[];
  reasons: string[]; targets: string[]; witnesses: Conditions[]; requirements: string[];
  outcomes: {id: string; path: string; explanation: string; verdict: Verdict; requirements: string[]; unresolved: string[]}[];
  recordings: Recording[];
};
type Result = {
  application: string; engine: string; producer: string; action: Action; conditions: Conditions;
  category: Verdict; name: string; physicalCards: number; evaluated: Count; counts: Record<Verdict, Count>;
  cardsWithRecordings: number; matchingFilter: number; page: number; pageSize: number;
  results: {card: string; source: string; paths: Path[]}[]; elapsedMs: number; indexBuilt: boolean;
};

const defaults: Conditions = {responderController: 'SAME', subject: 'ANY', token: 'ANY', owner: 'ANY'};
const choices = {
  responderController: {SAME: 'Same player as the producer', OPPONENT: 'Opposing player'},
  subject: {ANY: 'Any eligible creature', PRODUCER: 'Producer itself', RESPONDER: 'Responder itself', OTHER: 'Another creature'},
  token: {ANY: 'Either', TOKEN: 'Token creature', NONTOKEN: 'Nontoken creature'},
  owner: {ANY: 'Either', PAYER: 'Sacrifice player', OPPONENT: 'Opposing player'},
} as const;
const categories = {
  MATCH: 'Potential interactions',
  NO_MATCH: 'Known incompatibilities',
  UNKNOWN: 'Needs interpretation',
} as const;
const badges = {MATCH: 'Compatible if conditions hold', NO_MATCH: 'Incompatible under these conditions', UNKNOWN: 'Unresolved'};

function describe(c: Conditions) {
  return [choices.responderController[c.responderController], choices.subject[c.subject], choices.token[c.token],
    c.owner === 'ANY' ? 'either owner' : `owned by the ${choices.owner[c.owner].toLowerCase()}`].join(' · ');
}

function PathDetails({path, result, source}: {path: Path; result: Result; source: string}) {
  return <details className="interaction-path">
    <summary><span className={`interaction-verdict ${path.verdict.toLowerCase()}`}>{badges[path.verdict]}</span>
      <span>{path.event}</span></summary>
    <ul>{path.reasons.map(reason => <li key={reason}>{reason}</li>)}</ul>
    {path.verdict !== 'NO_MATCH' && path.outcomes.length > 0 && <div>
      <h4>Possible outcomes on resolution</h4>
      <ul>{path.outcomes.map(o => <li key={o.id}>{o.explanation}{o.verdict === 'UNKNOWN' && ' · Outcome needs interpretation'}</li>)}</ul>
    </div>}
    {path.verdict !== 'NO_MATCH' && path.outcomes.length === 0 && <p className="hint">The resulting operation needs interpretation.</p>}
    {path.targets.length > 0 && <p><strong>Targets chosen when the trigger is placed:</strong> {path.targets.join(', ')}.</p>}
    <details>
      <summary>Prerequisites and qualifying assignments</summary>
      <ul>{path.requirements.map(requirement => <li key={requirement}>{requirement}</li>)}</ul>
      {path.witnesses.length > 0 && <ul>{path.witnesses.map(witness => <li key={describe(witness)}>{describe(witness)}</li>)}</ul>}
      {path.outcomes.flatMap(o => o.unresolved).length > 0 &&
        <ul>{[...new Set(path.outcomes.flatMap(o => o.unresolved))].map(reason => <li key={reason}>{reason}</li>)}</ul>}
    </details>
    {path.recordings.length > 0 && <details className="interaction-recording">
      <summary>Recorded native examples ({path.recordings.length})</summary>
      <p className="hint">These historical scenarios match a qualifying assignment for this search.</p>
      <ul>{path.recordings.map((recording, i) => <li key={`${recording.scenario}-${i}`}>
        <strong>{recording.scenario}</strong><br/>{describe(recording.conditions)}<br/>
        Sacrifice and graveyard arrival observed. The responding trigger was placed on the stack.
        {recording.resolution === 'MATCH' ? ' It resolved.' : recording.resolution === 'NO_MATCH' ? ' It did not resolve successfully.' : ''}
        {recording.outcomes.length > 0 && <> {recording.outcomes.join(' ')}</>}
        <details><summary>Recorded revisions and paths</summary>
          <p>Application <code>{recording.application}</code><br/>Engine <code>{recording.engine}</code><br/>
            Payment <code>{recording.producerPath}</code><br/>Trigger <code>{recording.responderPath}</code></p>
          <a href={recording.evidenceUrl}>Original native receipt</a>
        </details>
      </li>)}</ul>
    </details>}
    <details><summary>Technical provenance</summary>
      <p>Producer <code>{result.action.id}</code><br/>Payment <code>{result.action.paymentPath}</code><br/>
        Responder <code>{path.actionId}</code><br/>Face <code>{path.face}</code> · Binding <code>{path.binding}</code> · Active in {path.zones.join(', ') || 'unresolved zones'}<br/>
        Application <code>{result.application}</code><br/>Engine <code>{result.engine}</code></p>
      {path.outcomes.length > 0 && <ul>{path.outcomes.map(o => <li key={o.id}><code>{o.path}</code>
        {o.requirements.length > 0 && <ul>{[...new Set(o.requirements)].map(requirement => <li key={requirement}>{requirement}</li>)}</ul>}</li>)}</ul>}
      <a href={source}>Native definition provenance</a>
    </details>
  </details>;
}

export default function InteractionInvestigator() {
  const [name, setName] = useState('');
  const [producer, setProducer] = useState<Producer>();
  const [actionId, setActionId] = useState('');
  const [conditions, setConditions] = useState(defaults);
  const [result, setResult] = useState<Result>();
  const [filter, setFilter] = useState('');
  const [busy, setBusy] = useState('');
  const [error, setError] = useState('');
  const action = producer?.actions.find(a => a.id === actionId);

  async function loadProducer() {
    setError(''); setBusy('Reading sacrifice abilities…'); setResult(undefined); setProducer(undefined); setFilter('');
    try {
      const next = await api<Producer>('interactions/producer', {producer: name.trim()});
      setProducer(next); setName(next.card); setActionId(next.actions[0]?.id ?? '');
    } catch (e) { setError(String(e instanceof Error ? e.message : e)); }
    finally { setBusy(''); }
  }

  async function search(category: Verdict = 'MATCH', page = 0, filterName = filter) {
    if (!producer || !action) return;
    setError(''); setBusy('Searching death responders…');
    try {
      setResult(await api<Result>('interactions/search', {producer: producer.card, actionId, conditions, category, name: filterName, page}));
    } catch (e) { setError(String(e instanceof Error ? e.message : e)); }
    finally { setBusy(''); }
  }

  function changeCondition<K extends keyof Conditions>(key: K, value: Conditions[K]) {
    setConditions(previous => ({...previous, [key]: value}));
    setResult(undefined);
  }

  return <section className="interaction-investigator progress-page" aria-labelledby="interaction-heading">
    <div className="progress-panel">
      <h2 id="interaction-heading">Interaction Investigator</h2>
      <p className="progress-intro">What cards could respond when I sacrifice a creature with this card?</p>
      <p className="hint">Two-player mechanical search across native definitions. Commander legality, card availability and legal play depend on a separate game or deck check.</p>
      <form className="interaction-producer" onSubmit={e => {e.preventDefault(); void loadProducer();}}>
        <label>Producing card
          <input value={name} placeholder="Viscera Seer" maxLength={200} disabled={!!busy} onChange={e => {
            setName(e.target.value); setProducer(undefined); setResult(undefined); setError('');
          }} required/>
        </label>
        <button disabled={!!busy || !name.trim()}>Find sacrifice abilities</button>
      </form>
      {action && producer && <form onSubmit={e => {e.preventDefault(); void search();}}>
        <div className="interaction-payment">
          {producer.actions.length > 1 && <label>Sacrifice ability
            <select disabled={!!busy} value={actionId} onChange={e => {setActionId(e.target.value); setResult(undefined);}}>
              {producer.actions.map((item, index) => <option key={item.id} value={item.id}>Ability {index + 1} · {item.effect}</option>)}
            </select>
          </label>}
          <p><strong>{producer.card}</strong> · {action.description}</p>
          <p className="hint">Activation effect on resolution: {action.effect}</p>
          {action.targets.length > 0 && <p>Legal activation targets required: {action.targets.join(', ')}.</p>}
          <p className="hint">The death event requires the sacrificed creature to move from the battlefield to a graveyard.</p>
          <details><summary>Activation prerequisites</summary>
            <ul>{[...new Set(action.requirements)].map(requirement => <li key={requirement}>{requirement}</li>)}</ul>
          </details>
        </div>
        <fieldset disabled={!!busy} className="interaction-conditions">
          <legend>Event conditions</legend>
          {([
            ['responderController', 'Responder controller'], ['subject', 'Sacrificed creature'],
            ['token', 'Token status'], ['owner', 'Creature owner'],
          ] as const).map(([key, label]) => <label key={key}>{label}
            <select value={conditions[key]} onChange={e => changeCondition(key, e.target.value as Conditions[typeof key])}>
              {Object.entries(choices[key]).map(([value, text]) => <option key={value} value={value}>{text}</option>)}
            </select>
          </label>)}
        </fieldset>
        <p className="hint">“Any” and “Either” ask whether at least one assignment qualifies.</p>
        <button className="primary" disabled={!!busy}>Find responders</button>
      </form>}
      <div aria-live="polite">{busy && <p role="status">{busy}</p>}{error && <p role="alert" className="warning">{error}</p>}</div>
    </div>
    {result && <section className="progress-panel interaction-results" aria-label="Responder results" aria-busy={!!busy}>
      <h3>Death responders</h3>
      <p>{result.evaluated.declarations.toLocaleString()} trigger declarations on {result.evaluated.cards.toLocaleString()} candidate cards.
        {' '}Cards with several abilities can appear in more than one category.</p>
      <p className="hint">The search examines root trigger declarations with possible death relevance. Uninterpreted event relationships appear under Needs interpretation.</p>
      <div className="categories" aria-label="Result categories">
        {Object.entries(categories).map(([key, label]) => {
          const verdict = key as Verdict;
          const count = result.counts[verdict];
          return <button key={key} type="button" aria-pressed={result.category === key} disabled={!!busy}
            onClick={() => void search(verdict, 0, result.name)}>
            <strong className="category-count">{count.cards}</strong>{label}<small>{count.declarations} trigger declarations</small>
          </button>;
        })}
      </div>
      <form className="interaction-producer" onSubmit={e => {e.preventDefault(); void search(result.category);}}>
        <label>Filter responders by name<input value={filter} disabled={!!busy} maxLength={120} onChange={e => setFilter(e.target.value)}/></label>
        <button disabled={!!busy}>Apply name filter</button>
      </form>
      <p className="hint" aria-live="polite">{categories[result.category]} · {result.matchingFilter} cards
        {result.name ? ` matching “${result.name}”` : ''}. {result.cardsWithRecordings} candidate cards have a matching recorded example for these conditions.</p>
      {result.results.length === 0 && <p>No cards on this page match this name filter and category.</p>}
      {result.results.map(card => <article className="interaction-card" key={card.card}>
        <h4>{card.card}</h4>
        {card.paths.map(path => <PathDetails key={path.actionId} path={path} result={result} source={card.source}/>)}
      </article>)}
      {result.matchingFilter > result.pageSize && <div className="actions interaction-pagination">
        <button disabled={!!busy || result.page === 0} onClick={() => void search(result.category, result.page - 1, result.name)}>Previous page</button>
        <p>Page {result.page + 1} of {Math.ceil(result.matchingFilter / result.pageSize)}</p>
        <button disabled={!!busy || (result.page + 1) * result.pageSize >= result.matchingFilter}
          onClick={() => void search(result.category, result.page + 1, result.name)}>Next page</button>
      </div>}
    </section>}
  </section>;
}
