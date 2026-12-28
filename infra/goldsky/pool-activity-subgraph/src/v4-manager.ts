import { Initialize, Swap as SwapEvent } from "../generated/V4PoolManager/PoolManager";
import { Pool, Swap } from "../generated/schema";
import { absolute, asBytes, isUsdgPair, USDG } from "./constants";

export function handleInitialize(event: Initialize): void {
  if (!isUsdgPair(event.params.currency0, event.params.currency1)) {
    return;
  }

  let pool = new Pool(event.params.id.toHexString());
  pool.poolId = event.params.id.toHexString();
  pool.protocol = "V4";
  pool.token0 = asBytes(event.params.currency0);
  pool.token1 = asBytes(event.params.currency1);
  pool.settlementToken = asBytes(event.params.currency0.equals(USDG) ? event.params.currency0 : event.params.currency1);
  pool.createdAtBlock = event.block.number;
  pool.createdAt = event.block.timestamp;
  pool.save();
}

export function handleSwap(event: SwapEvent): void {
  let pool = Pool.load(event.params.id.toHexString());
  if (pool == null) {
    return;
  }

  let settlementAmount = pool.token0.equals(USDG) ? absolute(event.params.amount0) : absolute(event.params.amount1);
  let swap = new Swap(event.transaction.hash.toHex() + "-" + event.logIndex.toString());
  swap.poolId = pool.poolId;
  swap.protocol = "V4";
  swap.timestamp = event.block.timestamp;
  swap.blockNumber = event.block.number;
  swap.settlementAmountRaw = settlementAmount;
  swap.save();
}
