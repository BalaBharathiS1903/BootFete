function seconds(time) {
  const [hours, minutes, seconds = 0] = time.split(':').map(Number);
  return hours * 3600 + minutes * 60 + seconds;
}

export function selectionError(selected, next, existing = []) {
  if (next.id != null && [...existing, ...selected].some(event => event.id === next.id)) {
    return 'Already registered for this event';
  }
  if (existing.length + selected.length >= 2) return 'Maximum 2 events allowed';
  for (const event of [...existing,...selected]) {
    const clash = event.rounds?.find(a => next.rounds?.some(b =>
      a.roundDate === b.roundDate && seconds(a.startTime) < seconds(b.endTime) && seconds(b.startTime) < seconds(a.endTime)));
    if (clash) return `Time clash with ${event.title || 'another event'} (${clash.startTime.slice(0,5)}-${clash.endTime.slice(0,5)})`;
  }
  return '';
}

// Rebuild from active questions so removed events and renamed labels can't leak into a new submission.
export function registrationAnswers(ids, fields, answers) {
  return Object.fromEntries(ids.map(id => [id, Object.fromEntries(
    fields[id].map(({ label }) => [label, (answers[id]?.['q:' + label] ?? '').trim()])
  )]));
}
