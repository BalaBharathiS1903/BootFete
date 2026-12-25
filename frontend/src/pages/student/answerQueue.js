// Keep the latest unsaved answer per question. Serialize writes to prevent stale updates.
export function createAnswerQueue(write, onSaving, onError) {
  const pending = new Map();
  let timer;
  let running;

  async function drain() {
    while (pending.size) {
      const [id, answer] = pending.entries().next().value;
      await write(answer);
      if (pending.get(id) === answer) pending.delete(id);
    }
  }

  async function flush() {
    clearTimeout(timer);
    while (pending.size || running) {
      if (!running) {
        running = drain().finally(() => {
          running = undefined;
          onSaving(pending.size > 0);
        });
      }
      await running;
    }
  }

  function enqueue(answer, delay = 0) {
    pending.set(answer.questionId, answer);
    onSaving(true);
    clearTimeout(timer);
    timer = setTimeout(() => flush().catch(onError), delay);
  }

  return { enqueue, flush, hasPending: () => pending.size > 0 };
}
