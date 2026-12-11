import { useEffect, useRef } from "react";
import { Client } from "@stomp/stompjs";
import { appConfig } from "@/config/env";
import { getValidAccessToken, subscribeAccessTokenChanged } from "@/core/auth/oidcSession";

export type ParkingRealtimeEvent = {
  eventId: string;
  eventType:
    | "PARKING_SPACE_STATUS_CHANGED"
    | "PARKING_SPACE_ALLOCATION_CHANGED"
    | "PARKING_LAYOUT_PUBLISHED"
    | "PARKING_AVAILABILITY_CHANGED"
    | "PARKING_SPACE_HOLD_CREATED"
    | "PARKING_SPACE_HOLD_CANCELLED"
    | "PARKING_SPACE_HOLD_EXPIRED"
    | "PARKING_SPACE_HOLD_CONSUMED"
    | "RFID_CARD_SCANNED";
  occurredAt: string;
  parkingLotId: string;
  levelId: string | null;
  zoneId: string | null;
  parkingSpaceId: string | null;
  status: string | null;
  layoutVersion: number | null;
  correlationId?: string | null;
  summary?: Record<string, string> | null;
};

type ParkingRealtimeOptions = {
  parkingLotId: string | null;
  enabled?: boolean;
  cardScansEnabled?: boolean;
  onEvent: (event: ParkingRealtimeEvent) => void;
  onCardScan?: (event: ParkingRealtimeEvent) => void;
  onConnectionChange?: (status: "connecting" | "connected" | "disconnected") => void;
  onReconnect: () => void;
  onError?: (error: Error) => void;
};

export function useParkingRealtime({
  enabled = true,
  cardScansEnabled = false,
  onError,
  onEvent,
  onCardScan,
  onConnectionChange,
  onReconnect,
  parkingLotId,
}: ParkingRealtimeOptions) {
  const handlers = useRef({ onEvent, onCardScan, onConnectionChange, onReconnect, onError });
  handlers.current = { onEvent, onCardScan, onConnectionChange, onReconnect, onError };

  useEffect(() => {
    if (!enabled || !parkingLotId) return;
    let active = true;
    let reconnected = false;
    const client = new Client({
      brokerURL: buildParkingWebSocketUrl(),
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      reconnectDelay: 5000,
      beforeConnect: async () => {
        const accessToken = await getValidAccessToken();
        if (!active || !accessToken) {
          client.deactivate();
          return;
        }
        client.connectHeaders = {
          Authorization: `Bearer ${accessToken}`,
        };
      },
      onConnect: () => {
        handlers.current.onConnectionChange?.("connected");
        if (reconnected) {
          handlers.current.onReconnect();
        }
        reconnected = true;
        client.subscribe(`/topic/parking-lots/${parkingLotId}`, (message) => {
          try {
            handlers.current.onEvent(JSON.parse(message.body) as ParkingRealtimeEvent);
          } catch {
            handlers.current.onError?.(new Error("Invalid parking realtime event"));
          }
        });
        if (cardScansEnabled) {
          client.subscribe(`/topic/parking-lots/${parkingLotId}/card-scans`, (message) => {
            try {
              const event = JSON.parse(message.body) as ParkingRealtimeEvent;
              if (event.eventType === "RFID_CARD_SCANNED") handlers.current.onCardScan?.(event);
            } catch {
              handlers.current.onError?.(new Error("Invalid RFID scan event"));
            }
          });
        }
      },
      onStompError: (frame) => {
        handlers.current.onConnectionChange?.("disconnected");
        handlers.current.onError?.(
          new Error(frame.body || frame.headers.message || "Parking realtime error"),
        );
      },
      onWebSocketError: () => {
        handlers.current.onConnectionChange?.("disconnected");
        handlers.current.onError?.(new Error("Parking realtime connection error"));
      },
      onWebSocketClose: () => {
        if (active) handlers.current.onConnectionChange?.("disconnected");
      },
    });

    const unsubscribeTokenChange = subscribeAccessTokenChanged(() => {
      if (!active) return;
      void client.deactivate().then(() => {
        if (!active) return;
        client.reconnectDelay = 5000;
        handlers.current.onConnectionChange?.("connecting");
        client.activate();
      });
    });
    handlers.current.onConnectionChange?.("connecting");
    client.activate();
    return () => {
      active = false;
      unsubscribeTokenChange();
      client.reconnectDelay = 0;
      void client.deactivate();
    };
  }, [enabled, parkingLotId, cardScansEnabled]);
}

function buildParkingWebSocketUrl() {
  const apiUrl = new URL(appConfig.apiBaseUrl, window.location.origin);
  const protocol = apiUrl.protocol === "https:" ? "wss:" : "ws:";
  const basePath = apiUrl.pathname.replace(/\/api\/?$/, "");
  return `${protocol}//${apiUrl.host}${basePath}/ws`;
}
