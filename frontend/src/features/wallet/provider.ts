export interface WalletProvider {
  request(args: {method: string; params?: unknown[]}): Promise<unknown>;
  on?(event: string, listener: () => void): void;
  removeListener?(event: string, listener: () => void): void;
}

export function injectedWallet() {
  return (window as Window & {ethereum?: WalletProvider}).ethereum;
}

export function onIdentityChange(provider: WalletProvider | undefined, reset: () => void) {
  const events = ['accountsChanged', 'chainChanged', 'disconnect'];
  events.forEach(event => provider?.on?.(event, reset));
  return () => events.forEach(event => provider?.removeListener?.(event, reset));
}

export function rejected(error: unknown) {
  return typeof error === 'object' && error !== null && 'code' in error && error.code === 4001;
}
