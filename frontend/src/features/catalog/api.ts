export interface Candidate {
  chainId: number;
  contractAddress: string;
  rhjUid: string;
  ticker: string;
  tokenName: string;
  mappingStatus: 'VERIFIED' | 'REVIEW_REQUIRED' | 'UNAVAILABLE';
}
export interface CatalogResult {
  status: 'FOUND' | 'NO_MATCH' | 'NO_SNAPSHOT';
  observedDate: string | null;
  candidates: Candidate[];
}
export const tokenAddress = /^0x[0-9a-f]{40}$/i;
function isCandidate(value: unknown): value is Candidate {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return Number.isSafeInteger(item.chainId) && Number(item.chainId) > 0 &&
    typeof item.contractAddress === 'string' && tokenAddress.test(item.contractAddress) &&
    typeof item.rhjUid === 'string' && typeof item.ticker === 'string' &&
    typeof item.tokenName === 'string' && ['VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE'].includes(item.mappingStatus as string);
}
export async function readCatalog(path: string, signal: AbortSignal): Promise<CatalogResult> {
  const response = await fetch(`/api/catalog${path}`, { signal, cache: 'no-store' });
  if (!response.ok && response.status !== 404) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Catalog unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data = await response.json();
  if (!data || !['FOUND','NO_MATCH','NO_SNAPSHOT'].includes(data.status) ||
      !Array.isArray(data.candidates) || !data.candidates.every(isCandidate) ||
      (data.status === 'FOUND') !== (data.candidates.length > 0) ||
      (response.status === 404 && data.status !== 'NO_MATCH') ||
      (data.status === 'NO_SNAPSHOT' ? data.observedDate !== null : !/^\d{4}-\d{2}-\d{2}$/.test(data.observedDate))) {
    throw new Error('Invalid catalog response.');
  }
  return data;
}


const motifIdentifier = /^[A-Z][A-Z0-9_]{0,63}$/;
const contrastModes = ['DARK', 'LIGHT'] as const;
export type AssetPresentation = import('./asset-theme').AssetVisual;

function isAssetPresentation(value: unknown): value is AssetPresentation {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  const theme = item.theme;
  if (!theme || typeof theme !== 'object') return false;
  const colors = theme as Record<string, unknown>;
  return Number.isSafeInteger(item.chainId) && typeof item.contractAddress === 'string' && tokenAddress.test(item.contractAddress) &&
    typeof item.ticker === 'string' && typeof item.companyName === 'string' && typeof item.exchange === 'string' &&
    typeof item.sector === 'string' && typeof item.summary === 'string' && typeof item.motif === 'string' && motifIdentifier.test(item.motif) &&
    (item.logoSrc === null || typeof item.logoSrc === 'string') && typeof item.filingLabel === 'string' &&
    (item.observedAt === null || typeof item.observedAt === 'string') && (item.qualityStatus === 'VERIFIED' || item.qualityStatus === 'FALLBACK') &&
    typeof item.sourceName === 'string' && (item.sourceUrl === null || typeof item.sourceUrl === 'string') &&
    ['DRAFT', 'APPROVED', 'REJECTED', 'RETIRED'].includes(item.reviewStatus as string) &&
    (item.reviewedAt === null || typeof item.reviewedAt === 'string') &&
    (item.reviewedBy === null || typeof item.reviewedBy === 'string') &&
    typeof colors.id === 'string' && typeof colors.primaryColor === 'string' && typeof colors.accentColor === 'string' &&
    typeof colors.backgroundColor === 'string' && typeof colors.panelColor === 'string' && typeof colors.borderColor === 'string' &&
    typeof colors.textColor === 'string' && typeof colors.mutedColor === 'string' && contrastModes.includes(colors.contrastMode as typeof contrastModes[number]);
}

export async function readAssetPresentation(chainId: number, address: string, signal: AbortSignal): Promise<AssetPresentation> {
  const response = await fetch(`/api/catalog/${chainId}/${address}/presentation`, { signal, cache: 'no-store' });
  if (!response.ok) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Asset presentation unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data: unknown = await response.json();
  if (!isAssetPresentation(data) || data.chainId !== chainId || data.contractAddress.toLowerCase() !== address.toLowerCase()) {
    throw new Error('Invalid asset presentation response.');
  }
  return data;
}


