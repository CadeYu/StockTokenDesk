import type { ReactNode } from 'react';
import Link from 'next/link';
import { Provider } from './provider';
import './style.css';

export const metadata = { title: 'StockTokenDesk | Stock markets' };
export default function Layout({ children }: { children: ReactNode }) {
  return <html lang="en" data-scroll-behavior="smooth"><body><header><Link href="/">StockTokenDesk</Link><span>Robinhood Chain</span></header><main><Provider>{children}</Provider></main></body></html>;
}
