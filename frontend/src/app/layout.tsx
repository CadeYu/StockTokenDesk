import type { ReactNode } from 'react';
import { Provider } from './provider';
import { AppShell } from '../components/app-shell';
import './style.css';

export const metadata = { title: 'StockTokenDesk | Onchain equity workspace' };

export default function Layout({ children }: { children: ReactNode }) {
  return <html lang="en" data-scroll-behavior="smooth"><body><AppShell><Provider>{children}</Provider></AppShell></body></html>;
}
