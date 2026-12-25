export function mountLogin(container: HTMLElement, props: {
  send: (identifier: string) => Promise<unknown>;
  verify: (identifier: string, otp: string) => Promise<void>;
}): () => void;
