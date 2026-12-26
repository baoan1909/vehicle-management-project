import { useCallback, useEffect, useState } from "react";
import { apiFailure } from "@/core/api/apiFailure";
import { getCardReaderOptions, type DeviceReaderOption } from "@/features/hardware/api/deviceApi";

type ReaderState = {
  parkingLotId: string;
  options: DeviceReaderOption[];
  code: string;
  loading: boolean;
  error: string;
};

export function useRfidReaderOptions(parkingLotId: string, enabled: boolean) {
  const [state, setState] = useState<ReaderState | null>(null);
  const [version, setVersion] = useState(0);
  useEffect(() => {
    if (!parkingLotId || !enabled) {
      setState(null);
      return;
    }
    const controller = new AbortController();
    setState((current) => ({ parkingLotId, options: [], code: current?.parkingLotId === parkingLotId ? current.code : "", loading: true, error: "" }));
    void getCardReaderOptions(parkingLotId, controller.signal).then((response) => {
      if (controller.signal.aborted) return;
      const options = (response.data ?? []).filter((reader) => reader.parkingLotId === parkingLotId && reader.deviceCode?.trim());
      setState((current) => ({ parkingLotId, options, loading: false, error: "",
        code: current?.parkingLotId === parkingLotId && options.some((reader) => reader.deviceCode === current.code)
          ? current.code : options.length === 1 ? options[0].deviceCode : "",
      }));
    }).catch((error) => {
      if (controller.signal.aborted) return;
      setState({ parkingLotId, options: [], code: "", loading: false,
        error: apiFailure(error, "Không tải được danh sách đầu đọc RFID.").description });
    });
    return () => controller.abort();
  }, [parkingLotId, enabled, version]);

  const current = enabled && state?.parkingLotId === parkingLotId ? state : null;
  const selectReader = useCallback((code: string) => {
    setState((previous) => previous?.parkingLotId === parkingLotId
      ? { ...previous, code: previous.options.some((reader) => reader.deviceCode === code) ? code : "" }
      : previous);
  }, [parkingLotId]);
  return {
    readers: current?.options ?? [],
    readerCode: current?.loading ? "" : current?.code ?? "",
    isLoadingReaders: Boolean(enabled && parkingLotId && (!current || current.loading)),
    readerLoadError: current?.error ?? "",
    selectReader,
    reloadReaders: () => setVersion((value) => value + 1),
  };
}
