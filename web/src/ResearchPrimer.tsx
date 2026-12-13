import {PrimerMap, PrimerObjectives, PrimerPurpose} from './PrimerOrientation';

export default function ResearchPrimer() {
  return <article className="progress-page" aria-label="Primer">
    <p className="eyebrow">READING THE RESEARCH</p>
    <h2>How Card Integration Works</h2>
    <p className="progress-intro">We study how card mechanics contribute to a Commander deck’s goals, and eventually how to test their value in a deck. Evidence at one stage does not certify the next.</p>
    <section className="progress-panel"><h3>From rules to deck experiments</h3><PrimerMap/></section>
    <section className="progress-panel" aria-labelledby="objective-questions"><h3 id="objective-questions">Build a precise objective</h3><PrimerObjectives/></section>
    <section className="progress-panel"><h3>Test strategic value through experiments</h3>
      <p>Our working hypothesis is that probability and resource-access analysis, objective-aware piloting, controlled substitutions, native game simulation where supported, and pressure or disruption tests can help investigate deck value.</p>
      <p>We would measure objective progress, resource efficiency, resilience, competitive outcomes and uncertainty. A separate card-to-card strategic synergy model is not currently a prerequisite. Causal mechanical relationships still matter, and useful piloting without additional strategic guidance is unproven.</p>
      <p><strong>Future work.</strong> These deck experiments are not implemented. Their results would be only as reliable as the rules fidelity, pilot, objectives, baselines and environment.</p>
    </section>
    <section className="progress-panel"><h3>What can we trust?</h3>
      <dl className="evidence-fields">
        <div><dt>Native definitions</dt><dd>Argentum SDK constructs represent a card for the rules engine. Availability establishes representation, not correspondence to Oracle text.</dd></div>
        <div><dt>Extraction and objectives</dt><dd>The application reads shared mechanical facts, then applies a bounded objective policy. MATCH is conditional structural potential. Unread structures, prerequisites and UNKNOWN remain visible.</dd></div>
        <div><dt>Execution</dt><dd>Argentum executes a specified position. A passing observation covers that scenario and engine revision, not the entire card or every gameplay condition. Historical failures remain evidence.</dd></div>
        <div><dt>Translation fidelity</dt><dd>Source review compares Oracle requirements with a native definition. The application ledger mainly covers its own extensions; inherited catalog fidelity is not measured at catalog scale.</dd></div>
        <div><dt>Independent qualification</dt><dd>A separate human must explicitly approve the exact source- and revision-bound evidence bundle. Author tests and successful demonstrations cannot substitute for that review. Stale and blocked evidence remain distinct.</dd></div>
      </dl>
    </section>
    <details className="progress-panel"><summary>Why mechanical contributions need context</summary><PrimerPurpose/></details>
    <p><strong>Choose where to start.</strong> In Compose objectives, leave Commander blank to explore integrated cards with confirmed Commander-format legality. Their eligibility for a particular deck is unassessed. Select, change, or clear the commander and run the same objectives again. The selected commander applies full color-identity restrictions. Mechanical findings and deck eligibility answer separate questions.</p>
    <p>After a search without a commander, open <strong>Commander candidates</strong> to explore selectable commanders. Inspect the card’s own objective evidence and the confirmed card population its color identity allows. Apply a commander to the completed expression, or return to exploring without one.</p>
    <p><strong>Card draw and life gain.</strong> Set a minimum number of cards you can draw or life you can gain from one operation. The inspector shows who receives the effect and preserves any choices, costs, or conditions. Other effects, such as discarding or losing life, remain separate.</p>
    <p><strong>Opponent damage and life loss.</strong> Set a minimum for one noncombat damage instruction or one explicit life-loss instruction affecting an opponent. The inspector retains the damage source and legal recipient choices. Damage, life loss, and life payments are separate relationships.</p>
    <p><strong>Mana production.</strong> Configure the type and minimum amount added to your pool by one operation. A single chosen color can supply multiple units when the native ability permits it. The explanation keeps spending restrictions and costs separate from the amount added.</p>
    <p><strong>Available today.</strong> In <strong>Compose objectives</strong>, configure token creation, counter placement, power or toughness changes, keyword changes, or the death of a creature you control. Use <strong>Narrow the recipient</strong> in counter, characteristic, and keyword objectives to specify artifact or token status. These choices describe the object affected by the ability. For the death event, you can look for abilities that cause the death, react to it, or supply creatures that could die later. You can narrow the event to a token or nontoken creature. Any selected contribution can qualify the card. To require both a cause and a response, add them as separate Include and Require components.</p>
    <p><strong>Creature power or toughness states.</strong> Set a minimum for one creature you control. Search for mechanics that can reach it or depend on it. A boost needs a suitable starting value on the same creature. A dependency can require a stricter minimum than you selected.</p>
    <p><strong>Creature keywords.</strong> Choose a specific keyword, grant or removal, whose creatures qualify, and a duration. Inspect a result to see which creatures the ability affects and when the change applies.</p>
    <p><strong>Power and toughness.</strong> Choose a direction, whose creatures can be affected, and a duration. A restricted bonus can qualify when a creature meets its restrictions. Any supported duration also includes counter placement and effects that increase a separate qualifying placement.</p>
    <p>A printed attribute describes the contributing card itself. For example, a sorcery can create artifact tokens. It falls outside a separate requirement that the card be an artifact.</p>
    <p><strong>Put +1/+1 counters on creatures I control</strong> distinguishes placement from a replacement that changes another placement. <strong>A creature died this turn</strong> finds abilities that check death history. <strong>My nontoken creatures die</strong> includes separate direct death responses. Progress inspects representation, partial interpretation and scoped trust evidence. The Mechanical Verification Lab executes curated native positions. The headless research baseline explores legal decisions for a focal deck under stated conditions. Its observations help us learn about sequencing and test whether added guidance improves exploration.</p>
  </article>;
}
