import {useEffect, useState} from 'react';
import {api} from './api';
import type {Finding} from './ComposedDiscovery';

export type Candidate = {
  card: Finding;
  blockers: {code: string; reason: string; nextAction: string}[];
  compatible: Population | null;
  focusedMatch: boolean;
};

type Population = {evaluated: number; confirmed: number; unresolved: number};
type CandidatePage = {
  runId: string; total: number; previousOffset: number | null; nextOffset: number | null;
  selectable: number; blocked: number; unresolvedEligibilityOrIdentity: number; unsupportedConstruction: number;
  unresolvedCardIdentity: Population; candidates: Candidate[];
};

export function CandidateList({runId, selected, onSelect, colorLabel}: {
  runId: string; selected?: Candidate; onSelect: (candidate?: Candidate, keyboard?: boolean) => void;
  colorLabel: (card: Finding) => string;
}) {
  const [query, setQuery] = useState('');
  const [offset, setOffset] = useState(0);
  const [mode, setMode] = useState('all');
  const [page, setPage] = useState<CandidatePage>();
  const [error, setError] = useState('');
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    const abort = new AbortController();
    api<CandidatePage>(`compositions/${runId}/candidates`, {
      query, offset, focusedOnly: mode === 'focused', blocked: mode === 'blocked',
    }, abort.signal).then(data => {
      if (!abort.signal.aborted) setPage(data);
    }).catch(error => {
      if (!abort.signal.aborted) setError(error instanceof Error ? error.message : String(error));
    });
    return () => abort.abort();
  }, [runId, query, offset, mode, retry]);

  function clear() {
    setPage(undefined); setError(''); onSelect();
  }

  return <section aria-label="Commander candidates">
    <div className="actions candidate-filters">
      <label>Filter by commander name<input value={query} maxLength={100} onChange={e => {
        clear(); setOffset(0); setQuery(e.target.value);
      }}/></label>
      <label>Show<select value={mode} onChange={e => {clear(); setOffset(0); setMode(e.target.value);}}>
        <option value="all">All selectable commanders</option>
        <option value="focused">Confirmed own focused contribution</option>
        <option value="blocked">Blocked integrated candidates</option>
      </select></label>
    </div>
    {error && <div role="alert">{error} <button onClick={() => {clear(); setRetry(retry + 1);}}>Retry candidates</button></div>}
    {!page && !error && <p role="status">Loading commander candidates…</p>}
    {page && <>
      <p className="hint">{page.total.toLocaleString()} in this view · name order</p>
      <div className="results composition-results">
        {page.candidates.map(candidate => <button key={candidate.card.index}
          className={`card ${selected?.card.index === candidate.card.index ? 'selected' : ''}`}
          aria-pressed={selected?.card.index === candidate.card.index} aria-controls="composed-inspection"
          aria-label={candidate.card.card} onClick={e => onSelect(candidate, e.detail === 0)}>
          <strong>{candidate.card.card}</strong>
          <small>Color identity · {colorLabel(candidate.card)}</small>
          <small>{candidate.focusedMatch ? 'Confirmed own focused contribution' : 'No confirmed own focused contribution'}</small>
          {candidate.compatible && <small>{candidate.compatible.confirmed.toLocaleString()} confirmed compatible cards</small>}
          {!candidate.compatible && <small>Selection blocked</small>}
        </button>)}
      </div>
      {!page.candidates.length && <p>No commanders in this view.</p>}
      <div className="actions pager">
        <button disabled={page.previousOffset === null} onClick={() => {clear(); setOffset(page.previousOffset!);}}>Previous commanders</button>
        <button disabled={page.nextOffset === null} onClick={() => {clear(); setOffset(page.nextOffset!);}}>Next commanders</button>
      </div>
      <details className="provenance">
        <summary>Commander and card population coverage</summary>
        <p>{page.selectable.toLocaleString()} selectable integrated commanders · {page.blocked.toLocaleString()} blocked integrated candidates.</p>
        <p>Among blocked candidates, {page.unresolvedEligibilityOrIdentity.toLocaleString()} have unresolved legality or identity
          and {page.unsupportedConstruction.toLocaleString()} have unsupported construction. These groups can overlap.</p>
        <p>{page.unresolvedCardIdentity.evaluated.toLocaleString()} evaluated cards have unresolved full color identity.
          They include {page.unresolvedCardIdentity.confirmed.toLocaleString()} confirmed objective matches and {page.unresolvedCardIdentity.unresolved.toLocaleString()} with unresolved objective evidence.</p>
        <p>The separate dated source inventory on Progress includes missing native definitions when its snapshot is configured.</p>
      </details>
    </>}
  </section>;
}
