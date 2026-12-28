import { Address, BigInt, Bytes } from "@graphprotocol/graph-ts";

export const USDG = Address.fromString("0x5fc5360d0400a0fd4f2af552add042d716f1d168");

export function absolute(value: BigInt): BigInt {
  return value.lt(BigInt.zero()) ? value.neg() : value;
}

export function isUsdgPair(token0: Address, token1: Address): boolean {
  return token0.equals(USDG) || token1.equals(USDG);
}

export function asBytes(address: Address): Bytes {
  return Bytes.fromHexString(address.toHexString());
}
