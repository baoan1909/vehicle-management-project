import { useEffect, useId, useRef } from "react";
import { Button } from "@/components/ui/Button";
import { Card, CardContent } from "@/components/ui/Card";

type PageStatusScreenProps = {
  title: string;
  description: string;
  code?: string;
  safePath?: string;
  safeLabel?: string;
  onReload?: () => void;
};

/** Also renders outside the router and providers when the application cannot mount. */
export function PageStatusScreen({
  title,
  description,
  code,
  safePath = "/",
  safeLabel = "Về trang chủ",
  onReload,
}: PageStatusScreenProps) {
  const titleId = useId();
  const headingRef = useRef<HTMLHeadingElement>(null);

  useEffect(() => {
    document.title = `${title} | CoParking`;
    headingRef.current?.focus();
  }, [title]);

  return (
    <main
      aria-labelledby={titleId}
      className="tw-fixed tw-inset-0 tw-z-[2500] tw-overflow-y-auto tw-bg-slate-50 tw-px-5 tw-py-8 tw-text-vm-slate-900"
    >
      <div className="tw-flex tw-min-h-full tw-items-center tw-justify-center">
        <Card className="tw-w-full tw-max-w-[520px] tw-text-center">
          <CardContent className="tw-px-6 tw-py-8 sm:tw-px-9">
            <p className="tw-m-0 tw-text-sm tw-font-extrabold tw-tracking-wide tw-text-vm-primary">CoParking</p>
            <span className="tw-mx-auto tw-mt-5 tw-flex tw-h-16 tw-w-16 tw-items-center tw-justify-center tw-rounded-full tw-bg-blue-50 tw-text-2xl tw-text-vm-primary" aria-hidden="true">
              <i className={code === "404" ? "fas fa-map-signs" : "fas fa-exclamation-triangle"} />
            </span>
            {code ? <p className="tw-m-0 tw-mt-4 tw-text-5xl tw-font-black tw-text-vm-primary">{code}</p> : null}
            <h1 id={titleId} ref={headingRef} tabIndex={-1} className="tw-m-0 tw-mt-4 tw-text-2xl tw-font-bold tw-leading-tight focus:tw-outline-none">
              {title}
            </h1>
            <p className="tw-mb-0 tw-mt-3 tw-text-sm tw-font-medium tw-leading-6 tw-text-vm-slate-600">{description}</p>
            <div className="tw-mt-6 tw-flex tw-flex-wrap tw-justify-center tw-gap-3">
              {onReload ? <Button onClick={onReload}>Tải lại trang</Button> : null}
              {/* A document navigation also recovers from a failed lazy import or provider. */}
              <a
                href={safePath}
                className="tw-inline-flex tw-min-h-10 tw-items-center tw-justify-center tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-primary tw-bg-white tw-px-4 tw-py-2 tw-text-sm tw-font-semibold tw-text-vm-primary tw-no-underline hover:tw-bg-blue-50 hover:tw-text-vm-primary hover:tw-no-underline focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
              >
                {safeLabel}
              </a>
            </div>
          </CardContent>
        </Card>
      </div>
    </main>
  );
}
