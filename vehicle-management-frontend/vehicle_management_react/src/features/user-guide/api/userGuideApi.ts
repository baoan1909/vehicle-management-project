import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";

type ApiResponse<T> = {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
};

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
};

export type UserGuideStatus = "DRAFT" | "PUBLISHED" | "INACTIVE" | "ARCHIVED";

export type UserGuideDisplayType =
  | "MODAL"
  | "BOTTOM_SHEET"
  | "COACH_MARK"
  | "TOOLTIP"
  | "POPOVER"
  | "BANNER"
  | "INLINE_CARD"
  | "CALLOUT"
  | "JOURNEY";

export type UserGuideReplayPolicy =
  | "ONCE_PER_VERSION"
  | "UNTIL_DISMISSED"
  | "EVERY_SESSION"
  | "MANUAL_ONLY";

export type UserGuideAudienceMode =
  | "PUBLIC"
  | "ALL_AUTHENTICATED"
  | "ROLE"
  | "PERMISSION_ANY"
  | "PERMISSION_ALL";

export type UserGuideAudienceTargetType = "ROLE" | "PERMISSION";

export type UserGuideStepPlacement = "TOP" | "RIGHT" | "BOTTOM" | "LEFT" | "CENTER";

export type UserGuideEventType = "STARTED" | "STEP_VIEWED" | "COMPLETED" | "DISMISSED" | "REPLAYED";

export type UserGuideJourneyStepState =
  | "ACTIONABLE"
  | "DEPENDENCY_REQUIRED"
  | "WAITING_FOR_PERMISSION"
  | "NOT_APPLICABLE"
  | "COMPLETED"
  | "BLOCKED";

export type UserGuideJourneyStateContent = {
  description?: string | null;
  ownerHint?: string | null;
  actionLabel?: string | null;
};

export type UserGuideJourneyStepConfig = {
  stepKey: string;
  readinessKey: string;
  routeTemplate?: string | null;
  actionLabel?: string | null;
  linkedGuideId?: string | null;
  stateContent?: Partial<Record<UserGuideJourneyStepState, UserGuideJourneyStateContent>> | null;
};

export type UserGuideFeatureResponse = {
  featureId: string;
  code: string;
  name: string;
  description: string | null;
  enabled: boolean;
  createdAt: string | null;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
};

export type UserGuideStepPayload = {
  displayOrder: number;
  title: string;
  body: string;
  mediaObjectKey?: string | null;
  anchorKey?: string | null;
  placement?: UserGuideStepPlacement | null;
  collapseMs?: number | null;
  journeyConfig?: UserGuideJourneyStepConfig | null;
};

export type UserGuideAudiencePayload = {
  targetType: UserGuideAudienceTargetType;
  roleId?: string | null;
  permissionId?: string | null;
};

export type UserGuideVersionPayload = {
  title: string;
  summary?: string | null;
  deepLink?: string | null;
  audienceMode?: UserGuideAudienceMode | null;
  steps?: UserGuideStepPayload[];
  audiences?: UserGuideAudiencePayload[];
};

export type CreateUserGuideRequest = {
  featureId?: string | null;
  featureCode?: string | null;
  code: string;
  contextKey?: string | null;
  displayType: UserGuideDisplayType;
  replayPolicy: UserGuideReplayPolicy;
  priority?: number | null;
  displayOrder?: number | null;
  startAt: string;
  endAt?: string | null;
  initialVersion: UserGuideVersionPayload;
};

export type UpdateUserGuideRequest = {
  contextKey?: string | null;
  displayType?: UserGuideDisplayType | null;
  replayPolicy?: UserGuideReplayPolicy | null;
  priority?: number | null;
  displayOrder?: number | null;
  startAt?: string | null;
  endAt?: string | null;
  lockVersion: number;
};

export type CreateUserGuideVersionRequest = {
  title: string;
  summary?: string | null;
  deepLink?: string | null;
  audienceMode?: UserGuideAudienceMode | null;
  cloneFromVersionNumber?: number | null;
  steps?: UserGuideStepPayload[];
  audiences?: UserGuideAudiencePayload[];
};

