import { useCallback, useEffect, useRef, useState } from "react";
import { apiFailure } from "@/core/api/apiFailure";
import { validateParkingOperationCard, type LaneDirection, type ParkingCardResponse } from "../api/parkingSessionApi";

export const isCompleteCardUuid = (value: string) => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(value.trim());

type ValidationState = {
  scope: string;
  card: ParkingCardResponse | null;
  error: string;
  pending: boolean;
  attempt: number;
};

export function useParkingCardValidation(parkingLotId: string, direction: LaneDirection) {
  const scope = `${parkingLotId}:${direction}`;
  const scopeRef = useRef(scope);
  scopeRef.current = scope;
  const sequence = useRef(0);
  const timer = useRef<number | undefined>(undefined);
  const controller = useRef<AbortController | null>(null);
  const [state, setState] = useState<ValidationState | null>(null);

  const cancel = useCallback(() => {
    sequence.current += 1;
    window.clearTimeout(timer.current);
    controller.current?.abort();
    controller.current = null;
    setState(null);
  }, []);

  useEffect(() => {
    cancel();
    return cancel;
  }, [scope, cancel]);

  const checkCard = useCallback((value: string, immediate = false) => {
    window.clearTimeout(timer.current);
    controller.current?.abort();
    const attempt = ++sequence.current;
    const uid = value.trim().toLowerCase();
    const initial: ValidationState = { scope, card: null, error: "", pending: false, attempt };
    if (!uid) {
      setState(initial);
      return;
    }
    if (!isCompleteCardUuid(uid)) {
      setState({ ...initial, error: uid.length >= 36 || immediate
        ? "UUID thẻ phải có 36 ký tự đúng định dạng 8-4-4-4-12." : "" });
      return;
    }
    if (!parkingLotId) {
      setState({ ...initial, error: "Vui lòng chọn bãi xe trước khi kiểm tra thẻ." });
      return;
    }
    setState({ ...initial, pending: true });
    const request = new AbortController();
    controller.current = request;
    const isCurrent = () => sequence.current === attempt && scopeRef.current === scope && !request.signal.aborted;
    timer.current = window.setTimeout(async () => {
      try {
        const card = await validateParkingOperationCard(uid, parkingLotId, direction, request.signal);
        if (!isCurrent()) return;
        if (!card?.cardId || card.uid?.toLowerCase() !== uid) {
          throw new Error("Kết quả kiểm tra thẻ không hợp lệ. Vui lòng thử lại.");
        }
        setState({ ...initial, card });
      } catch (error) {
        if (!isCurrent()) return;
        setState({ ...initial, error: apiFailure(error, "Chưa thể kiểm tra thẻ. Vui lòng thử lại.").description });
      }
    }, immediate ? 0 : 200);
  }, [scope, parkingLotId, direction]);

  const current = state?.scope === scope ? state : null;
  return {
    checkCard,
    clearCardValidation: cancel,
    validatedCard: current?.card ?? null,
    cardValidationError: current?.error ?? "",
    isValidatingCard: current?.pending ?? false,
    validatedAttempt: current?.card ? current.attempt : 0,
  };
}
