const actions = new Map([
  ['INSUFFICIENT_LIQUIDITY', 'Try a smaller amount or choose another pool.'],
  ['QUOTE_UNAVAILABLE_FOR_AMOUNT', 'Try a smaller amount or choose another pool.'],
  ['MINIMUM_OUTPUT_ROUNDS_TO_ZERO', 'Review the input amount and slippage.'],
  ['INVALID_AMOUNT', 'Correct the input amount before requesting a quote.'],
  ['INVALID_SLIPPAGE', 'Correct the slippage before requesting a quote.'],
  ['ACCOUNT_INELIGIBLE', 'Check eligibility before requesting another plan.'],
  ['QUOTE_BLOCK_CHANGED', 'Request a fresh plan and review its terms.'],
  ['MAINNET_PLAN_CONFLICT', 'Request a fresh plan and review its terms.'],
  ['ELIGIBILITY_UNAVAILABLE', 'Wait for eligibility checks to recover before requesting a plan.']
]);
class Problem extends Error {
  constructor(response, body) {
    const text = value => typeof value === 'string' ? value.trim() : '';
    const code = text(body?.code);
    super(code || text(body?.detail) || text(body?.reason) || `HTTP ${response.status}`);
    this.code = code;
    this.status = response.status;
    this.requestId = text(body?.requestId) || text(response.headers.get('X-Request-Id'));
  }
}
async function check(response) {
  if (!response.ok) throw new Problem(response, await response.json().catch(() => null));
  return response;
}
function describe(error, summary, action) {
  if (!(error instanceof Problem)) return `${summary} ${action}`;
  const id = error.requestId ? ` Request ID: ${error.requestId}` : '';
  return `${summary} ${error.message}. ${actions.get(error.code) || action}${id}`;
}
export {check, describe, Problem};