export type UpdateUserGuideVersionRequest = {
  title?: string | null;
  summary?: string | null;
  deepLink?: string | null;
  audienceMode?: UserGuideAudienceMode | null;
  steps?: UserGuideStepPayload[] | null;
  audiences?: UserGuideAudiencePayload[] | null;
  lockVersion: number;
};

export type CreateUserGuideFeatureRequest = {
  code: string;
  name: string;
  description?: string | null;
};

export type UpdateUserGuideFeatureRequest = {
  name?: string | null;
  description?: string | null;
  enabled?: boolean | null;
};

export type UserGuideStepResponse = {
  stepId: string;
  displayOrder: number;
  title: string;
  body: string;
  mediaObjectKey: string | null;
  anchorKey: string | null;
  placement: UserGuideStepPlacement | null;
  collapseMs: number | null;
  journeyConfig: UserGuideJourneyStepConfig | null;
};

export type UserGuideAudienceResponse = {
  audienceId: string;
  targetType: UserGuideAudienceTargetType;
  roleId: string | null;
  permissionId: string | null;
};

export type UserGuideAdminResponse = {
  guideId: string;
  featureId: string;
  code: string;
  status: UserGuideStatus;
  displayType: UserGuideDisplayType;
  replayPolicy: UserGuideReplayPolicy;
  contextKey: string;
  priority: number;
  displayOrder: number;
  startAt: string | null;
  endAt: string | null;
  currentVersion: number;
  lockVersion: number;
  createdAt: string | null;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
};

export type UserGuideStatusCountsResponse = {
  all: number;
  archived: number;
  draft: number;
  inactive: number;
  published: number;
};

export type UserGuideVersionAdminResponse = {
  guideVersionId: string;
  guideId: string;
  versionNumber: number;
  title: string;
  summary: string | null;
  deepLink: string | null;
  audienceMode: UserGuideAudienceMode;
  publishedAt: string | null;
  publishedBy: string | null;
  steps: UserGuideStepResponse[];
  audiences: UserGuideAudienceResponse[];
  createdAt: string | null;
  createdBy: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
};

export type UserGuideStepUserResponse = {
  stepId: string;
  displayOrder: number;
  title: string;
  body: string;
  mediaUrl: string | null;
  anchorKey: string | null;
  placement: UserGuideStepPlacement | null;
  collapseMs: number | null;
};

export type UserGuideUserStateResponse = {
  completedVersion: number | null;
  completedAt: string | null;
  dismissedVersion: number | null;
  dismissedAt: string | null;
  startedAt: string | null;
  currentStepId: string | null;
  lastOpenedAt: string | null;
};

export type UserGuideUserResponse = {
  guideId: string;
  code: string;
  title: string;
  summary: string | null;
  deepLink: string | null;
  displayType: UserGuideDisplayType;
  replayPolicy: UserGuideReplayPolicy;
  priority: number;
  displayOrder: number;
  versionNumber: number;
  steps: UserGuideStepUserResponse[];
  userState: UserGuideUserStateResponse | null;
  startAt: string | null;
  endAt: string | null;
};

export type PostOnboardingJourneyStepState = UserGuideJourneyStepState;

export type PostOnboardingParkingLotReadiness = {
  parkingLotId: string;
  name: string;
  status: string | null;
  managementState: string | null;
  evaluated: boolean;
  locationReady: boolean;
  catalogAndPricingReady: boolean;
  topologyReady: boolean;
  activationReady: boolean;
  operableNow: boolean;
  canCheckIn: boolean;
  canFindSessions: boolean;
  canPrepareCheckOut: boolean;
  canCollectPayment: boolean;
  canCompleteCheckOut: boolean;
  canHandleExceptions: boolean;
};

export type PostOnboardingJourneyStep = {
  displayOrder: number;
  stepKey: string;
  title: string;
  state: PostOnboardingJourneyStepState;
  description: string;
  ownerHint: string | null;
  route: string | null;
  actionLabel: string | null;
  linkedGuideCode: string | null;
};

