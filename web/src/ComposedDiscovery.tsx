import {useEffect, useRef, useState} from 'react';
import {api, type CardImage, type Objective} from './api';
import {CardPicture} from './CardPicture';
import {CandidateList, type Candidate} from './CommanderCandidates';

const attributes = {
  CREATURE: 'Creature', ARTIFACT: 'Artifact', LAND: 'Land', POWER_4: 'Printed power at least 4',
} as const;
type Selector = keyof typeof attributes;
type Role = 'INCLUDE' | 'REQUIRE' | 'EXCLUDE';
const tokenTypes = {ANY: 'Any supported token', CREATURE: 'Creature', ARTIFACT: 'Artifact'};
const subtypes = {ANY: 'Any subtype', TREASURE: 'Treasure', ZOMBIE: 'Zombie'};
const counters = {PLUS_ONE_PLUS_ONE: '+1/+1', CHARGE: 'Charge'};
const characteristics = {POWER: 'Power', TOUGHNESS: 'Toughness'};
const directions = {INCREASE: 'Increase', DECREASE: 'Decrease'};
const affectedCreatures = {CONTROLLED: 'Creatures I control', OPPOSING: 'Opposing creatures', ANY: 'Any creatures'};
const modificationDurations = {ANY: 'Any supported duration', END_OF_TURN: 'Until end of turn', ONGOING: 'Ongoing'};
const keywordChanges = {GRANT: 'Grant', REMOVE: 'Remove'};
const recipients = {CREATURE: 'Creature', ARTIFACT: 'Artifact'};
const artifactStatuses = {ANY: 'Any', ARTIFACT: 'Artifact', NONARTIFACT: 'Nonartifact'};
const tokenStatuses = {ANY: 'Any', TOKEN: 'Token', NONTOKEN: 'Nontoken'};
type SubjectConstraints = {artifact?: keyof typeof artifactStatuses; token?: keyof typeof tokenStatuses};
const deathSubjects = {ANY: 'Any creature', TOKEN: 'Creature token', NONTOKEN: 'Nontoken creature'};
const deathModes = {
  GENERATES: 'Causes qualifying creatures to die',
  RESPONDS: 'Responds when qualifying creatures die',
  SUPPLIES: 'Supplies or replenishes qualifying creatures',
} as const;
const stateModes = {CONTRIBUTES: 'Contributes to the state', DEPENDS: 'Depends on the state'} as const;
type StateMode = keyof typeof stateModes;
type DeathMode = keyof typeof deathModes;
type TokenConfiguration = {type: 'tokens'; tokenType: keyof typeof tokenTypes; subtype: keyof typeof subtypes};
type CounterConfiguration = {type: 'counters'; counter: keyof typeof counters; recipient: keyof typeof recipients; subject?: SubjectConstraints};
type DeathConfiguration = {type: 'deaths'; token: keyof typeof deathSubjects; modes: DeathMode[]};
type CharacteristicConfiguration = {
  type: 'characteristics';
  characteristic: keyof typeof characteristics;
  direction: keyof typeof directions;
  recipient: keyof typeof affectedCreatures;
  duration: keyof typeof modificationDurations;
  subject?: SubjectConstraints;
};
type KeywordConfiguration = {
  type: 'keywords';
  capability: string;
  modification: keyof typeof keywordChanges;
  recipient: keyof typeof affectedCreatures;
  duration: keyof typeof modificationDurations;
  subject?: SubjectConstraints;
};
type CreatureStateConfiguration = {
  type: 'creature-state';
  characteristic: keyof typeof characteristics;
  threshold: number;
  modes: StateMode[];
};
const manaColors = {ANY: 'Any mana', WHITE: 'White', BLUE: 'Blue', BLACK: 'Black', RED: 'Red', GREEN: 'Green', COLORLESS: 'Colorless'};
type ManaConfiguration = {type: 'mana'; color: keyof typeof manaColors; minimum: number};
type PlayerEventConfiguration = {type: 'player-event'; event: 'DRAW' | 'GAIN_LIFE' | 'DAMAGE' | 'LOSE_LIFE'; minimum: number};
type Configuration = PlayerEventConfiguration | ManaConfiguration | TokenConfiguration | CounterConfiguration | DeathConfiguration | CharacteristicConfiguration | KeywordConfiguration | CreatureStateConfiguration;
type Component = {type: 'focused'; objective: string} | {type: 'configured'; configuration: Configuration} | {type: 'attribute'; selector: Selector};
type Term = {role: Role; component: Component};
type EditorTerm = {id: number; role: Role; kind: 'focused' | 'attribute'; value: string; configuration?: Configuration};
const defaultTokens: TokenConfiguration = {type: 'tokens', tokenType: 'ANY', subtype: 'ANY'};
const defaultCounters: CounterConfiguration = {type: 'counters', counter: 'PLUS_ONE_PLUS_ONE', recipient: 'CREATURE'};
const defaultCharacteristics: CharacteristicConfiguration = {
  type: 'characteristics', characteristic: 'POWER', direction: 'INCREASE', recipient: 'CONTROLLED', duration: 'ANY',
};
const defaultKeywords: KeywordConfiguration = {type: 'keywords', capability: 'FLYING', modification: 'GRANT', recipient: 'CONTROLLED', duration: 'ANY'};
const defaultDamage: PlayerEventConfiguration = {type: 'player-event', event: 'DAMAGE', minimum: 1};
const defaultLifeLoss: PlayerEventConfiguration = {type: 'player-event', event: 'LOSE_LIFE', minimum: 1};
const defaultDraw: PlayerEventConfiguration = {type: 'player-event', event: 'DRAW', minimum: 1};
const defaultLifeGain: PlayerEventConfiguration = {type: 'player-event', event: 'GAIN_LIFE', minimum: 1};
const defaultMana: ManaConfiguration = {type: 'mana', color: 'ANY', minimum: 1};
const defaultCreatureState: CreatureStateConfiguration = {type: 'creature-state', characteristic: 'POWER', threshold: 4, modes: ['CONTRIBUTES', 'DEPENDS']};
const defaultDeaths: DeathConfiguration = {type: 'deaths', token: 'ANY', modes: ['GENERATES', 'RESPONDS', 'SUPPLIES']};

