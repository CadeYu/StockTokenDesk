import { Swap as SwapEvent } from "../generated/templates/V3Pool/UniswapV3Pool";
import { Pool, Swap } from "../generated/schema";
import { absolute, USDG } from "./constants";

export function handleSwap(event: SwapEvent): void {
  let pool = Pool.load(event.address.toHexString());
  if (pool == null) {
    return;
  }

  let settlementAmount = pool.token0.equals(USDG) ? absolute(event.params.amount0) : absolute(event.params.amount1);
  let swap = new Swap(event.transaction.hash.toHex() + "-" + event.logIndex.toString());
  swap.poolId = pool.poolId;
  swap.protocol = "V3";
  swap.timestamp = event.block.timestamp;
  swap.blockNumber = event.block.number;
  swap.settlementAmountRaw = settlementAmount;
  swap.save();
}
