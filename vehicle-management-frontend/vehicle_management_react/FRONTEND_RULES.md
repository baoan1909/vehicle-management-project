# Frontend Rules

Current development standard, consolidated on 06 December 2026 from the foundation rules, design guide and Tailwind guidance. Use [README.md](README.md) for setup and commands, and feature documents for detailed business workflows. Historical sprint plans, mock screens and old route whitelists do not describe current runtime behavior.

## 1. Scope and change discipline

- Preserve business rules, API contracts, routes, permissions and user data when the task only changes presentation or removes unused files.
- Refactor a cohesive component/page at a time. Do not rebuild the application, redesign its shell or replace global CSS during routine cleanup.
- Inspect the current implementation and reuse existing components before adding another helper, form, table or API wrapper.
- Update these rules or the owning feature document when behavior changes; do not create another migration report for each edit.
- An import graph alone is not deletion approval. Check test harnesses, scripts, CSS URLs, constructed asset paths, deployment mounts and documentation references.
- Retain test-only components and compatibility utilities until callers and checks are deliberately migrated. Never remove tests or relax assertions merely to make cleanup pass.

## 2. Structure and ownership

- Use the `@/` alias instead of deep relative application imports.
- [src/main.tsx](src/main.tsx) stays the Vite entry, delegating to [src/app/main.tsx](src/app/main.tsx). Bootstrap composes the app, providers, application time and global styles.
- [src/app/App.tsx](src/app/App.tsx) delegates routing to [src/app/router](src/app/router). Route metadata and lazy page imports stay in [src/app/routes.tsx](src/app/routes.tsx); router assembly, layout orchestration and access gates belong to the router.
- [src/features](src/features) owns business pages, feature APIs and state. Shared UI must not import business features; cross-feature imports require a concrete ownership reason.
- [src/components](src/components) supplies UI primitives and compatibility exports. [src/shared](src/shared) owns shared layout/form/table components, permission helpers, types and utilities. Do not reorganize every directory at once.
- Register API paths in [apiEndpoints.ts](src/core/api/apiEndpoints.ts). Reuse API-client, error-handling and access-lifecycle abstractions instead of spreading fetch URLs and token handling across pages.
- Declare runtime configuration in [.env.example](.env.example). App/API/OIDC configuration is centralized in [src/config/env.ts](src/config/env.ts); existing tile configuration is read by [ParkingMapTiles.tsx](src/features/parking/components/ParkingMapTiles.tsx). Keep these owners during cleanup and centralize new shared settings rather than scattering new env reads. Runtime UI packages belong in `dependencies`; Vite, TypeScript, plugins and test tooling belong in `devDependencies`.
- Do not commit local env values or place credentials in browser-exposed `VITE_*` variables. Dependency changes must preserve the lockfile/install workflow and be justified separately from asset cleanup.

## 3. Routing, navigation and shell

- Use `createBrowserRouter` and existing nested admin, client, auth and full-screen layouts. Internal navigation uses `Link`, `NavLink`, `Navigate` or router actions; no hash URLs or raw `window.location` routing for internal pages.
- Production hosting must rewrite SPA deep links to `index.html`, keeping API and static-asset handling distinct. Do not revive an old `BlankPage` whitelist; current route metadata contains working feature pages.
- Sidebar active state derives from `useLocation()`, not manually passed `currentPath` props. Navigation uses structured `link | group | divider` entries; divider placement must not depend on array indexes.
- Groups follow the active route and retain manual expansion. Explicit match prefixes keep list/create/detail routes active together.
- Render icons through the central icon map/component. Keep labels and navigation metadata as valid UTF-8 Vietnamese.
- The shell controls sidebar width, content offset and fixed-header alignment. Long navigation scrolls inside the sidebar column.
- Use project-owned `vm-*` sidebar classes rather than AdminLTE treeview behavior such as `menu-open` or `nav-treeview`. Parent groups have a soft active state; selected leaf routes have stronger emphasis.
- Preserve icon alignment, text truncation and spacing. Where no tablet/mobile drawer is implemented, hide the fixed sidebar and let content reclaim the width.
- Feature redesigns affect the main content canvas, not the shared header/sidebar. Search, notification and profile controls follow the current shell and permissions.

