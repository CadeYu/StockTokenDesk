'use client';

import type { CSSProperties, ReactNode } from 'react';
import { useQuery } from '@tanstack/react-query';
import { readAssetHomepage, type AssetHomepageContext, type Candidate, type CompanyProfileObservation, type FinancialMetricObservation, type FundIdentityPresentation, type FinancialDisplayStatus } from './api';
import { fallbackAssetVisual, type AssetVisual } from './asset-theme';
import './asset-overview.css';

type ThemeStyle = CSSProperties & Record<`--${string}`, string>;

function themeStyle(visual: AssetVisual): ThemeStyle {
  return {
    '--asset-primary': visual.theme.primaryColor,
    '--asset-accent': visual.theme.accentColor,
    '--asset-background': visual.theme.backgroundColor,
    '--asset-panel': visual.theme.panelColor,
    '--asset-border': visual.theme.borderColor,
    '--asset-text': visual.theme.textColor,
    '--asset-muted': visual.theme.mutedColor
  };
}

function AssetIdentity({ token, visual, profile }: {
  token: Candidate;
  visual: AssetVisual;
  profile: CompanyProfileObservation | undefined;
}) {
  const companyName = profile?.displayName ?? visual.companyName;
  const exchange = visual.exchange === 'Exchange unavailable' || visual.exchange.includes(':')
    ? visual.exchange : `${visual.exchange}: ${token.ticker}`;
  return <div className="asset-identity">
    <div className="asset-brand-mark" aria-label={`${token.ticker} asset mark`}>
      {visual.logoSrc ? <img src={visual.logoSrc} alt="" /> : <span>{token.ticker.slice(0, 1)}</span>}
    </div>
    <div>
      <p className="asset-eyebrow">MARKETS / ROBINHOOD CHAIN / ASSET OVERVIEW</p>
      <h1>{token.ticker} <span>/ RHJ</span></h1>
      <p className="asset-subtitle">{companyName} · {exchange} · Robinhood Stock Token</p>
    </div>
  </div>;
}

function formatObservedDate(observedAt: string | null): string {
  return observedAt ? formatUtc(observedAt) + ' UTC' : 'Not available';
}

function AssetFacts({ token, observedDate, visual, profile, sec }: {
  sec: AssetHomepageContext['secCompany'];
  token: Candidate;
  observedDate: string | null;
  visual: AssetVisual;
  profile: CompanyProfileObservation | undefined;
}) {
  const profileAvailable = profile?.qualityStatus !== 'UNAVAILABLE';
  const companyName = profile?.displayName ?? visual.companyName;
  const exchange = sec?.exchange ?? profile?.exchange ?? visual.exchange;
  return <section className="asset-card asset-facts" aria-labelledby="asset-facts-title">
    <div className="section-kicker">01 / REAL-WORLD CONTEXT</div>
    <h2 id="asset-facts-title">What this token represents</h2>
    <p>{visual.summary}</p>
    {profile && !profileAvailable && <p className="fact-state" role="status">Company profile is not available for this token. The page is showing verified token identity and presentation context only.</p>}
    <dl>
      <div><dt>Underlying security</dt><dd>{companyName}</dd></div>
      <div><dt>Legal entity</dt><dd>{profile?.legalName ?? 'Not available'}</dd></div>
      <div><dt>Exchange</dt><dd>{exchange}</dd></div>
      {sec?.sic ? <>
        <div><dt>SIC division</dt><dd>{sec.sector ?? 'Unclassified'}</dd></div>
        <div><dt>SEC industry</dt><dd>{sec.sic} · {sec.industry ?? 'Not specified'}</dd></div>
      </> : <div><dt>Sector / industry</dt><dd>{profile?.sector ?? visual.sector}{profile?.industry ? ` · ${profile.industry}` : ''}</dd></div>}
      <div><dt>Token standard</dt><dd>RHJ Stock Token</dd></div>
      <div><dt>Directory snapshot</dt><dd>{observedDate ?? 'Not available'}</dd></div>
      <div><dt>Company profile observed</dt><dd>{formatObservedDate(profile?.observedAt ?? null)}</dd></div>
    </dl>
    {sec && <p className="fact-source">Exchange from SEC submissions.{sec.sic && ' Industry from SEC. Division derived from SIC.'}</p>}
    {profile && profileAvailable && <p className="fact-source">Source: {profile?.source ?? 'Not specified'} · Quality: {profile?.qualityStatus}</p>}
  </section>;
}