function subjectLabel(configuration: CounterConfiguration | CharacteristicConfiguration | KeywordConfiguration) {
  const counter = configuration.type === 'counters';
  const artifactRecipient = counter && configuration.recipient === 'ARTIFACT';
  const {artifact = 'ANY', token = 'ANY'} = configuration.subject ?? {};
  const modifier = artifact === 'ANY' || artifactRecipient ? '' : `${artifactStatuses[artifact].toLowerCase()} `;
  const noun = artifactRecipient ? 'artifact' : `${modifier}creature`;
  const plural = token === 'TOKEN' ? `${noun} tokens` : `${token === 'NONTOKEN' ? 'nontoken ' : ''}${noun}s`;
  if (counter || configuration.recipient === 'CONTROLLED') return `${plural} I control`;
  return `${configuration.recipient === 'OPPOSING' ? 'opposing' : 'any'} ${plural}`;
}

function configuredLabel(configuration: Configuration) {
  if (configuration.type === 'deaths') {
    const subjects = {ANY: 'My creatures die', TOKEN: 'My creature tokens die', NONTOKEN: 'My nontoken creatures die'};
    const modes = {GENERATES: 'cause', RESPONDS: 'respond', SUPPLIES: 'supply inputs'};
    return `${subjects[configuration.token]} · ${configuration.modes.map(mode => modes[mode]).join(' or ')}`;
  }
  if (configuration.type === 'counters') {
    const counter = configuration.counter === 'CHARGE' ? 'charge' : '+1/+1';
    return `Place ${counter} counters on ${subjectLabel(configuration)}`;
  }
  if (configuration.type === 'characteristics') {
    const duration = configuration.duration === 'ANY' ? '' : ` · ${modificationDurations[configuration.duration]}`;
    return `${directions[configuration.direction]} the ${characteristics[configuration.characteristic].toLowerCase()} of ${subjectLabel(configuration)}${duration}`;
  }
  if (configuration.type === 'creature-state') {
    const modes = {CONTRIBUTES: 'contributes', DEPENDS: 'depends'};
    return `My creature has ${characteristics[configuration.characteristic].toLowerCase()} ${configuration.threshold}+ · ${configuration.modes.map(mode => modes[mode]).join(' or ')}`;
  }
  if (configuration.type === 'keywords') {
    const capability = configuration.capability.toLowerCase().replaceAll('_', ' ');
    const relation = configuration.modification === 'GRANT' ? 'to' : 'from';
    const duration = configuration.duration === 'ANY' ? '' : ` · ${modificationDurations[configuration.duration]}`;
    return `${keywordChanges[configuration.modification]} ${capability} ${relation} ${subjectLabel(configuration)}${duration}`;
  }
  if (configuration.type === 'mana') {
    const color = configuration.color === 'ANY' ? '' : `${manaColors[configuration.color].toLowerCase()} `;
    const amount = configuration.minimum > 1 ? `at least ${configuration.minimum} ` : '';
    return `Add ${amount}${color}mana to my mana pool`;
  }
  if (configuration.type === 'player-event') {
    const amount = configuration.minimum === 1 ? 'one or more' : `at least ${configuration.minimum}`;
    const minimum = configuration.minimum === 1 ? '' : `at least ${configuration.minimum} `;
    switch (configuration.event) {
      case 'DRAW': return `Draw ${amount} cards`;
      case 'GAIN_LIFE': return `Gain ${amount} life`;
      case 'DAMAGE': return `Deal ${minimum}noncombat damage to an opponent`;
      case 'LOSE_LIFE': return `Cause an opponent to lose ${minimum}life explicitly`;
    }
  }
  const subtype = configuration.subtype === 'ANY' ? '' : `${subtypes[configuration.subtype]} `;
  const type = configuration.tokenType === 'ANY' ? '' : `${tokenTypes[configuration.tokenType].toLowerCase()} `;
  return `Create ${subtype}${type}tokens under my control`;
}

