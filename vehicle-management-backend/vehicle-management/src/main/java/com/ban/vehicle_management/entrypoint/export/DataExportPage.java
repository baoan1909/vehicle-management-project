package com.ban.vehicle_management.entrypoint.export;

import java.util.List;

/** Transport metadata for a combined export, mapped into each endpoint's existing response. */
public record DataExportPage<T>(List<T> items, int page, int size, long totalElements,
        int totalPages, boolean first, boolean last) {}
