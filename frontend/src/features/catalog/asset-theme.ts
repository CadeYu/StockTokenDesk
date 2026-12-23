import type { Candidate } from './api';

export type AssetMotif = 'APPLE_DEVICES' | 'ROBLOX_WORLDS' | 'TAKE_TWO_STUDIOS' | 'GENERIC_MARKET';
export type ContrastMode = 'DARK' | 'LIGHT';

export interface AssetTheme {
  id: string;
  primaryColor: string;
  accentColor: string;
  backgroundColor: string;
  panelColor: string;
  borderColor: string;
  textColor: string;
  mutedColor: string;
  contrastMode: ContrastMode;
}

export interface AssetVisual {
  chainId: number;
  contractAddress: string;
  ticker: string;
  companyName: string;
  exchange: string;
  sector: string;
  summary: string;
  motif: AssetMotif;
  logoSrc: string | null;
  theme: AssetTheme;
  filingLabel: string;
  observedAt: string | null;
  qualityStatus: 'VERIFIED' | 'FALLBACK';
  sourceName: string;
  sourceUrl: string | null;
  reviewStatus: 'DRAFT' | 'APPROVED' | 'REJECTED' | 'RETIRED';
  reviewedAt: string | null;
  reviewedBy: string | null;
}

const FALLBACK_THEMES: AssetTheme[] = [
  { id: 'generic-blue', primaryColor: '#b8d8ff', accentColor: '#7dd3fc', backgroundColor: '#0b1220', panelColor: 'rgba(15, 27, 46, 0.84)', borderColor: 'rgba(184, 216, 255, 0.23)', textColor: '#edf5ff', mutedColor: '#9eb1c8', contrastMode: 'DARK' },
  { id: 'generic-violet', primaryColor: '#d8b4fe', accentColor: '#a78bfa', backgroundColor: '#160f2d', panelColor: 'rgba(36, 24, 70, 0.84)', borderColor: 'rgba(216, 180, 254, 0.24)', textColor: '#f5efff', mutedColor: '#b9a9d1', contrastMode: 'DARK' },
  { id: 'generic-teal', primaryColor: '#99f6e4', accentColor: '#2dd4bf', backgroundColor: '#071d1c', panelColor: 'rgba(11, 45, 43, 0.84)', borderColor: 'rgba(153, 246, 228, 0.23)', textColor: '#e8fffb', mutedColor: '#9bc8c1', contrastMode: 'DARK' },
  { id: 'generic-amber', primaryColor: '#fde68a', accentColor: '#fbbf24', backgroundColor: '#21180a', panelColor: 'rgba(60, 43, 14, 0.84)', borderColor: 'rgba(253, 230, 138, 0.24)', textColor: '#fff9e6', mutedColor: '#d3bd82', contrastMode: 'DARK' },
  { id: 'generic-rose', primaryColor: '#fecdd3', accentColor: '#fb7185', backgroundColor: '#260f18', panelColor: 'rgba(62, 24, 36, 0.84)', borderColor: 'rgba(254, 205, 211, 0.24)', textColor: '#fff1f3', mutedColor: '#d6a8af', contrastMode: 'DARK' },
  { id: 'generic-slate', primaryColor: '#cbd5e1', accentColor: '#94a3b8', backgroundColor: '#111827', panelColor: 'rgba(31, 41, 55, 0.86)', borderColor: 'rgba(203, 213, 225, 0.22)', textColor: '#f8fafc', mutedColor: '#a8b4c5', contrastMode: 'DARK' }
];

function fallbackTheme(token: Candidate): AssetTheme {
  const identity = `${token.chainId}:${token.contractAddress.toLowerCase()}`;
  let hash = 2166136261;
  for (let index = 0; index < identity.length; index += 1) {
    hash ^= identity.charCodeAt(index);
    hash = Math.imul(hash, 16777619);
  }
  return FALLBACK_THEMES[(hash >>> 0) % FALLBACK_THEMES.length];
}

export function fallbackAssetVisual(token: Candidate): AssetVisual {
  return {
    chainId: token.chainId,
    contractAddress: token.contractAddress,
    ticker: token.ticker,
    companyName: 'Underlying company context unavailable',
    exchange: 'Exchange unavailable',
    sector: 'Asset context pending',
    summary: 'This market page is showing verified token identity while company context is being reviewed.',
    motif: 'GENERIC_MARKET',
    logoSrc: null,
    filingLabel: 'Latest filing data is not connected',
    observedAt: null,
    qualityStatus: 'FALLBACK',
    sourceName: 'StockTokenDesk fallback',
    sourceUrl: null,
    reviewStatus: 'RETIRED',
    reviewedAt: null,
    reviewedBy: null,
    theme: fallbackTheme(token)
  };
}
