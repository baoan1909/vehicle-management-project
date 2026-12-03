/** Refresh saved values without replacing fields edited since the supplied baseline. */
export function mergeProfileDraft<T>(draft: T, baseline: T, saved: T): T {
  if (JSON.stringify(draft) === JSON.stringify(baseline)) return saved;
  if (isRecord(draft) && isRecord(baseline) && isRecord(saved)) {
    return Object.fromEntries(Object.keys(saved).map((key) => [
      key, mergeProfileDraft(draft[key], baseline[key], saved[key]),
    ])) as T;
  }
  return draft;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}
