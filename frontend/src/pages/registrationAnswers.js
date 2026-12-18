export function selectionError(selected, next, existing = []) {
  if (existing.some(event => event.id===next.id)) return 'Already registered';
  if (existing.length + selected.length >= 2) return 'Maximum 2 events allowed';
  for (const event of [...existing,...selected]) {
    const clash = event.rounds?.find(a => next.rounds?.some(b =>
      a.roundDate === b.roundDate && a.startTime < b.endTime && b.startTime < a.endTime));
    if (clash) return 'Clashes with ' + (event.title || 'another event') + ' at ' + clash.startTime.slice(0,5);
  }
  if (selected.some(event => event.eventType !== next.eventType)) {
    return 'Register solo and team events separately. Submit this selection first.';
  }
  return '';
}

// Rebuild from active questions so removed events and renamed labels can't leak into a new submission.
export function registrationAnswers(ids, fields, answers) {
  return Object.fromEntries(ids.map(id => [id, Object.fromEntries(
    fields[id].map(({ label }) => [label, (answers[id]?.['q:' + label] ?? '').trim()])
  )]));
}
