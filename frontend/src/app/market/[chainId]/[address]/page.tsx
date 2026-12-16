import { notFound } from 'next/navigation';
import { Market } from '../../../../features/catalog/market';
import { tokenAddress } from '../../../../features/catalog/api';
export default async function Page({params}: {params: Promise<{chainId: string; address: string}>}) {
  const {chainId, address} = await params;
  if (!/^[1-9]\d*$/.test(chainId) || Number(chainId) > 2147483647 || !tokenAddress.test(address)) notFound();
  return <Market chain={chainId} address={address.toLowerCase()} />;
}
