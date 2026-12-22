import type { ReactNode } from "react";
import { Button } from "@/components/ui/Button";
import { apiFailure } from "@/core/api/apiFailure";
import { isAbortLikeError } from "@/core/api/apiError";
import { InfoBanner } from "./InfoBanner";

type DataStateProps = {
  kind: "loading" | "empty" | "error" | "info" | "success";
  title: string;
  description?: string;
  action?: ReactNode;
  className?: string;
};

export function DataState({ kind, title, description = "", action, className }: DataStateProps) {
  const icon = kind === "loading" ? "fas fa-spinner fa-spin" : kind === "empty" ? "far fa-folder-open"
    : kind === "error" ? "fas fa-exclamation-circle" : kind === "success" ? "fas fa-check-circle" : "fas fa-info-circle";
  return (
    <div role={kind === "error" ? "alert" : "status"} aria-live={kind === "error" ? "assertive" : "polite"} aria-busy={kind === "loading" || undefined} className={className}>
      <InfoBanner
        title={title}
        description={description}
        tone={kind === "error" ? "warning" : kind === "success" ? "success" : "info"}
        icon={<i className={icon} aria-hidden="true" />}
        action={action}
        className="tw-flex-wrap"
      />
    </div>
  );
}

export function ApiErrorState({ error, fallback, onRetry, retryLabel = "Thử lại", className }: {
  error: unknown;
  fallback: string;
  /** Reads only: never pass a payment, reservation or parking mutation. */
  onRetry?: () => void;
  retryLabel?: string;
  className?: string;
}) {
  if (!error || isAbortLikeError(error)) return null;
  const failure = apiFailure(error, fallback);
  return <DataState kind="error" title={failure.title} description={failure.description} className={className}
    action={failure.retryable && onRetry ? <Button size="sm" variant="secondary" onClick={onRetry}>{retryLabel}</Button> : undefined} />;
}