## 4. Permissions, account state and authentication

- Derive business access for routes, menus, controls and enabled actions from effective permission codes and shared permission helpers. Never grant a feature by branching on `CUSTOMER`, `EMPLOYEE`, `PARKING_MANAGER`, `SYSTEM_ADMIN` or another role name.
- An effective `PARKING_SCOPE_PLATFORM` selects the admin landing/profile surface ahead of customer-context hints. Broad customer grants or a customer projection do not turn a platform operator into a customer-first login; keep lifecycle restrictions and route permission checks intact.
- Receiving the required permissions must allow a new role to use a feature without a role-specific frontend release. Backend permission, ownership, organization and parking-lot scope remain authoritative.
- An unauthenticated visitor is a public session, not a fabricated customer account. Do not invent `CHAT_*` or `SUPPORT_TICKET_*` permissions for guests.
- An authenticated Support Widget requires `SUPPORT_WIDGET_ACCESS_OWN`. Visibility does not grant conversation read/send, ticket actions or attachment access; retain the checks for each operation.
- Keep pending, rejected, inactive, deleted and approved states distinct. Reuse access gates and state synchronization; do not turn an API error into empty success or broad authorization fallback.
- Approval lists show an explicit review action only with the matching effective permission and an eligible pending request; readers see "Chỉ xem" for pending items. Preserve scope and self-review restrictions, and recheck permission in decision handlers. Subject-role fields may identify the request category; they never grant the current actor access.
- In pricing lists, show "Chờ duyệt" in the status column for pending approval requests. Pending rules remain editable with update permission; each save replaces the pending approval version. Reviewers get "Duyệt và xuất bản"; readers without update/review permissions get "Chỉ xem". Load approval versions before rule content and capture the viewed version for single and bulk decisions; a stale version must fail without publication. Unsubmitted drafts remain "Nháp".
- Editable price rules expose a "Chỉnh sửa" action using the same capability check as the detail form. Lack of publishing permission does not make a Manager's unsubmitted draft read-only.
- Active price rules cannot be edited, even with publish permission or before their first usage. Hide row and bulk edit actions for active rules, keep the detail form read-only, and reject direct updates in the API. A mixed bulk selection containing an active rule is not editable; pending rules retain their version-checked edit workflow.
- Apply the same active-content lock to price plans, published ticket/vehicle definitions and active vouchers. Catalog edit eligibility uses the master lifecycle, even if a service is disabled at the selected lot. Mixed bulk selections containing a locked item cannot be edited. Dedicated activation, pause and lot-availability actions keep their own permission checks. Fee type/version edits remain draft-only.
- Follow current OIDC/Keycloak flows and client configuration. Keep authentication presentation consistent, without recreating retired React password/token flows or requesting fields absent from current contracts.
- Customer/partner registration and password recovery follow the actual API/Keycloak workflows. Consent, validation and success messages must reflect what was really submitted or confirmed.
- Display identity images through the current avatar/public-file contract and authorized URLs; do not restore fixed demo-user identities.

## 5. Styling, tokens and migration boundaries