export interface CompanyProfileObservation {
  chainId: number;
  contractAddress: string;
  displayName: string | null;
  legalName: string | null;
  ticker: string;
  exchange: string | null;
  sector: string | null;
  industry: string | null;
  website: string | null;
  source: string | null;
  sourceUrl: string | null;
  observedAt: string | null;
  qualityStatus: 'CURATED' | 'VERIFIED' | 'UNAVAILABLE';
}

function isCompanyProfileObservation(value: unknown): value is CompanyProfileObservation {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return Number.isSafeInteger(item.chainId) && Number(item.chainId) > 0 &&
    typeof item.contractAddress === 'string' && tokenAddress.test(item.contractAddress) &&
    (item.displayName === null || typeof item.displayName === 'string') &&
    (item.legalName === null || typeof item.legalName === 'string') &&
    typeof item.ticker === 'string' &&
    (item.exchange === null || typeof item.exchange === 'string') &&
    (item.sector === null || typeof item.sector === 'string') &&
    (item.industry === null || typeof item.industry === 'string') &&
    (item.website === null || typeof item.website === 'string') &&
    (item.source === null || typeof item.source === 'string') &&
    (item.sourceUrl === null || typeof item.sourceUrl === 'string') &&
    (item.observedAt === null || typeof item.observedAt === 'string') &&
    ['CURATED', 'VERIFIED', 'UNAVAILABLE'].includes(item.qualityStatus as string);
}

export async function readCompanyProfile(chainId: number, address: string, signal: AbortSignal): Promise<CompanyProfileObservation> {
  const response = await fetch(`/api/catalog/${chainId}/${address}/company-profile`, { signal, cache: 'no-store' });
  if (!response.ok) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Company profile unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data: unknown = await response.json();
  if (!isCompanyProfileObservation(data) || data.chainId !== chainId || data.contractAddress.toLowerCase() !== address.toLowerCase()) {
    throw new Error('Invalid company profile response.');
  }
  return data;
}

export interface FinancialMetricObservation {
  chainId: number;
  contractAddress: string;
  metric: 'REVENUE' | 'NET_INCOME' | 'EPS' | 'OPERATING_MARGIN';
  value: string;
  unit: string;
  periodStart: string | null;
  periodEnd: string | null;
  fiscalPeriod: string | null;
  source: string;
  sourceType: 'REPORTED' | 'DERIVED';
  rawFactName: string | null;
  accessionNumber: string | null;
  sourceUrl: string | null;
  observedAt: string | null;
  qualityStatus: 'VERIFIED' | 'UNAVAILABLE';
}

function isFinancialMetricObservation(value: unknown): value is FinancialMetricObservation {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return Number.isSafeInteger(item.chainId) && Number(item.chainId) > 0 &&
    typeof item.contractAddress === 'string' && tokenAddress.test(item.contractAddress) &&
    ['REVENUE', 'NET_INCOME', 'EPS', 'OPERATING_MARGIN'].includes(item.metric as string) &&
    typeof item.value === 'string' && typeof item.unit === 'string' &&
    (item.periodStart === null || typeof item.periodStart === 'string') &&
    (item.periodEnd === null || typeof item.periodEnd === 'string') &&
    (item.fiscalPeriod === null || typeof item.fiscalPeriod === 'string') &&
    typeof item.source === 'string' &&
    ['REPORTED', 'DERIVED'].includes(item.sourceType as string) &&
    (item.rawFactName === null || typeof item.rawFactName === 'string') &&
    (item.accessionNumber === null || typeof item.accessionNumber === 'string') &&
    (item.sourceUrl === null || typeof item.sourceUrl === 'string') &&
    (item.observedAt === null || typeof item.observedAt === 'string') &&
    ['VERIFIED', 'UNAVAILABLE'].includes(item.qualityStatus as string);
}

export async function readFinancialMetrics(chainId: number, address: string, signal: AbortSignal): Promise<FinancialMetricObservation[]> {
  const response = await fetch(`/api/catalog/${chainId}/${address}/financial-metrics`, { signal, cache: 'no-store' });
  if (!response.ok) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Financial metrics unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data: unknown = await response.json();
  if (!Array.isArray(data) || !data.every(isFinancialMetricObservation)) {
    throw new Error('Invalid financial metrics response.');
  }
  return data;
}