export type PostOnboardingReadinessResponse = {
  accessRevision: string;
  guideCode: string | null;
  versionNumber: number | null;
  title: string;
  summary: string | null;
  selectedParkingLotId: string | null;
  parkingLots: PostOnboardingParkingLotReadiness[];
  steps: PostOnboardingJourneyStep[];
};

export type UserGuideJourneyMetadataResponse = {
  readinessKeys: string[];
  linkedCoachMarks: Array<{
    guideId: string;
    code: string;
    status: UserGuideStatus;
  }>;
};

export type UserGuideFilter = {
  featureId?: string | null;
  status?: UserGuideStatus | null;
  displayType?: UserGuideDisplayType | null;
  keyword?: string | null;
  page?: number;
  size?: number;
};

export type UserGuideCountFilter = Pick<UserGuideFilter, "displayType" | "featureId" | "keyword">;

export type UserGuideFeatureFilter = {
  enabled?: boolean | null;
  keyword?: string | null;
  page?: number;
  size?: number;
};

function buildQuery(filter: Record<string, string | number | boolean | null | undefined>) {
  const params = new URLSearchParams();

  Object.entries(filter).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      params.set(key, String(value));
    }
  });

  const query = params.toString();
  return query ? `?${query}` : "";
}

function normalizeGuidePage<T>(response: ApiResponse<PageResponse<T>>, page = 0, size = 20): ApiResponse<PageResponse<T>> {
  const data = response.data;
  return { ...response, data: {
    content: Array.isArray(data?.content) ? data.content : [],
    page: data?.page ?? page,
    size: data?.size ?? size,
    totalElements: data?.totalElements ?? 0,
    totalPages: data?.totalPages ?? 0,
    first: data?.first ?? page === 0,
    last: data?.last ?? true,
  } };
}

export async function getUserGuideFeatures(filter: UserGuideFeatureFilter = {}) {
  return normalizeGuidePage(await apiClient<ApiResponse<PageResponse<UserGuideFeatureResponse>>>(
    `${apiEndpoints.userGuides.features}${buildQuery(filter)}`,
  ), filter.page ?? 0, filter.size ?? 20);
}

export function createUserGuideFeature(payload: CreateUserGuideFeatureRequest) {
  return apiClient<ApiResponse<UserGuideFeatureResponse>>(apiEndpoints.userGuides.features, {
    body: payload,
    method: "POST",
  });
}

export function updateUserGuideFeature(featureId: string, payload: UpdateUserGuideFeatureRequest) {
  return apiClient<ApiResponse<UserGuideFeatureResponse>>(
    apiEndpoints.userGuides.feature(featureId),
    { body: payload, method: "PUT" },
  );
}

export async function getUserGuides(filter: UserGuideFilter = {}) {
  return normalizeGuidePage(await apiClient<ApiResponse<PageResponse<UserGuideAdminResponse>>>(
    `${apiEndpoints.userGuides.adminGuides}${buildQuery(filter)}`,
  ), filter.page ?? 0, filter.size ?? 20);
}

export function getUserGuideStatusCounts(filter: UserGuideCountFilter = {}) {
  return apiClient<ApiResponse<UserGuideStatusCountsResponse>>(
    `${apiEndpoints.userGuides.adminGuideCounts}${buildQuery(filter)}`,
  );
}

export function getUserGuide(guideId: string) {
  return apiClient<ApiResponse<UserGuideAdminResponse>>(apiEndpoints.userGuides.adminGuide(guideId));
}

export function createUserGuide(payload: CreateUserGuideRequest) {
  return apiClient<ApiResponse<UserGuideAdminResponse>>(apiEndpoints.userGuides.adminGuides, {
    body: payload,
    method: "POST",
  });
}

export function updateUserGuide(guideId: string, payload: UpdateUserGuideRequest) {
  return apiClient<ApiResponse<UserGuideAdminResponse>>(
    apiEndpoints.userGuides.adminGuide(guideId),
    { body: payload, method: "PUT" },
  );
}

