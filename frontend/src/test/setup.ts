import '@testing-library/jest-dom';

// Some dev harnesses report a broken `localStorage`; install an in-memory shim
// defensively before tests import anything that touches it. No-op in CI where
// jsdom supplies a working Storage. Each shim owns its own Map so localStorage
// and sessionStorage stay isolated from each other.
function createStorageShim(): Storage {
  const store = new Map<string, string>();
  return {
    get length() { return store.size; },
    clear: () => store.clear(),
    getItem: (k: string) => (store.has(k) ? store.get(k)! : null),
    setItem: (k: string, v: string) => { store.set(k, String(v)); },
    removeItem: (k: string) => { store.delete(k); },
    key: (i: number) => Array.from(store.keys())[i] ?? null,
  };
}

const hasApi =
  typeof localStorage?.setItem === 'function' &&
  typeof localStorage?.getItem === 'function' &&
  typeof localStorage?.removeItem === 'function';
if (!hasApi) {
  Object.defineProperty(globalThis, 'localStorage', { value: createStorageShim(), configurable: true });
  Object.defineProperty(globalThis, 'sessionStorage', { value: createStorageShim(), configurable: true });
}