export type AssetHomepageStatus = 'VERIFIED' | 'CURATED' | 'FALLBACK' | 'AVAILABLE' | 'UNAVAILABLE' | 'REVIEW_REQUIRED' | 'STALE';

export interface AssetHomepageSectionStatus {
  status: AssetHomepageStatus;
  source: string | null;
  sourceUrl: string | null;
  observedAt: string | null;
  reason: string;
}

export interface AssetHomepageDataQuality {
  status: AssetHomepageStatus;
  reason: string;
}

export interface FundIdentityPresentation {
  ticker: string;
  registrantCik: string;
  seriesId: string;
  classId: string;
  sourceName: string;
  sourceUrl: string;
  observedAt: string | null;
  qualityStatus: 'VERIFIED' | 'REVIEW_REQUIRED' | 'UNAVAILABLE';
  displayStatus: AssetHomepageStatus;
  reason: string;
}

function isFundIdentityPresentation(value: unknown): value is FundIdentityPresentation {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return typeof item.ticker === 'string' && typeof item.registrantCik === 'string' &&
    typeof item.seriesId === 'string' && typeof item.classId === 'string' &&
    typeof item.sourceName === 'string' && typeof item.sourceUrl === 'string' &&
    (item.observedAt === null || typeof item.observedAt === 'string') &&
    ['VERIFIED', 'REVIEW_REQUIRED', 'UNAVAILABLE'].includes(item.qualityStatus as string) &&
    homepageStatuses.includes(item.displayStatus as AssetHomepageStatus) && typeof item.reason === 'string';
}

export type FinancialDisplayStatus =
  'AVAILABLE' | 'NOT_YET_AVAILABLE' | 'SOURCE_UNSUPPORTED' | 'ISSUER_REVIEW_REQUIRED' |
  'FUND_PROFILE_REVIEW_REQUIRED' | 'NOT_APPLICABLE_TO_FUND' | 'DATA_STALE';

export interface FinancialPresentation {
  displayStatus: FinancialDisplayStatus;
  title: string;
  reason: string;
  source: string;
  sourceUrl: string | null;
  observedAt: string | null;
}

function isFinancialPresentation(value: unknown): value is FinancialPresentation {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return ['AVAILABLE', 'NOT_YET_AVAILABLE', 'SOURCE_UNSUPPORTED', 'ISSUER_REVIEW_REQUIRED', 'FUND_PROFILE_REVIEW_REQUIRED', 'NOT_APPLICABLE_TO_FUND', 'DATA_STALE'].includes(item.displayStatus as string) &&
    typeof item.title === 'string' && typeof item.reason === 'string' && typeof item.source === 'string' &&
    (item.sourceUrl === null || typeof item.sourceUrl === 'string') &&
    (item.observedAt === null || typeof item.observedAt === 'string');
}

interface SecReport {
  form: string;
  filed: string;
  periodEnd: string | null;
  acceptedAt: string;
  accession: string;
  sourceUrl: string;
}

interface SecCompany {
  cik: string;
  exchange: string;
  sic: string | null;
  sector: string | null;
  industry: string | null;
  website: string | null;
  observedAt: string;
  sourceUrl: string;
  reports: SecReport[];
}

function isSecCompany(value: unknown): value is SecCompany {
  if (!value || typeof value !== 'object') return false;
  const data = value as Record<string, unknown>;
  const date = (input: unknown) => typeof input === 'string' && Number.isFinite(Date.parse(input));
  return typeof data.cik === 'string' && /^\d{10}$/.test(data.cik) && typeof data.exchange === 'string' &&
    [data.sic, data.sector, data.industry].every(field => field === null || typeof field === 'string') &&
    (data.website === null || (typeof data.website === 'string' && data.website.startsWith('https://'))) &&
    data.sourceUrl === `https://data.sec.gov/submissions/CIK${data.cik}.json` && date(data.observedAt) &&
    Array.isArray(data.reports) && data.reports.every(report => report && typeof report.form === 'string' &&
      date(report.filed) && (report.periodEnd === null || date(report.periodEnd)) && date(report.acceptedAt) &&
      typeof report.accession === 'string' && /^\d{10}-\d{2}-\d{6}$/.test(report.accession) &&
      report.sourceUrl === `https://www.sec.gov/Archives/edgar/data/${Number(data.cik)}/${report.accession.replaceAll('-', '')}/${report.accession}-index.html`);
}

