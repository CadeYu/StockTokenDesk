import { PoolCreated } from "../generated/V3Factory/UniswapV3Factory";
import { V3Pool } from "../generated/templates";
import { Pool } from "../generated/schema";
import { asBytes, isUsdgPair, USDG } from "./constants";

export function handlePoolCreated(event: PoolCreated): void {
  if (!isUsdgPair(event.params.token0, event.params.token1)) {
    return;
  }

  let pool = new Pool(event.params.pool.toHexString());
  pool.poolId = event.params.pool.toHexString();
  pool.protocol = "V3";
  pool.token0 = asBytes(event.params.token0);
  pool.token1 = asBytes(event.params.token1);
  pool.settlementToken = asBytes(event.params.token0.equals(USDG) ? event.params.token0 : event.params.token1);
  pool.createdAtBlock = event.block.number;
  pool.createdAt = event.block.timestamp;
  pool.save();
  V3Pool.create(event.params.pool);
}