function ConfigurationEditor({configuration, index, onChange}: {
  configuration: Configuration; index: number; onChange: (configuration: Configuration) => void;
}) {
  const needsKeywords = configuration.type === 'keywords';
  const [capabilities, setCapabilities] = useState<Record<string, string>>();
  const [capabilityError, setCapabilityError] = useState('');
  const [capabilityRetry, setCapabilityRetry] = useState(0);
  useEffect(() => {
    if (!needsKeywords) return;
    const abort = new AbortController();
    api<Record<string, string>>('keyword-capabilities', undefined, abort.signal)
      .then(options => { setCapabilities(options); setCapabilityError(''); })
      .catch(error => { if (!abort.signal.aborted) setCapabilityError(errorMessage(error)); });
    return () => abort.abort();
  }, [needsKeywords, capabilityRetry]);
  function property<K extends string>(name: string, value: K, choices: Record<K, string>, update: (value: K) => void) {
    return <label>{name}<select aria-label={`Component ${index} ${name.toLowerCase()}`} value={value}
      onChange={e => update(e.target.value as K)}>
      {Object.entries(choices).map(([key, label]) => <option key={key} value={key}>{String(label)}</option>)}
    </select></label>;
  }
  function subjectOptions(config: CounterConfiguration | CharacteristicConfiguration | KeywordConfiguration) {
    const {artifact = 'ANY', token = 'ANY'} = config.subject ?? {};
    function update(next: Required<SubjectConstraints>) {
      onChange({...config, subject: next.artifact === 'ANY' && next.token === 'ANY' ? undefined : next});
    }
    return <details className="recipient-options">
      <summary>Narrow the recipient</summary>
      <div className="composition-property-fields">
        {(config.type !== 'counters' || config.recipient === 'CREATURE') &&
          property('Artifact status', artifact, artifactStatuses, value => update({artifact: value, token}))}
        {property('Token status', token, tokenStatuses, value => update({artifact, token: value}))}
      </div>
    </details>;
  }
  if (configuration.type === 'mana') return <div className="composition-properties">
    <label>Mana type<select aria-label={`Component ${index} mana type`} value={configuration.color}
      onChange={e => onChange({...configuration, color: e.target.value as ManaConfiguration['color']})}>
      {Object.entries(manaColors).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
    </select></label>
    <label>Minimum amount<select aria-label={`Component ${index} minimum amount`} value={configuration.minimum}
      onChange={e => onChange({...configuration, minimum: Number(e.target.value)})}>
      {[1, 2, 3, 4, 5, 6].map(amount => <option key={amount}>{amount}</option>)}
    </select></label>
    <p className="hint">Count mana added by one operation, before accounting for its costs.</p>
  </div>;
  if (configuration.type === 'player-event') {
    const draw = configuration.event === 'DRAW';
    const label = {DRAW: 'Minimum cards drawn', GAIN_LIFE: 'Minimum life gained',
      DAMAGE: 'Minimum damage', LOSE_LIFE: 'Minimum life lost'}[configuration.event];
    const hint = {DRAW: 'Count cards you can draw from one operation.', GAIN_LIFE: 'Count life you can gain from one operation.',
      DAMAGE: 'Count noncombat damage to one opponent from one operation.',
      LOSE_LIFE: 'Count life one opponent can lose from one explicit instruction.'}[configuration.event];
    return <div className="composition-properties">
      <label>{label}<select aria-label={`Component ${index} ${label.toLowerCase()}`} value={configuration.minimum}
        onChange={e => onChange({...configuration, minimum: Number(e.target.value)})}>
        {Array.from({length: draw ? 6 : 10}, (_, i) => <option key={i + 1}>{i + 1}</option>)}
      </select></label>
      <p className="hint">{hint}</p>
    </div>;
  }
  if (configuration.type === 'deaths') return <div className="composition-properties">
    <div className="composition-property-fields">
      {property('Dying creature', configuration.token, deathSubjects, token => onChange({...configuration, token}))}
    </div>
    <fieldset className="death-modes">
      <legend>Ways to contribute</legend>
      {defaultDeaths.modes.map(mode => <label key={mode}>
        <input type="checkbox" checked={configuration.modes.includes(mode)}
          disabled={configuration.modes.length === 1 && configuration.modes.includes(mode)}
          onChange={e => {
            const checked = e.currentTarget.checked;
            onChange({...configuration, modes: defaultDeaths.modes.filter(candidate =>
              candidate === mode ? checked : configuration.modes.includes(candidate))});
          }}/>
        {deathModes[mode]}
      </label>)}
    </fieldset>
    <p className="composition-preview"><strong>{configuredLabel(configuration)}.</strong></p>
    <p className="hint">The creature must be under your control just before it dies. Each selected contribution can qualify on its own. A supply ability provides an input for a separate death.</p>
  </div>;
  if (configuration.type === 'creature-state') return <div className="composition-properties">
    <div className="composition-property-fields">
      {property('Characteristic', configuration.characteristic, characteristics, characteristic => onChange({...configuration, characteristic}))}
      <label>At least<select aria-label={`Component ${index} threshold`} value={configuration.threshold}
        onChange={event => onChange({...configuration, threshold: Number(event.currentTarget.value)})}>
        {Array.from({length: 12}, (_, i) => i + 1).map(value => <option value={value} key={value}>{value}</option>)}
      </select></label>
    </div>
    <fieldset className="death-modes">
      <legend>Ways to qualify</legend>
      {defaultCreatureState.modes.map(mode => <label key={mode}>
        <input type="checkbox" checked={configuration.modes.includes(mode)}
          disabled={configuration.modes.length === 1 && configuration.modes.includes(mode)}
          onChange={event => {
            const checked = event.currentTarget.checked;
            onChange({...configuration, modes: defaultCreatureState.modes.filter(value =>
              value === mode ? checked : configuration.modes.includes(value))});
          }}/>
        {stateModes[mode]}
      </label>)}
    </fieldset>
    <p className="composition-preview"><strong>{configuredLabel(configuration)}.</strong></p>
    <p className="hint">The state concerns one creature you control. Either selected contribution can qualify. To require both, use separate components.</p>
  </div>;
  if (configuration.type === 'keywords') return <div className="composition-properties">
    <div className="composition-property-fields">
      {property('Capability', configuration.capability, capabilities ?? {FLYING: 'Flying'}, capability => onChange({...configuration, capability}))}
      {property('Modification', configuration.modification, keywordChanges, modification => onChange({...configuration, modification}))}
      {property('Affected creatures', configuration.recipient, affectedCreatures, recipient => onChange({...configuration, recipient}))}
      {property('Duration', configuration.duration, modificationDurations, duration => onChange({...configuration, duration}))}
    </div>
    {subjectOptions(configuration)}
    {capabilityError ? <p role="alert">Could not load keyword choices. <button type="button" onClick={() => {
      setCapabilityError(''); setCapabilityRetry(attempt => attempt + 1);
    }}>Retry keyword choices</button></p> : !capabilities && <p role="status">Loading keyword choices…</p>}
    <p className="composition-preview"><strong>{configuredLabel(configuration)}.</strong></p>
    <p className="hint">A removal affects a creature that already has the chosen keyword. An ongoing ability applies while its source and recipient qualify.</p>
  </div>;
  if (configuration.type === 'characteristics') return <div className="composition-properties">
    <div className="composition-property-fields">
      {property('Characteristic', configuration.characteristic, characteristics, characteristic => onChange({...configuration, characteristic}))}
      {property('Direction', configuration.direction, directions, direction => onChange({...configuration, direction}))}
      {property('Affected creatures', configuration.recipient, affectedCreatures, recipient => onChange({...configuration, recipient}))}
      {property('Duration', configuration.duration, modificationDurations, duration => onChange({...configuration, duration}))}
    </div>
    {subjectOptions(configuration)}
    <p className="composition-preview"><strong>{configuredLabel(configuration)}.</strong></p>
    <p className="hint">Any supported duration includes counter-based contributions. An effect that adds to a counter placement needs a separate qualifying placement.</p>
  </div>;
  return <div className="composition-properties">
    <div className="composition-property-fields">
      {configuration.type === 'tokens' ? <>
        {property('Token type', configuration.tokenType, tokenTypes, tokenType => onChange({...configuration, tokenType}))}
        {property('Token subtype', configuration.subtype, subtypes, subtype => onChange({...configuration, subtype}))}
      </> : <>
        {property('Counter type', configuration.counter, counters, counter => onChange({...configuration, counter}))}
        {property('Recipient type', configuration.recipient, recipients, recipient => onChange({...configuration, recipient,
          subject: recipient === 'ARTIFACT' ?
            (configuration.subject?.token && configuration.subject.token !== 'ANY' ? {token: configuration.subject.token} : undefined)
            : configuration.subject}))}
      </>}
    </div>
    {configuration.type === 'counters' && subjectOptions(configuration)}
    <p className="composition-preview"><strong>{configuredLabel(configuration)}.</strong></p>
    <p className="hint">{configuration.type === 'tokens'
      ? 'Type and subtype describe the same token the ability creates.'
      : 'Recipient type describes the permanent receiving the counters. A modifier needs a qualifying placement.'}</p>
  </div>;
}
type Verdict = 'MATCH' | 'UNKNOWN' | 'UNEXAMINED' | 'NO_MATCH';
const categories = {
  CONFIRMED: 'Confirmed matches', UNRESOLVED: 'Needs evidence', EXCLUDED: 'Excluded by evidence',
  NOT_SELECTED: 'Did not qualify', OUTSIDE_SCOPE: 'Outside scope',
} as const;
type Category = keyof typeof categories;
const scopeLabels: Record<string, string> = {
  BASIC_LAND: 'Basic lands are outside composed Discover.',
  FORMAT_UNRESOLVED: 'Commander format legality is unresolved.',
  FORMAT_INELIGIBLE: 'Outside Commander format legality.',
  IDENTITY_UNRESOLVED: 'Full Commander color identity is unresolved.',
  IDENTITY_INELIGIBLE: 'Outside the selected Commander’s color identity.',
};
export type Finding = {
  index: number; card: string; scope: string; status: Category; colorIdentity: string[]; identityAuthoritative?: boolean;
  deckEligibility: Verdict | null; components: {
    termIndex: number; verdict: Verdict; reason: string; pathCount: number; unsupportedRecords: number;
    attribute: {characteristic: string | null; face: string | null} | null;
  }[];
};
type Run = {runId: string; durationMs: number; report: {
  applicationRevision: string; argentumCommit: string; commander: string | null; allowedIdentity: string[] | null;
  request: {commander: string | null; terms: Term[]}; evaluatedPhysicalCards: number; integratedPhysicalCards: number;
  commanderEligibleBeforeBasicLandExclusion: number | null; formatEligibleBeforeBasicLandExclusion?: number; counts: Record<Category, number>;
  scopeCounts: Record<string, number>; limitations: string[];
}};
type Page = {runId: string; total: number; offset: number; previousOffset: number | null; nextOffset: number | null; cards: Finding[]};
type Inspector = {
  detail: {
    card: Finding; eligibility: unknown; typeLine: string; oracleText: string; source: string; translationAssurance: unknown;
    focused: {termIndex: number; results: {actionId: string; abilityPath: string; verdict: Verdict; prerequisites: string[]}[]}[];
  };
  explanations: {summary: string; requirements: string[]; unknowns: string[]; outcome: string}[][];
};
function colorIdentityLabel(card: Finding) {
  if (card.identityAuthoritative === false || card.deckEligibility === 'UNKNOWN') {
    return card.colorIdentity.length ? `Unresolved (${card.colorIdentity.join(', ').toLowerCase()} recorded)` : 'Unresolved';
  }
  return card.colorIdentity.join(', ').toLowerCase() || 'Colorless';
}
const errorMessage = (error: unknown) => error instanceof Error ? error.message : String(error);
const roleLabel = (role: Role) => ({INCLUDE: 'Include', REQUIRE: 'Require', EXCLUDE: 'Exclude'})[role];
function decisionLabel(role: Role, verdict: Verdict) {
  if (verdict === 'MATCH') return {INCLUDE: 'Inclusion reason', REQUIRE: 'Requirement met', EXCLUDE: 'Exclusion established'}[role];
  if (verdict === 'NO_MATCH') return 'Evaluated and did not match';
  if (role === 'REQUIRE') return 'Requirement not established';
  if (role === 'EXCLUDE') return 'Exclusion not established';
  return verdict === 'UNEXAMINED' ? 'No relevant pathway emitted' : 'Unresolved';
}
function Technical({label, value}: {label: string; value: unknown}) {
  const [open, setOpen] = useState(false);
  return <details onToggle={e => setOpen(e.currentTarget.open)}><summary>{label}</summary>
    {open && <pre>{JSON.stringify(value, null, 2)}</pre>}
  </details>;
}

export default function ComposedDiscovery({commander, setCommander, objectives, selectedObjective, onRunning}: {
  commander: string; setCommander: (value: string) => void; objectives: Objective[];
  selectedObjective: string; onRunning: (busy: boolean) => void;
}) {
  const [terms, setTerms] = useState<EditorTerm[]>([{id: 0, role: 'INCLUDE', kind: 'focused', value: selectedObjective}]);
  const nextId = useRef(1);
  const [busy, setBusy] = useState(false);
  const [run, setRun] = useState<Run>();
  const [error, setError] = useState('');
  const [view, setView] = useState<'cards' | 'commanders'>('cards');
  const [candidate, setCandidate] = useState<Candidate>();
  const [candidateImage, setCandidateImage] = useState<CardImage>();
  const [submittedTerms, setSubmittedTerms] = useState('');
  const [category, setCategory] = useState<Category>('CONFIRMED');
  const [offset, setOffset] = useState(0);
  const [query, setQuery] = useState('');
  const [page, setPage] = useState<Page>();
  const [pageError, setPageError] = useState('');
  const [selected, setSelected] = useState<Finding>();
  const [inspector, setInspector] = useState<Inspector>();
  const [detailError, setDetailError] = useState('');
  const [detailRetry, setDetailRetry] = useState(0);
  const detailRef = useRef<HTMLElement>(null);
  const runId = run?.runId;
  const encoded: Term[] = terms.map(({role, kind, value, configuration}) => ({role, component: configuration
    ? {type: 'configured', configuration} : kind === 'focused'
    ? {type: 'focused', objective: value} : {type: 'attribute', selector: value as Selector}}));
  const expression = JSON.stringify(encoded);
  const changedTerms = !!run && submittedTerms !== expression;
  const changedCommander = !!run && (commander.trim() || null) !== run.report.request.commander;
  const focusedCount = terms.filter(term => term.kind === 'focused').length;
  const attributeCount = terms.length - focusedCount;
  const options = {
    focused: objectives.map(objective => [objective.id, objective.label] as const),
    attribute: Object.entries(attributes),
  };
  function label({component}: Term) {
    if (component.type === 'configured') return configuredLabel(component.configuration);
    return component.type === 'focused'
      ? objectives.find(obj => obj.id === component.objective)?.label ?? component.objective
      : attributes[component.selector];
  }
  useEffect(() => {
    if (!runId || view !== 'cards') return;
    const abort = new AbortController();
    api<Page>(`compositions/${runId}/page`, {status: category, offset, query}, abort.signal)
      .then(data => { if (!abort.signal.aborted) setPage(data); })
      .catch(error => { if (!abort.signal.aborted) setPageError(errorMessage(error)); });
    return () => abort.abort();
  }, [runId, category, offset, query, view]);
  useEffect(() => {
    if (!runId || !selected) return;
    const abort = new AbortController();
    api<Inspector>(`compositions/${runId}/cards/${selected.index}`, undefined, abort.signal)
      .then(data => { if (!abort.signal.aborted) setInspector(data); })
      .catch(error => { if (!abort.signal.aborted) setDetailError(errorMessage(error)); });
    return () => abort.abort();
  }, [runId, selected, detailRetry]);

  useEffect(() => {
    if (!runId || !candidate) return;
    const abort = new AbortController();
    api<CardImage>(`compositions/${runId}/candidates/${candidate.card.index}/image`, undefined, abort.signal)
      .then(image => { if (!abort.signal.aborted) setCandidateImage(image); })
      .catch(() => {
        if (!abort.signal.aborted) setCandidateImage({index: candidate.card.index, card: candidate.card.card,
          status: 'UNAVAILABLE', reason: 'Verified image metadata is unavailable.', faces: [],
          algorithm: 'printing-face-image-v1', printingId: null, oracleId: null, set: null, collectorNumber: null,
          sourceUrl: null, fetchedAt: null, metadataSha256: null});
      });
    return () => abort.abort();
  }, [runId, candidate]);

  function chooseCandidate(next?: Candidate, keyboard?: boolean) {
    if (!next || next.card.index !== candidate?.card.index) {
      setCandidate(next); setCandidateImage(undefined); select(next?.card);
    }
    if (keyboard) requestAnimationFrame(() => detailRef.current?.focus());
  }

  function select(finding?: Finding) {
    setInspector(undefined); setDetailError(''); setSelected(finding);
  }
  function clearPage() {
    setPage(undefined); setPageError(''); select();
  }
  function update(id: number, patch: Partial<EditorTerm>) {
    setTerms(terms.map(term => term.id === id ? {...term, ...patch} : term));
  }
  function add(kind: EditorTerm['kind']) {
    const option = options[kind].find(([value]) => !terms.some(term => term.kind === kind && term.value === value));
    if (!option) return;
    const role = kind === 'attribute' && !terms.some(term => term.role === 'REQUIRE') ? 'REQUIRE' : 'INCLUDE';
    setTerms([...terms, {id: nextId.current++, role, kind, value: option[0]}]);
  }
  async function submit(name = commander.trim() || null, fromCandidate?: Candidate) {
    if (fromCandidate && (!runId || changedTerms || changedCommander)) return;
    setBusy(true); onRunning(true); setRun(undefined); clearPage(); setError('');
    setCategory('CONFIRMED'); setOffset(0); setQuery(''); setView('cards'); chooseCandidate();
    try {
      const result = fromCandidate
        ? await api<Run>(`compositions/${runId}/candidates/${fromCandidate.card.index}/select`, {})
        : await api<Run>('composition', {schemaVersion: 1, commander: name, terms: encoded});
      setCommander(result.report.request.commander ?? '');
      setSubmittedTerms(expression);
      setRun(result);
    } catch (error) { setError(errorMessage(error)); }
    finally { setBusy(false); onRunning(false); }
  }
  return <>
    <section className="controls composition-controls" aria-label="Composed discovery controls">
      <form onSubmit={e => { e.preventDefault(); void submit(); }}>
        <div className="actions composition-commander">
          <label>Commander<input value={commander} onChange={e => setCommander(e.target.value)}
            placeholder="No commander selected" aria-describedby="composition-population"
            maxLength={200} disabled={busy} list="composition-commanders"/></label>
          {commander && <button type="button" disabled={busy} onClick={() => setCommander('')}>Clear commander</button>}
        </div>
        <p className="hint" id="composition-population">Leave Commander blank to explore integrated Commander-format-legal cards.
          Choose a commander to apply deck eligibility without changing your objectives.</p>
        {changedCommander && <p className="hint">Find composed matches to apply the changed Commander selection.</p>}
        {changedTerms && <p className="hint">The results below use the completed expression. Find composed matches to apply your edits.</p>}
        <datalist id="composition-commanders"><option>Kenrith, the Returned King</option><option>Judith, the Scourge Diva</option><option>Krenko, Mob Boss</option></datalist>
        <fieldset disabled={busy}>
          <legend>Composition</legend>
          <p className="hint">Match any Include, meet every Require, and remove cards with a proven Exclude match.</p>
          {terms.map((term, index) => <div className="composition-term" key={term.id}>
            <label>{term.kind === 'focused' ? 'Focused objective' : 'Attribute'}
              <select aria-label={`Component ${index + 1} ${term.kind === 'focused' ? 'objective' : 'attribute'}`} value={term.value}
                onChange={e => {
                  const value = e.target.value;
                  update(term.id, {value, configuration: value === 'configure-tokens' ? defaultTokens
                     : value === 'configure-counters' ? defaultCounters : value === 'configure-deaths' ? defaultDeaths
                    : value === 'configure-characteristics' ? defaultCharacteristics
                    : value === 'configure-keywords' ? defaultKeywords
                    : value === 'configure-creature-state' ? defaultCreatureState
                    : value === 'configure-damage' ? defaultDamage
                    : value === 'configure-life-loss' ? defaultLifeLoss
                    : value === 'configure-draw' ? defaultDraw
                    : value === 'configure-life-gain' ? defaultLifeGain
                    : value === 'configure-mana' ? defaultMana : undefined});
                }}>
                {options[term.kind].map(([id, name]) => <option value={id} key={id}
                  disabled={terms.some(other => other.id !== term.id && other.kind === term.kind && other.value === id)}>{name}</option>)}
                {term.kind === 'focused' && <optgroup label="Configure an objective">
                  <option value="configure-tokens">Configure token creation</option>
                  <option value="configure-mana">Configure mana production</option>
                  <option value="configure-draw">Configure card draw</option>
                  <option value="configure-life-gain">Configure life gain</option>
                  <option value="configure-damage">Configure noncombat opponent damage</option>
                  <option value="configure-life-loss">Configure explicit opponent life loss</option>
                  <option value="configure-counters">Configure counter placement</option>
                  <option value="configure-creature-state">Configure creature power or toughness state</option>
                  <option value="configure-keywords">Configure creature keyword modification</option>
                  <option value="configure-characteristics">Configure power or toughness modification</option>
                  <option value="configure-deaths">Configure creature deaths</option>
                </optgroup>}
              </select></label>
            <label>Role<select aria-label={`Component ${index + 1} role`} value={term.role} onChange={e => update(term.id, {role: e.target.value as Role})}>
              {(['INCLUDE', 'REQUIRE', 'EXCLUDE'] as const).map(role => <option key={role} value={role}>{roleLabel(role)}</option>)}
            </select></label>
            <button type="button" aria-label={`Remove component ${index + 1}`}
              disabled={term.kind === 'focused' && focusedCount === 1}
              onClick={() => setTerms(terms.filter(other => other.id !== term.id))}>Remove</button>
            {term.configuration && <ConfigurationEditor configuration={term.configuration} index={index + 1}
              onChange={configuration => update(term.id, {configuration})}/>}
          </div>)}
          <div className="actions">
            <button type="button" disabled={focusedCount === 2 || objectives.length < 2} onClick={() => add('focused')}>Add objective</button>
            <button type="button" disabled={attributeCount === 2} onClick={() => add('attribute')}>Add attribute</button>
          </div>
        </fieldset>
        <div className="actions"><button className="primary" disabled={busy || !objectives.length}>Find composed matches</button></div>
      </form>
      {busy && <p role="status">Evaluating composition…</p>}
      {error && <p role="alert" className="warning">{error}</p>}
    </section>
    {run && <>
      <section className="run-summary" aria-label="Completed composition">
        <div><h2>Composed results</h2>{run.report.commander
          ? <p>{run.report.commander} · {run.report.evaluatedPhysicalCards.toLocaleString()} eligible cards evaluated</p>
          : <p>No commander selected · {run.report.evaluatedPhysicalCards.toLocaleString()} integrated Commander-format-legal cards evaluated. Deck eligibility unassessed.</p>}
          <ul className="composition-expression">{run.report.request.terms.map((term, i) => <li key={i}>{roleLabel(term.role)} {label(term)}</li>)}</ul></div>
        <p className="hint">Structural criteria · {(run.durationMs / 1000).toFixed(1)} s</p>
      </section>
      {run.report.commander === null
        ? <nav className="actions" aria-label="Composition result view">
          <button aria-pressed={view === 'cards'} onClick={() => {chooseCandidate(); setView('cards');}}>Relevant cards</button>
          <button aria-pressed={view === 'commanders'} onClick={() => {chooseCandidate(); setView('commanders');}}>Commander candidates</button>
        </nav>
        : <div className="actions"><button onClick={() => {setCommander(''); void submit(null);}}>
          Explore without a commander
        </button></div>}
      {view === 'cards' && <nav className="categories composition-categories" aria-label="Composed result categories">
        {(Object.keys(categories) as Category[]).map(id => <button aria-pressed={category === id} key={id}
          onClick={() => { if (id !== category || offset) {clearPage(); setOffset(0); setCategory(id);} }}>
          <span className="category-count">{run.report.counts[id].toLocaleString()}</span>{categories[id]}<small>cards</small>
        </button>)}
      </nav>}
      <div className="workspace">
        {view === 'commanders' && runId ? <CandidateList key={runId} runId={runId}
          selected={candidate} onSelect={chooseCandidate} colorLabel={colorIdentityLabel}/>
        : <section aria-label="Composed matches">
          <label>Filter by card name<input value={query} maxLength={100} onChange={e => {
            clearPage(); setOffset(0); setQuery(e.target.value);
          }}/></label>
          {pageError && <p role="alert" className="warning">{pageError}</p>}
          {!page && !pageError && <p role="status">Loading results…</p>}
          {page && <p className="hint">{page.total.toLocaleString()} cards in this view · name order</p>}
          <div className="results composition-results">
            {page?.cards.map(finding => <button className={`card ${selected?.index === finding.index ? 'selected' : ''}`}
              key={finding.index} aria-label={finding.card} aria-pressed={selected?.index === finding.index}
              aria-controls="composed-inspection" onClick={event => {
                if (selected?.index !== finding.index) select(finding);
                if (!event.detail) requestAnimationFrame(() => detailRef.current?.focus());
              }}>
              <strong>{finding.card}</strong>
              <small>Color identity · {colorIdentityLabel(finding)}</small>
              {finding.components.filter(component => component.verdict === 'MATCH').map(component => {
                const term = run.report.request.terms[component.termIndex];
                return <small key={component.termIndex}>{roleLabel(term.role)} · {label(term)}</small>;
              })}
              {finding.components.some(component => {
                const role = run.report.request.terms[component.termIndex].role;
                return role === 'EXCLUDE' && (component.verdict === 'UNKNOWN' || component.verdict === 'UNEXAMINED');
              }) && <small>Exclusion not established</small>}
              {scopeLabels[finding.scope] && <small>{scopeLabels[finding.scope]}</small>}
            </button>)}
          </div>
          {page && !page.cards.length && <p>No cards in this view.</p>}
          {page && <div className="actions pager">
            <button disabled={page.previousOffset === null} onClick={() => {clearPage(); setOffset(page.previousOffset!);}}>Previous cards</button>
            <button disabled={page.nextOffset === null} onClick={() => {clearPage(); setOffset(page.nextOffset!);}}>Next cards</button>
          </div>}
        </section>}
        <section className="detail" id="composed-inspection" aria-label="Composed result inspection" tabIndex={-1} ref={detailRef}>
          <h2>{selected?.card ?? (view === 'commanders' ? 'Select a commander to inspect' : 'Select a card to inspect')}</h2>
          {candidate && <div className="candidate-summary">
            <CardPicture key={candidate.card.index} image={candidateImage}/>
            <div>
              <p>Color identity · {colorIdentityLabel(candidate.card)}</p>
              <p>Own card · {categories[candidate.card.status] ?? 'Outside scope'}</p>
              {candidate.compatible && <>
                <h3>Compatible card population</h3>
                <p>{candidate.compatible.confirmed.toLocaleString()} confirmed · {candidate.compatible.unresolved.toLocaleString()} need objective evidence</p>
                <p className="hint">Counts include the commander’s own card if it qualifies.</p>
                <button className="primary" disabled={changedTerms || changedCommander} onClick={() => void submit(null, candidate)}>
                  Select {candidate.card.card} as commander
                </button>
              </>}
              {candidate.blockers.map(blocker => <p key={blocker.code}>{blocker.reason}</p>)}
            </div>
          </div>}
          {selected && !inspector && !detailError && <p role="status">Loading card evidence…</p>}
          {detailError && <div><p role="alert" className="warning">{detailError}</p>
            <button onClick={() => {setDetailError(''); setDetailRetry(detailRetry + 1);}}>Retry card evidence</button></div>}
          {inspector && <CardReasons inspector={inspector} terms={run.report.request.terms} label={label}/>}
        </section>
      </div>
      <details className="provenance"><summary>Composition scope and source revisions</summary>
        <p>{run.report.integratedPhysicalCards.toLocaleString()} integrated physical cards · {run.report.commanderEligibleBeforeBasicLandExclusion === null
          ? `${run.report.formatEligibleBeforeBasicLandExclusion?.toLocaleString()} Commander-format-legal`
          : `${run.report.commanderEligibleBeforeBasicLandExclusion.toLocaleString()} Commander-eligible`} before basic-land exclusion.</p>
        {run.report.allowedIdentity && <p>Allowed color identity {run.report.allowedIdentity.join(', ') || 'colorless'}</p>}
        <ul>{run.report.limitations.map(limitation => <li key={limitation}>{limitation}</li>)}</ul>
        <p>Application <code>{run.report.applicationRevision}</code><br/>Argentum <code>{run.report.argentumCommit}</code></p>
        <Technical label="Exact population counts" value={run.report.scopeCounts}/>
        <a href={`/api/v1/compositions/${runId}/report`} download>Download composition report</a>
      </details>
    </>}
  </>;
}

function CardReasons({inspector, terms, label}: {inspector: Inspector; terms: Term[]; label: (term: Term) => string}) {
  const {detail, explanations} = inspector;
  return <>
    <p className="hint">{detail.typeLine} · Color identity {colorIdentityLabel(detail.card)}</p>
    {detail.card.deckEligibility === null && <p>Deck eligibility unassessed.</p>}
    {scopeLabels[detail.card.scope] && <p>{scopeLabels[detail.card.scope]}</p>}
    {detail.card.components.map(component => {
      const term = terms[component.termIndex];
      const index = detail.focused.findIndex(focus => focus.termIndex === component.termIndex);
      const focus = detail.focused[index];
      return <section className="composition-reason" key={component.termIndex}>
        <h3>{roleLabel(term.role)} · {label(term)}</h3>
        <p><strong>{decisionLabel(term.role, component.verdict)}</strong> · {term.component.type === 'attribute' ? 'Printed attribute' : 'Focused objective'}</p>
        <p>{component.reason}</p>
        {component.attribute?.characteristic && <p>{component.attribute.characteristic}{component.attribute.face && ` · ${component.attribute.face}`}</p>}
        {focus?.results.map((result, resultIndex) => {
          const explanation = explanations[index][resultIndex];
          const actionable = result.verdict === 'MATCH';
          return <details key={resultIndex} open={actionable ? true : undefined}>
            <summary>{explanation.summary} · {result.verdict}</summary>
            {explanation.outcome && <p>{explanation.outcome}</p>}
            {!!explanation.requirements.length && <ul>{explanation.requirements.map((line, i) => <li key={i}>{line}</li>)}</ul>}
            {!!explanation.unknowns.length && <ul>{explanation.unknowns.map((line, i) => <li key={i}>{line}</li>)}</ul>}
            <p className="hint">{result.abilityPath}</p>
          </details>;
        })}
        {!!component.unsupportedRecords && <p className="hint">{component.unsupportedRecords} unread native records are available in technical evidence.</p>}
        {focus && <Technical label="Original objective evidence" value={focus}/>}
      </section>;
    })}
    <details><summary>Authored card text and source</summary><p className="composition-oracle">{detail.oracleText}</p>
      <a href={detail.source}>View native source</a>
    </details>
    <Technical label="Identity, eligibility, selectors and recorded assurance"
      value={{card: detail.card, eligibility: detail.eligibility, translationAssurance: detail.translationAssurance}}/>
  </>;
}
