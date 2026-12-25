// Browsers can dispatch blur and visibilitychange seconds apart for one switch.
export function createFocusLossGate() {
  let away = false;
  return {
    leave() {
      if (away) return false;
      away = true;
      return true;
    },
    resume(visible, focused) {
      if (visible && focused) away = false;
    },
  };
}
