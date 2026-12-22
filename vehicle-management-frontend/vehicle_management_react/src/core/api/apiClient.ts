import { appConfig } from "@/config/env";
import { ApiError, isAbortLikeError, isApiError } from "@/core/api/apiError";
import { localizeApiErrorCode, localizeApiMessage, localizeApiResponseBody } from "@/core/api/apiMessage";
import { getValidAccessToken, renewToken } from "@/core/auth/oidcSession";
import { publishAccountSessionTermination } from "@/core/auth/accountSessionTermination";

type RequestOptions = Omit<RequestInit, "body"> & {
  body?: unknown;
  skipAuth?: boolean;
  timeoutMs?: number;
  responseType?: "json" | "download";
};

export type ApiDownload = { blob: Blob; filename: string; rowCount: number };
export type ApiReadOptions = Pick<RequestOptions, "signal" | "timeoutMs">;

export async function apiClient<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { skipAuth, timeoutMs, responseType, signal: externalSignal, ...requestOptions } = options;
  const controller = new AbortController();
  let timedOut = false;
  let timeoutId: number | undefined;

  const abortFromExternalSignal = () => controller.abort(externalSignal?.reason);
  if (externalSignal?.aborted) {
    controller.abort(externalSignal.reason);
  } else {
    externalSignal?.addEventListener("abort", abortFromExternalSignal, { once: true });
  }

  if (timeoutMs && timeoutMs > 0) {
    timeoutId = window.setTimeout(() => {
      timedOut = true;
      controller.abort();
    }, timeoutMs);
  }

  try {
    const accessToken = skipAuth ? null : await getValidAccessToken();
    let response = await sendJsonRequest(path, { ...requestOptions, signal: controller.signal }, accessToken);

    if (!skipAuth && response.status === 401 && accessToken) {
      let refreshedToken: string | null;
      try {
        refreshedToken = (await renewToken())?.access_token ?? null;
      } catch (refreshError) {
        throw mapRefreshFailure(refreshError);
      }

      if (refreshedToken) {
        response = await sendJsonRequest(path, { ...requestOptions, signal: controller.signal }, refreshedToken);
      }
    }

    const contentType = response.headers.get("content-type") ?? "";
    let responseBody: unknown = null;
    let bodyParseError: unknown;

    if (contentType.includes("application/json")) {
      try {
        responseBody = await response.json();
      } catch (error) {
        bodyParseError = error;
      }
    }

    if (!response.ok) {
      const rawMessage =
        responseBody
        && typeof responseBody === "object"
        && "message" in responseBody
        && typeof responseBody.message === "string"
          ? responseBody.message
          : null;

      const directErrorCode =
        responseBody
        && typeof responseBody === "object"
        && "errorCode" in responseBody
        && typeof responseBody.errorCode === "string"
          ? responseBody.errorCode
          : undefined;

      const scopedErrorCode =
        responseBody
        && typeof responseBody === "object"
        && "data" in responseBody
        && responseBody.data
        && typeof responseBody.data === "object"
        && "code" in responseBody.data
        && typeof responseBody.data.code === "string"
          ? responseBody.data.code
          : undefined;
      const headerErrorCode = response.headers.get("X-Auth-Error-Code") ?? undefined;
      const errorCode = directErrorCode ?? scopedErrorCode ?? headerErrorCode;
      const errorData = responseBody
        && typeof responseBody === "object"
        && "data" in responseBody
          ? responseBody.data
          : undefined;

      if (errorCode === "ACCOUNT_PENDING_DELETION") {
        publishAccountSessionTermination("account-pending-deletion");
      } else if (errorCode === "ACCOUNT_DELETED") {
        publishAccountSessionTermination("account-deleted");
      }

      throw new ApiError(localizeApiErrorCode(errorCode) ?? localizeApiMessage(rawMessage, response.status), {
        code: errorCode,
        data: errorData,
        kind: "http",
        status: response.status,
      });
    }

    if (bodyParseError) {
      throw new ApiError("Máy chủ trả về dữ liệu không đúng định dạng.", {
        cause: bodyParseError,
        kind: "invalid-response",
        status: response.status,
      });
    }

    if (responseType === "download" && !contentType.includes("application/json")) {
      const disposition = response.headers.get("content-disposition") ?? "";
      const encodedName = disposition.match(/filename\*=UTF-8''([^;]+)/i)?.[1];
      const filename = encodedName ? decodeURIComponent(encodedName) : disposition.match(/filename="([^"]+)"/)?.[1] ?? "du-lieu";
      return { blob: await response.blob(), filename, rowCount: Number(response.headers.get("x-export-row-count") ?? 0) } as T;
    }

    if (responseBody === null) {
      throw new ApiError("Máy chủ trả về dữ liệu không đúng định dạng.", {
        kind: "invalid-response",
        status: response.status,
      });
    }

    return localizeApiResponseBody(responseBody, response.status) as T;
  } catch (error) {
    if (isApiError(error)) throw error;

    if (isAbortLikeError(error)) {
      if (timedOut) {
        throw new ApiError("Yêu cầu tải dữ liệu đã quá thời gian chờ.", {
          cause: error,
          kind: "timeout",
        });
      }

      throw new ApiError("Yêu cầu đã bị hủy.", {
        cause: error,
        kind: "abort",
      });
    }

    if (error instanceof TypeError) {
      throw new ApiError("Không thể kết nối máy chủ. Vui lòng kiểm tra kết nối mạng.", {
        cause: error,
        kind: "network",
      });
    }

    throw error;
  } finally {
    if (timeoutId !== undefined) {
      window.clearTimeout(timeoutId);
    }
    externalSignal?.removeEventListener("abort", abortFromExternalSignal);
  }
}

function mapRefreshFailure(error: unknown): ApiError {
  if (isApiError(error)) {
    if (
      error.kind === "network"
      || error.kind === "timeout"
      || error.kind === "abort"
      || error.kind === "invalid-response"
      || (error.kind === "http" && (error.status ?? 0) >= 500)
    ) {
      return error;
    }
  }

  if (isAbortLikeError(error)) {
    return new ApiError("Yêu cầu làm mới phiên đăng nhập đã bị hủy.", {
      cause: error,
      kind: "abort",
    });
  }

  const message = error instanceof Error && error.message
    ? error.message
    : "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";

  return new ApiError(message, {
    cause: error,
    kind: "http",
    status: 401,
  });
}

function sendJsonRequest(path: string, options: Omit<RequestOptions, "skipAuth" | "timeoutMs">, accessToken: string | null) {
  const isMultipart = options.body instanceof FormData;
  const requestBody = options.body instanceof FormData
    ? options.body
    : options.body
      ? JSON.stringify(options.body)
      : undefined;
  return fetch(`${appConfig.apiBaseUrl}${path}`, {
    ...options,
    headers: {
      ...(!isMultipart ? { "Content-Type": "application/json" } : {}),
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      ...options.headers,
    },
    body: requestBody,
  });
}
