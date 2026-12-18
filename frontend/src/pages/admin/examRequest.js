export function examRequest(form) {
  const hhmm = (form.scheduledStartTime || '10:30').slice(0, 5);
  const scheduledStartAt = form.examDate ? form.examDate + 'T' + hhmm + ':00' : null;

  return {
    ...(form.capacity ? {capacity: Number(form.capacity)} : {}),
    eventId: Number(form.eventId),
    questionBankId: form.questionBankId ? Number(form.questionBankId) : null,
    title: form.title.trim(),
    description: form.description.trim(),
    testMode: form.testMode,
    durationMinutes: Number(form.durationMinutes) || 30,
    passingMarks: form.passingMarks === '' ? null : Number(form.passingMarks),
    maxViolations: 3,
    active: form.testMode === 'PRACTICE' && !scheduledStartAt,
    proctoringEnabled: true,
    examDate: form.examDate || null,
    scheduledStartAt,
  };
}