function formatUtc(occurredAt: string): string {
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
    timeZone: 'UTC'
  }).format(new Date(occurredAt));
}

function FundIdentityCard({ identity }: { identity: FundIdentityPresentation | null }) {
  if (!identity) return null;
  return <section className="asset-card fund-identity-card" aria-labelledby="fund-identity-title">
    <div className="section-kicker">02 / FUND INTELLIGENCE</div>
    <h2 id="fund-identity-title">SEC fund identity</h2>
    <p>{identity.reason}</p>
    <dl>
      <div><dt>Ticker</dt><dd>{identity.ticker}</dd></div>
      <div><dt>Registrant CIK</dt><dd>{identity.registrantCik}</dd></div>
      <div><dt>Series ID</dt><dd>{identity.seriesId}</dd></div>
      <div><dt>Class ID</dt><dd>{identity.classId}</dd></div>
      <div><dt>Evidence status</dt><dd><span className={`status-${identity.displayStatus.toLowerCase()}`}>{identity.displayStatus.replace('_', ' ')}</span></dd></div>
      <div><dt>Observed</dt><dd>{formatObservedDate(identity.observedAt)}</dd></div>
    </dl>
    <p className="fact-source">Source: {identity.sourceName} · This evidence does not infer fund name, manager, index, holdings, or branding.</p>
  </section>;
}

function FilingCard({ context }: { context: AssetHomepageContext }) {
  const company = context.secCompany;
  const stale = context.filingStatus.status === 'STALE';
  return <section className="asset-card filing-card" aria-labelledby="filing-title">
    <div className="section-kicker">02 / COMPANY INTELLIGENCE</div>
    <h2 id="filing-title">{stale ? 'Saved filings' : 'Latest filing'}</h2>
    <p className="fact-source">Most recent periodic and current reports, including amendments.</p>
    {stale && <p className="filing-state" role="status">Snapshot needs refresh. Newer filings may exist.</p>}
    {!company && <p className="filing-state" role="status">No confirmed filing is available for this token.</p>}
    {company && <>
      <p className="fact-source">SEC EDGAR · CIK {company.cik}</p>
      {!company.reports.length && <p className="filing-state">No periodic or current report in recent SEC submissions.</p>}
      {company.reports.map(report => {
        const current = /^(6|8)-K/.test(report.form);
        return <article className="filing-details" key={report.accession}>
          <span className="status-dot" aria-hidden="true" />
          <div>
            <strong>Form {report.form}</strong>
            <p>{current ? 'Current report' : 'Periodic report'}</p>
            <p>Filed {report.filed}</p>
            {report.periodEnd && !current && <p>Period ended {report.periodEnd}</p>}
            <p>Accepted {formatUtc(report.acceptedAt)} UTC</p>
            <a href={report.sourceUrl} target="_blank" rel="noopener noreferrer">Open SEC filing ↗</a>
          </div>
        </article>;
      })}
      <p className="fact-source"><a href={company.sourceUrl} target="_blank" rel="noopener noreferrer">SEC submissions ↗</a>
        <br />Checked {formatObservedDate(company.observedAt)}</p>
      {company.website && <a href={company.website} target="_blank" rel="noopener noreferrer">Issuer website ↗</a>}
    </>}
  </section>;
}

function metricLabel(metric: FinancialMetricObservation['metric']): string {
  return metric === 'NET_INCOME' ? 'Net income' : metric === 'OPERATING_MARGIN' ? 'Operating margin' : metric === 'EPS' ? 'EPS' : 'Revenue';
}

