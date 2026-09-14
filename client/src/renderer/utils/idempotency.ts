/*
 * 幂等键。下单、支付、绑定、安装、积分确认等不可重复操作必须携带，
 * 保证网络重试不会造成重复扣费或重复绑定。
 */

export function newIdempotencyKey(): string {
  return crypto.randomUUID()
}
