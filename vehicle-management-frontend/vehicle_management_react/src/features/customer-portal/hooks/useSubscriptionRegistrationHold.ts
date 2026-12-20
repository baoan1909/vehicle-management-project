import { useCallback, useEffect, useRef, useState } from "react";
import {
  holdMySubscriptionRegistrationSpace, previewMySubscriptionRegistrationSpaces, releaseMySubscriptionRegistrationSpace,
  type CreateMySubscriptionRequest, type CustomerPortalRegistrationSpaces,
} from "../api/customerPortalApi";

type Session = {
  requestId: string;
  request: CreateMySubscriptionRequest;
  disposed: boolean;
  submitted: boolean;
  submitting: boolean;
  initial: Promise<void>;
  hold: CustomerPortalRegistrationSpaces | null;
  queue: Promise<unknown>;
};

export function useSubscriptionRegistrationHold(enabled: boolean, contextKey: string, request: CreateMySubscriptionRequest) {
  const [availability, setAvailability] = useState<CustomerPortalRegistrationSpaces | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const sessionRef = useRef<Session | null>(null);
  const requestRef = useRef(request);
  requestRef.current = request;

  const acquire = useCallback((session: Session, parkingSpaceId?: string) => {
    const operation = session.queue.catch(() => {}).then(async () => {
      if (session.disposed || session.submitted) throw new Error("Phiếu đăng ký đã đóng.");
      setLoading(true);
      try {
        const result = await holdMySubscriptionRegistrationSpace({ ...session.request,
          registrationRequestId: session.requestId, parkingSpaceId });
        session.hold = result;
        if (session.disposed) {
          if (result.holdId && !session.submitted) void releaseMySubscriptionRegistrationSpace(result.holdId).catch(() => {});
          return result;
        }
        setAvailability(result);
        setError("");
        return result;
      } catch (failure) {
        if (!session.disposed) setError(failure instanceof Error ? failure.message : "Không thể tạm giữ vị trí đỗ.");
        throw failure;
      } finally {
        if (!session.disposed) setLoading(false);
      }
    });
    session.queue = operation;
    return operation;
  }, []);

  useEffect(() => {
    setAvailability(null);
    setError("");
    if (!enabled) { setLoading(false); return undefined; }
    const session: Session = { requestId: crypto.randomUUID(), request: { ...requestRef.current },
      disposed: false, submitted: false, submitting: false, initial: Promise.resolve(), hold: null, queue: Promise.resolve() };
    sessionRef.current = session;
    setLoading(true);
    const initial = async () => {
      try {
        const preview = await previewMySubscriptionRegistrationSpaces(session.request);
        if (session.disposed) return;
        setAvailability(preview);
        if (preview.spaceSelectionRequired && preview.zones.some((zone) => zone.spaces.length > 0)) {
          await acquire(session);
        } else setLoading(false);
      } catch (failure) {
        if (!session.disposed) {
          setLoading(false);
          setError(failure instanceof Error ? failure.message : "Không thể kiểm tra vị trí đỗ.");
        }
      }
    };
    session.initial = initial();
    const renew = () => {
      if (!session.hold?.holdId || session.submitting || document.visibilityState === "hidden") return;
      void acquire(session, session.hold.selectedParkingSpaceId ?? undefined).catch(() => {});
    };
    const timer = window.setInterval(renew, 60000);
    document.addEventListener("visibilitychange", renew);
    return () => {
      session.disposed = true;
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", renew);
      if (session.hold?.holdId && !session.submitted) void releaseMySubscriptionRegistrationSpace(session.hold.holdId).catch(() => {});
      if (sessionRef.current === session) sessionRef.current = null;
    };
  }, [enabled, contextKey, acquire]);

  const selectSpace = useCallback(async (parkingSpaceId?: string) => {
    const session = sessionRef.current;
    if (!session) throw new Error("Vui lòng mở lại phiếu đăng ký.");
    return acquire(session, parkingSpaceId);
  }, [acquire]);

  const refresh = useCallback(async () => {
    const session = sessionRef.current;
    if (!session) return;
    await acquire(session, session.hold?.selectedParkingSpaceId ?? undefined);
  }, [acquire]);

  const prepareSubmission = useCallback(async () => {
    const session = sessionRef.current;
    if (!session) return {};
    session.submitting = true;
    await session.initial;
    await session.queue.catch(() => {});
    if (!session.hold?.spaceSelectionRequired && !availability?.spaceSelectionRequired) return {};
    const hold = await acquire(session, session.hold?.selectedParkingSpaceId ?? undefined);
    if (!hold.holdId || !hold.selectedParkingSpaceId) throw new Error("Vui lòng lấy lại chỗ tạm giữ trước khi gửi đăng ký.");
    return { parkingSpaceId: hold.selectedParkingSpaceId, parkingSpaceHoldId: hold.holdId };
  }, [availability?.spaceSelectionRequired, acquire]);

  const markSubmitted = useCallback(() => { if (sessionRef.current) sessionRef.current.submitted = true; }, []);
  const resumeAfterFailure = useCallback(() => { if (sessionRef.current) sessionRef.current.submitting = false; }, []);
  return { availability, loading, error, selectSpace, refresh, prepareSubmission, markSubmitted, resumeAfterFailure };
}
