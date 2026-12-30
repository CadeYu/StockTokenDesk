'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import type { ReactNode } from 'react';
import { MarketTicker } from './market-ticker';

const navigation = [
  { href: '/markets', label: 'Markets', match: (pathname: string) => pathname === '/markets' || pathname.startsWith('/market/') },
  { href: '/pools', label: 'Pools', match: (pathname: string) => pathname.startsWith('/pools') },
  { href: '/perps', label: 'Perps', match: (pathname: string) => pathname.startsWith('/perps') },
  { href: '/portfolio', label: 'Portfolio', match: (pathname: string) => pathname.startsWith('/portfolio') },
] as const;

export function AppShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  return <>
    <header className="app-header">
      <div className="app-header-inner">
        <Link className="brand" href="/" aria-label="StockTokenDesk home">
          <span className="brand-mark" aria-hidden="true">S</span>
          <span className="brand-copy"><strong>StockTokenDesk</strong><small>RHJ markets</small></span>
        </Link>
        <nav className="primary-nav" aria-label="Primary navigation">
          {navigation.map(item => <Link className={item.match(pathname) ? 'is-active' : undefined} href={item.href} key={item.href} aria-current={item.match(pathname) ? 'page' : undefined}>{item.label}</Link>)}
        </nav>
        <div className="header-status" aria-label="Application status"><span className="read-only-chip">Read-only</span><div className="network-chip" aria-label="Connected network"><span className="network-dot" aria-hidden="true" />Robinhood Chain<span className="network-id">4663</span></div></div>
      </div>
    </header>
    <MarketTicker />
    <main>{children}</main>
  </>;
}