- Global styles are owned by [src/app/main.tsx](src/app/main.tsx) and [globals.css](src/app/styles/globals.css). Vendor imports belong in [vendor.css](src/app/styles/vendor.css), not feature files. Retain the existing user-guide stylesheet entry until deliberately migrated.
- Prefer reusable Tailwind primitives and project classes for new UI. Do not add page-wide global CSS where component styles/utilities suffice; scope necessary third-party overrides.
- Tailwind classes require `tw-`. Keep `preflight: false` while legacy/AdminLTE styles remain. Remove active vendor CSS only after verifying replacement of its dependent components.
- [tailwind.config.js](tailwind.config.js) controls utility generation and the safelist. Reusable JavaScript theme primitives remain in [tokens.ts](src/core/theme/tokens.ts); [theme.ts](src/core/theme/theme.ts) only composes higher-level objects. Keep values consistent without claiming that Tailwind imports these modules.
- Prefer named tokens over repeated colors, radius and shadow values. Keep primary blue `#2563EB`, hover `#1D4ED8`, white surfaces, light slate backgrounds and readable slate text.
- Use `#DC2626` for destructive/error accents, `#16A34A` for success/Excel and `#F59E0B` for warning/reset accents. Pair status color with text/icon, not color alone.
- Surface radius is `6px` to `10px`, normally `8px`. Only circular avatars, dots or pills use a fully rounded radius. This supersedes the old general `8px-12px` range.
- Keep shadows, gradients and color accents restrained. Preserve existing font ownership: Source Sans Pro in the base stylesheet and existing customer-specific Inter overrides. Cleanup must not silently replace fonts globally.
- Admin primary section titles use the existing `25px` standard. Retain the configured heading/table/badge scale; statistics emphasize values over labels and remain easy to scan.
- Do not give an operational admin screen a marketing hero or landing-page treatment. Public/customer pages keep their established layout and branding.
- Migrate one component/page at a time, preserving appearance and behavior unless redesign is requested. Do not combine styling migration with API, permission or major routing changes.

## 6. Forms, filters, tables and interactions

- Reuse Button, Input, SelectMenu, modal/drawer, confirmation and feedback components. UI primitives must not know business rules.
- Use clear labels, logical field groups, consistent spacing and field-level validation. Required fields, limits and submitted values follow current contracts.
- Long forms may use two columns on desktop and one on mobile. Primary save/submit actions use blue; cancel/back actions use neutral or outline styling.
- Filters have a clear panel and explicit apply/reset behavior. Date ranges retain separate start/end values, one calendar icon per input and a clickable picker affordance.
- Tables keep readable headers, row hover, padding, pagination and page-size selection. Preserve required columns/actions on small screens using the existing responsive pattern.
- Bulk-selection actions use a nonmodal popup at the bottom of the visible admin main area, centered horizontally with a 32px bottom gap. Keep list selection usable outside it; outside clicks and Escape do not dismiss it. Hide it when no eligible items remain selected, and keep confirmation/edit dialogs above it.
- Bulk actions report completion once per batch through a concise shared toast: success, partial success, or failure with counts. Keep failed items selected for retry; do not render a long per-record error list under the table.
- Bulk-edit dialogs name the entity type and selection count without listing individual records, label the new value by its field, and state which field will change for the full selection. Make empty-value clearing explicit in both the summary and save action.
- Edit actions use blue, destructive actions red, PDF outline red and Excel outline green. Only expose export or mutation operations actually supported by permissions and functionality.
- Keep icons consistently sized, aligned and spaced from text. Do not duplicate an icon for one action. Icon-only buttons need accessible labels.
- Preserve focus, keyboard dismissal, loading, disabled, error and empty states. Closing a nested select/date picker must not close its parent modal unexpectedly.
- A completed request must not clear another request's loading state. Keep loading-lifecycle checks and the remaining compatibility hook/service.
- Keep text within controls/cards. Stack date filters on mobile, collapse form columns, and use controlled table overflow rather than widening the document. Topbar search may hide at its existing breakpoint.

## 7. Card-management invariants