function formatMetricValue(item: FinancialMetricObservation): string {
  const number = Number(item.value);
  if (!Number.isFinite(number)) return `${item.value} ${item.unit}`;
  if (item.unit === 'USD' && Math.abs(number) >= 1_000_000) {
    return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', notation: 'compact', maximumFractionDigits: 2 }).format(number);
  }
  if (item.unit === '%') return `${number.toFixed(2)}%`;
  if (item.unit === 'USD/shares') return `$${number.toFixed(2)}`;
  return `${item.value} ${item.unit}`;
}

const financialStatusLabels: Record<FinancialDisplayStatus, string> = {
  ISSUER_REVIEW_REQUIRED: 'Review required',
  AVAILABLE: 'Confirmed',
  NOT_YET_AVAILABLE: 'Not available yet',
  SOURCE_UNSUPPORTED: 'Source mapping limit',
  FUND_PROFILE_REVIEW_REQUIRED: 'Review required',
  NOT_APPLICABLE_TO_FUND: 'Fund profile',
  DATA_STALE: 'Needs refresh'
};

function FinancialMetricsCard({ context }: { context: AssetHomepageContext }) {
  const metrics = context.financialMetrics;
  const presentation = context.financialPresentation;
  const latestPeriod = metrics.reduce((latest, item) => item.periodEnd && (!latest || item.periodEnd > latest) ? item.periodEnd : latest, null as string | null);
  const latestMetrics = presentation.displayStatus === 'AVAILABLE'
    ? metrics.filter(item => item.periodEnd === latestPeriod)
    : [];
  const reportPeriod = latestMetrics[0];
  return <section className="asset-card financial-metrics-card" aria-labelledby="financial-metrics-title">
    <div className="section-kicker">03 / FINANCIAL CONTEXT</div>
    <h2 id="financial-metrics-title">{presentation.title}</h2>
    {latestMetrics.length === 0 && <div className={`financial-empty financial-empty-${presentation.displayStatus.toLowerCase()}`} role="status">
      <span className="financial-empty-label">{financialStatusLabels[presentation.displayStatus]}</span>
      <p>{presentation.reason}</p>
      <p className="fact-source">Source: {presentation.source}{presentation.observedAt ? ` · Checked ${formatObservedDate(presentation.observedAt)}` : ''}</p>
    </div>}
    {latestMetrics.length > 0 && <>
      <p className="financial-metrics-period">{reportPeriod?.fiscalPeriod ?? 'Reported period'} · Period ended {reportPeriod?.periodEnd ?? 'Not available'}</p>
      <dl>{latestMetrics.map(item => <div key={`${item.metric}-${item.periodEnd ?? 'unknown'}`}><dt>{metricLabel(item.metric)}</dt><dd>{formatMetricValue(item)} <small>{item.sourceType === 'DERIVED' ? 'derived' : 'reported'}</small></dd></div>)}</dl>
      <p className="fact-source">Source: {reportPeriod?.source ?? 'SEC Company Facts'} · Reported values and derived values are labeled in the data contract.</p>
    </>}
  </section>;
}

function HomepageStatusRail({ context }: { context: AssetHomepageContext }) {
  const statuses = [
    ['Security mapping', context.underlyingSecurity],
    ['Brand presentation', context.presentationStatus],
    ['Company profile', context.companyProfileStatus],
    ['Financial data', context.financialMetricsStatus],
    ['Pool discovery', context.poolDiscoveryStatus],
    ['Trading entry', context.tradingCapabilityStatus]
  ] as const;
  return <section className="homepage-status-rail" aria-label="Asset data status">
    <div><span className="section-kicker">DATA STATUS</span><strong>{context.dataQuality.status.replace('_', ' ')}</strong><p>{context.dataQuality.reason}</p></div>
    <ul>{statuses.map(([label, status]) => <li key={label}><span>{label}</span><strong className={`status-${status.status.toLowerCase()}`}>{status.status.replace('_', ' ')}</strong></li>)}</ul>
  </section>;
}

