import { Suspense } from 'react';
import { Directory } from '../features/catalog/directory';
export default function Page() { return <Suspense fallback={<p>Loading directory…</p>}><Directory /></Suspense>; }