- The main canvas of `/admin/card` contains header actions, KPI summary, status tabs, filter toolbar and table/detail workspace. Do not redesign the shared shell from this feature.
- A row represents one physical inventory card. Subscription and lost-card status are separate dimensions, not replacements for inventory status.
- Search covers card number, UID, license plate and customer name according to current API behavior.
- An assigned card can have an expired or awaiting-approval subscription. A lost-card badge does not itself mean its report is closed or resolved.
- Row selection updates contextual details without forcing navigation. Preserve radius and `25px` main-title rules.
- [CARD_ADMIN_SPEC.md](src/features/cards/CARD_ADMIN_SPEC.md) owns the detailed workflow; do not merge card, subscription and report lifecycles during presentation changes.

## 8. Assets, vendor and Keycloak

- Reference static assets through the configured base and existing helpers. Preserve alt text, aspect ratio and stable paths; prefer WebP where the page already uses it.
- `public` files ship even without source imports. Do not store one-time prompts, source-generation output, obsolete screenshots or unused original images there.
- Keep fonts referenced by active CSS, loaded minified styles and associated LICENSE notices. An unused unminified sibling does not justify removing the active vendor package or its fonts.
- [Keycloak resources](keycloak/README.md) are a separate deployment mounted by backend Compose. A byte-identical FE font or logo does not replace the theme's copy.
- Check literal/constructed URLs, CSS imports/URLs, tests and deployment references before deleting assets. Keep contract assertions that intentionally forbid old components in current pages.

## 9. Verification and cleanup

- Run `npm run lint`, `npm test` and `npm run build`. Report actual results: build alone does not prove permissions, business correctness or live-backend acceptance.
- For asset/presentation changes, check affected public/authenticated pages on desktop/mobile, image/font loading, asset 404s, runtime errors, table/filter behavior and nested overlays as applicable.
- Use existing Playwright harnesses and mocked visual tools for focused verification. Keep backend changes, Google live calls and real business mutations outside a frontend-cleanup run.
- Classify existing vendor/build warnings honestly. Do not change dependency versions, suppress warnings globally or remove tests merely to get a clean summary.
- Update references after document consolidation. Keep [README.md](README.md), these rules and feature documents current; do not leave an old plan as an alternative runtime specification.
- Clean only task-owned outputs and temporary files. Preserve pre-existing local configuration, caches, evidence and unrelated work. Do not add another permanent audit report for routine cleanup.


Catalog replacement drafts appear as distinct rows/cards in each corresponding list: price plans/rules, ticket/vehicle/card types and vouchers. Each replacement carries its own Nháp/Chờ duyệt badge and opens a versioned detail drawer on that list. Never use a proposal ID in a normal catalog update, activate, availability, export key or bulk-selection request; those operations apply only to real source rows. Keep published source editors locked and keep the active source visible beside a replacement when the list filters allow both. Creating a proposal stays on the same list and opens its drawer; hide cloning from pricing table action cells and keep it inside active-source details. Proposal updates/reviews use expectedRevision and current API capabilities plus effective action permissions. A 409 disables decisions until an explicit reload. Dirty edits must be saved before submission/publication. Background list loads must not replace an open review snapshot. Refresh ordinary source data after successful publication; the API owns the atomic source replacement/history. Card type definitions have their own normal list at /admin/card-types. There is no separate revision workspace/menu; the legacy URL only redirects existing bookmarks to the corresponding list. Coverage: tests/catalog-revisions.behavior.spec.ts and catalog-pricing.behavior.spec.ts with a shared maintained API fixture and custom-role permission sets.

Parking setup activation: an actor with PARKING_SCOPE_ASSIGNED + PARKING_TOPOLOGY_CONFIGURE_ALL can directly activate an assigned SETUP lot after the readiness checklist passes. Show the same activation confirmation and PATCH /parking/parking-lots/{id}/activate; never create an activation request or await Partner approval. Owner activation still requires PARKING_SCOPE_PARTNER + PARKING_LOT_UPDATE_ALL. Keep maintenance, edit, delete and assignment controls under their existing permissions. Recheck readiness in the API; close a failed confirmation and refresh readiness, preserving SETUP on failure. No actor role-name checks.