function MarketBridge({ token, securityStatus }: { token: Candidate; securityStatus: string }) {
  return <section className="asset-card market-bridge" aria-labelledby="bridge-title">
    <div>
      <div className="section-kicker">03 / TOKENIZED MARKET</div>
      <h2 id="bridge-title">Underlying ↔ RHJ token</h2>
      <p>Keep the real-world reference and the on-chain instrument separate. Execution, pool quotes, and block observations appear below.</p>
    </div>
    <dl>
      <div><dt>Token ticker</dt><dd>{token.ticker}</dd></div>
      <div><dt>RHJ UID</dt><dd>{token.rhjUid}</dd></div>
      <div><dt>Security mapping</dt><dd>{securityStatus.replace('_', ' ')}</dd></div>
    </dl>
  </section>;
}

export function AssetOverview({ token, observedDate, children }: { token: Candidate; observedDate: string | null; children: ReactNode }) {
  const homepage = useQuery({
    queryKey: ['asset-homepage', token.chainId, token.contractAddress],
    queryFn: ({signal}) => readAssetHomepage(token.chainId, token.contractAddress, signal),
    refetchOnWindowFocus: false
  });
  const context = homepage.data;
  const sceneSrc = context?.issuerIdentityConflict ? null : context?.editorialSceneSrc;
  const visual: AssetVisual = context?.presentation ?? fallbackAssetVisual(token);
  const sec = context?.secCompany;
  const fund = context?.fundIdentity;
  const companyProfile = context?.companyProfile;
  const sector = sec?.sector ?? (fund?.qualityStatus === 'VERIFIED' ? 'Fund' : companyProfile?.sector);
  const enrichedVisual = {
    ...visual,
    exchange: sec?.exchange ?? companyProfile?.exchange ?? visual.exchange,
    sector: sector ?? (sec ? 'SIC unavailable' : visual.sector),
    summary: visual.motif === 'WEB_LOGO'
      ? `${token.ticker} is a Robinhood Stock Token issued by Robinhood Assets (Jersey) Limited.`
      : visual.summary
  };
  return <div className={`asset-overview motif-${visual.motif.toLowerCase()}`} style={themeStyle(visual)}>
    <div className="asset-backdrop" aria-hidden="true">
      {visual.motif === 'APPLE_DEVICES' && <img className="asset-backdrop-art" src="/assets/apple-backdrop.svg" alt="" />}
      {!sceneSrc && <div className="asset-motif-shape" />}
    </div>
    <div className="asset-overview-content">
      <header className="asset-hero">
        <AssetIdentity token={token} visual={enrichedVisual} profile={companyProfile} />
        <div className="asset-hero-aside">
          {sceneSrc && <img className="asset-editorial-scene" data-contrast={visual.theme.contrastMode} src={sceneSrc} alt="" />}
          <div className="asset-hero-meta">
            <span className="asset-chip">{enrichedVisual.sector}</span>
            <span className="asset-chip asset-chip-muted">Chain {token.chainId}</span>
          </div>
        </div>
      </header>
      {homepage.isPending && <p className="asset-presentation-state" role="status">Loading asset homepage…</p>}
      {homepage.isError && <p className="asset-presentation-state" role="alert">Asset homepage unavailable. Showing verified token identity only.</p>}
      <div className="asset-overview-grid">
        <AssetFacts sec={sec} token={token} observedDate={observedDate} visual={enrichedVisual} profile={companyProfile} />
        <FundIdentityCard identity={context?.fundIdentity ?? null} />
        {context && !fund && !context.issuerIdentityConflict && <FilingCard context={context} />}
        {context && <FinancialMetricsCard context={context} />}
      </div>
      {context && <HomepageStatusRail context={context} />}
      <MarketBridge token={token} securityStatus={context?.underlyingSecurity.status ?? 'REVIEW_REQUIRED'} />
      {children}
    </div>
  </div>;
}
