import { Swap as SwapEvent } from "../generated/templates/V3Pool/UniswapV3Pool";
import { Pool, Swap } from "../generated/schema";
import { absolute, USDG } from "./constants";
import { KNOWN_V3_SETTLEMENT_IS_CURRENCY0 } from "./known-pool-activity";

export function handleSwap(event: SwapEvent): void {
  let poolId = event.address.toHexString();
  let pool = Pool.load(poolId);
  let knownPool = KNOWN_V3_SETTLEMENT_IS_CURRENCY0.has(poolId);
  if (pool == null && !knownPool) {
    return;
  }
  let settlementIsCurrency0 = knownPool ? KNOWN_V3_SETTLEMENT_IS_CURRENCY0.get(poolId) : false;

  let settlementAmount = pool != null
    ? pool.token0.equals(USDG) ? absolute(event.params.amount0) : absolute(event.params.amount1)
    : settlementIsCurrency0 ? absolute(event.params.amount0) : absolute(event.params.amount1);
  let swap = new Swap(event.transaction.hash.toHex() + "-" + event.logIndex.toString());
  swap.poolId = event.address.toHexString();
  swap.protocol = "V3";
  swap.timestamp = event.block.timestamp;
  swap.blockNumber = event.block.number;
  swap.settlementAmountRaw = settlementAmount;
  swap.save();
}
