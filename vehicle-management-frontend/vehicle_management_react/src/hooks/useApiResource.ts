import { useCallback, useEffect, useState } from "react";
import { isAbortLikeError } from "@/core/api/apiError";

type ResourceState<T> = {
  scopeKey: string;
  status: "loading" | "success" | "error";
  data: T | null;
  error: unknown;
};

/** Each retry is an explicit read. Scope changes hide the previous account's data immediately. */
export function useApiResource<T>(load: (signal: AbortSignal) => Promise<T>, scopeKey: string, enabled = true) {
  const [version, setVersion] = useState(0);
  const [state, setState] = useState<ResourceState<T>>({ scopeKey, status: "loading", data: null, error: null });
  const retry = useCallback(() => setVersion((value) => value + 1), []);

  useEffect(() => {
    const controller = new AbortController();
    setState({ scopeKey, status: "loading", data: null, error: null });
    if (!enabled) return () => controller.abort();
    void load(controller.signal).then((data) => {
      if (!controller.signal.aborted) setState({ scopeKey, status: "success", data, error: null });
    }).catch((error: unknown) => {
      if (!controller.signal.aborted && !isAbortLikeError(error)) setState({ scopeKey, status: "error", data: null, error });
    });
    return () => controller.abort();
  }, [enabled, load, scopeKey, version]);

  const current = enabled && state.scopeKey === scopeKey;
  return {
    data: current ? state.data : null,
    error: current ? state.error : null,
    loading: enabled && (!current || state.status === "loading"),
    ready: current && state.status === "success",
    retry,
  };
}
