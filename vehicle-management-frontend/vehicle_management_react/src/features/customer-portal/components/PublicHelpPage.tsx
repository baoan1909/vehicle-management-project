import type { ReactNode } from "react";

import { ClientPage } from "@/shared/components/layout/ClientPage";
import { PublicFooter } from "@/features/customer-portal/pages/PortalShared";

export const publicHelpActionClassName = "tw-inline-flex tw-min-h-11 tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-bg-vm-primary tw-px-5 tw-py-3 tw-text-base tw-font-semibold tw-text-white tw-transition hover:tw-bg-vm-primary-hover hover:tw-text-white hover:tw-no-underline focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus sm:tw-text-[1.0625rem]";

export function PublicHelpPage({ children, description, eyebrow, icon, title }: {
  children: ReactNode;
  description: string;
  eyebrow: string;
  icon: string;
  title: string;
}) {
  return (
    <ClientPage>
      <div className="tw-bg-[#f7faff] tw-pb-[48px] tw-text-vm-slate-700 sm:tw-pb-[72px]">
        <main className="tw-mx-auto tw-w-full tw-max-w-7xl tw-px-4 tw-pt-5 sm:tw-px-6 sm:tw-pt-8">
          <header className="tw-relative tw-isolate tw-overflow-hidden tw-rounded-vm-lg tw-bg-[#061a36] tw-px-5 tw-py-8 tw-shadow-vm-card sm:tw-px-9 sm:tw-py-10">
            <div aria-hidden="true" className="tw-pointer-events-none tw-absolute tw-inset-0 tw-bg-[radial-gradient(ellipse_at_top_right,rgba(37,99,235,0.3),transparent_65%)]" />
            <div aria-hidden="true" className="tw-pointer-events-none tw-absolute -tw-bottom-28 -tw-right-12 tw-h-64 tw-w-64 tw-rounded-full tw-border tw-border-solid tw-border-brand-100/10 sm:tw-right-12" />
            <div className="tw-relative tw-flex tw-items-center tw-justify-between tw-gap-8">
              <div className="tw-min-w-0 tw-max-w-3xl">
                <p className="tw-m-0 tw-mb-3 tw-flex tw-items-center tw-gap-2 tw-text-sm tw-font-bold tw-uppercase tw-tracking-[0.14em] tw-text-[#d5ae6a]">
                  <span aria-hidden="true" className="tw-h-1.5 tw-w-1.5 tw-rounded-full tw-bg-current" />{eyebrow}
                </p>
                <h1 className="tw-m-0 tw-font-[Cambria,Georgia,serif] !tw-text-[clamp(2.25rem,4vw,3.75rem)] tw-font-bold tw-leading-[1.12] tw-text-white">{title}</h1>
                <p className="tw-m-0 tw-mt-4 tw-max-w-2xl tw-text-base tw-leading-7 tw-text-brand-100 sm:tw-text-lg">{description}</p>
              </div>
              <span aria-hidden="true" className="tw-hidden tw-h-24 tw-w-24 tw-flex-none tw-place-items-center tw-rounded-2xl tw-border tw-border-solid tw-border-white/15 tw-bg-white/5 tw-text-4xl tw-text-brand-200 md:tw-grid"><i className={icon} /></span>
            </div>
          </header>
          <div className="tw-mt-6 tw-grid tw-gap-6 sm:tw-mt-8">{children}</div>
        </main>
      </div>
      <PublicFooter />
    </ClientPage>
  );
}

export function HelpSectionHeading({ description, icon, title }: { description?: string; icon: string; title: string }) {
  return (
    <div className="tw-mb-5 tw-flex tw-items-start tw-gap-3">
      <span aria-hidden="true" className="tw-grid tw-h-10 tw-w-10 tw-flex-none tw-place-items-center tw-rounded-vm-md tw-bg-brand-50 tw-text-lg tw-text-vm-primary"><i className={icon} /></span>
      <div className="tw-min-w-0">
        <h2 className="tw-m-0 tw-text-[1.375rem] tw-font-bold tw-leading-7 tw-text-vm-slate-900 sm:tw-text-2xl">{title}</h2>
        {description ? <p className="tw-m-0 tw-mt-2 tw-text-base tw-leading-7 tw-text-vm-slate-500 sm:tw-text-[1.0625rem]">{description}</p> : null}
      </div>
    </div>
  );
}