export interface AssetHomepageContext {
  secCompany?: SecCompany | null;
  issuerIdentityConflict: boolean;
  editorialSceneSrc?: string | null;
  token: Candidate;
  presentation: AssetPresentation;
  companyProfile: CompanyProfileObservation;
  fundIdentity: FundIdentityPresentation | null;
  financialMetrics: FinancialMetricObservation[];
  financialPresentation: FinancialPresentation;
  underlyingSecurity: AssetHomepageSectionStatus;
  presentationStatus: AssetHomepageSectionStatus;
  companyProfileStatus: AssetHomepageSectionStatus;
  financialMetricsStatus: AssetHomepageSectionStatus;
  filingStatus: AssetHomepageSectionStatus;
  poolDiscoveryStatus: AssetHomepageSectionStatus;
  tradingCapabilityStatus: AssetHomepageSectionStatus;
  dataQuality: AssetHomepageDataQuality;
}

const homepageStatuses: AssetHomepageStatus[] = ['VERIFIED', 'CURATED', 'FALLBACK', 'AVAILABLE', 'UNAVAILABLE', 'REVIEW_REQUIRED', 'STALE'];

function isHomepageSectionStatus(value: unknown): value is AssetHomepageSectionStatus {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  return homepageStatuses.includes(item.status as AssetHomepageStatus) &&
    (item.source === null || typeof item.source === 'string') &&
    (item.sourceUrl === null || typeof item.sourceUrl === 'string') &&
    (item.observedAt === null || typeof item.observedAt === 'string') &&
    typeof item.reason === 'string';
}

function isAssetHomepageContext(value: unknown): value is AssetHomepageContext {
  if (!value || typeof value !== 'object') return false;
  const item = value as Record<string, unknown>;
  const dataQuality = item.dataQuality;
  return typeof item.issuerIdentityConflict === 'boolean' && isCandidate(item.token) && isAssetPresentation(item.presentation) &&
    (item.editorialSceneSrc == null || (typeof item.editorialSceneSrc === 'string' && /^\/assets\/scenes\/[a-z0-9-]+\.svg$/.test(item.editorialSceneSrc))) &&
    (item.secCompany == null || isSecCompany(item.secCompany)) && isCompanyProfileObservation(item.companyProfile) &&
    (item.fundIdentity === null || isFundIdentityPresentation(item.fundIdentity)) && Array.isArray(item.financialMetrics) &&
    item.financialMetrics.every(isFinancialMetricObservation) && isFinancialPresentation(item.financialPresentation) &&
    isHomepageSectionStatus(item.underlyingSecurity) && isHomepageSectionStatus(item.presentationStatus) &&
    isHomepageSectionStatus(item.companyProfileStatus) && isHomepageSectionStatus(item.financialMetricsStatus) &&
    isHomepageSectionStatus(item.filingStatus) && isHomepageSectionStatus(item.poolDiscoveryStatus) &&
    isHomepageSectionStatus(item.tradingCapabilityStatus) && !!dataQuality && typeof dataQuality === 'object' &&
    homepageStatuses.includes((dataQuality as Record<string, unknown>).status as AssetHomepageStatus) &&
    typeof (dataQuality as Record<string, unknown>).reason === 'string';
}

export async function readAssetHomepage(chainId: number, address: string, signal: AbortSignal): Promise<AssetHomepageContext> {
  const response = await fetch(`/api/catalog/${chainId}/${address}/homepage`, { signal, cache: 'no-store' });
  if (!response.ok) {
    const id = response.headers.get('X-Request-Id');
    throw new Error(`Asset homepage unavailable (HTTP ${response.status}).${id ? ` Request ID: ${id}` : ''}`);
  }
  const data: unknown = await response.json();
  if (!isAssetHomepageContext(data) || data.token.chainId !== chainId ||
      data.token.contractAddress.toLowerCase() !== address.toLowerCase()) {
    throw new Error('Invalid asset homepage response.');
  }
  return data;
}