function normalizeGuideVersion(version: UserGuideVersionAdminResponse): UserGuideVersionAdminResponse {
  return { ...version, steps: Array.isArray(version.steps) ? version.steps : [], audiences: Array.isArray(version.audiences) ? version.audiences : [] };
}

export async function getUserGuideVersions(guideId: string) {
  const response = await apiClient<ApiResponse<UserGuideVersionAdminResponse[]>>(
    apiEndpoints.userGuides.adminVersions(guideId),
  );
  return { ...response, data: Array.isArray(response.data) ? response.data.map(normalizeGuideVersion) : [] };
}

export async function getUserGuideVersion(guideId: string, versionNumber: number) {
  const response = await apiClient<ApiResponse<UserGuideVersionAdminResponse>>(
    apiEndpoints.userGuides.adminVersion(guideId, versionNumber),
  );
  return { ...response, data: normalizeGuideVersion(response.data) };
}

export function createUserGuideDraftVersion(guideId: string, payload: CreateUserGuideVersionRequest) {
  return apiClient<ApiResponse<UserGuideVersionAdminResponse>>(
    apiEndpoints.userGuides.adminVersions(guideId),
    { body: payload, method: "POST" },
  );
}

export function updateUserGuideDraftVersion(
  guideId: string,
  versionNumber: number,
  payload: UpdateUserGuideVersionRequest,
) {
  return apiClient<ApiResponse<UserGuideVersionAdminResponse>>(
    apiEndpoints.userGuides.adminVersion(guideId, versionNumber),
    { body: payload, method: "PUT" },
  );
}

export function publishUserGuideVersion(guideId: string, versionNumber: number) {
  return apiClient<ApiResponse<UserGuideVersionAdminResponse>>(
    apiEndpoints.userGuides.adminPublish(guideId, versionNumber),
    { method: "POST" },
  );
}

export function archiveUserGuide(guideId: string) {
  return apiClient<ApiResponse<UserGuideAdminResponse>>(
    apiEndpoints.userGuides.adminArchive(guideId),
    { method: "POST" },
  );
}

export function resolveUserGuides(featureCode: string, contextKey?: string | null) {
  return apiClient<ApiResponse<UserGuideUserResponse[]>>(
    `${apiEndpoints.userGuides.resolve}${buildQuery({ contextKey, featureCode })}`,
  );
}

export function getPublishedUserGuide(guideCode: string) {
  return apiClient<ApiResponse<UserGuideUserResponse>>(
    apiEndpoints.userGuides.published(guideCode),
  );
}

export function getPostOnboardingReadiness(parkingLotId?: string | null, signal?: AbortSignal) {
  return apiClient<ApiResponse<PostOnboardingReadinessResponse>>(
    `${apiEndpoints.userGuides.postOnboardingReadiness}${buildQuery({ parkingLotId })}`,
    { signal },
  );
}

export function resolveUserGuideJourney(
  featureCode: string,
  contextKey: string,
  parkingLotId?: string | null,
  signal?: AbortSignal,
) {
  return apiClient<ApiResponse<PostOnboardingReadinessResponse>>(
    `${apiEndpoints.userGuides.journeyResolve}${buildQuery({ featureCode, contextKey, parkingLotId })}`,
    { signal },
  );
}

export function getUserGuideJourneyMetadata() {
  return apiClient<ApiResponse<UserGuideJourneyMetadataResponse>>(
    apiEndpoints.userGuides.journeyMetadata,
  );
}

export function recordUserGuideEvent(
  guideId: string,
  event: UserGuideEventType,
  options: { stepId?: string | null; versionNumber?: number | null } = {},
) {
  return apiClient<ApiResponse<UserGuideUserStateResponse>>(
    apiEndpoints.userGuides.events(guideId),
    {
      body: { event, stepId: options.stepId ?? null, versionNumber: options.versionNumber ?? null },
      method: "POST",
    },
  );
}
