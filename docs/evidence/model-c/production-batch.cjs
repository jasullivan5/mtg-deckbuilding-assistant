// A submission is a clock, not a production batch identifier.
function producerFor(batches, submission, visit) {
    if (submission == null) return undefined;
    const matches = batches.filter(row => row.submission === submission &&
        (visit == null || row.tokens?.includes(visit.entityId)));
    return matches.length === 1 ? matches[0].source : undefined;
}

module.exports = { producerFor };
