import { Suspense } from 'react';
import { Directory } from '../../features/catalog/directory';

export default function MarketsPage() {
  return <Suspense fallback={<p>Loading markets…</p>}><Directory /></Suspense>;
}
