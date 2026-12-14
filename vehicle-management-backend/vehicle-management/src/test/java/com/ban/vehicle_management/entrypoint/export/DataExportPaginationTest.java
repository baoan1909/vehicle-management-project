package com.ban.vehicle_management.entrypoint.export;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import static org.junit.jupiter.api.Assertions.*;

class DataExportPaginationTest {
    @AfterEach void cleanup() { RequestContextHolder.resetRequestAttributes(); }
    void exporting(String scope) {
        var request = new MockHttpServletRequest();
        request.setAttribute(DataExportRequest.DATASET_ATTRIBUTE, true);
        request.setParameter("exportScope", scope);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    @Test void completeExportIncludesRowsAfterFiveThousand() {
        exporting("filtered");
        AtomicInteger calls = new AtomicInteger();
        var result = DataExportPagination.lists(2, 5, (page, size) -> {
            calls.incrementAndGet();
            return IntStream.range(page * size, Math.min((page + 1) * size, 5203)).boxed().toList();
        });
        assertEquals(5203, result.size());
        assertEquals(5202, result.getLast());
        assertEquals(53, calls.get());
    }
    @Test void pageExportKeepsRequestedPageAndSize() {
        exporting("page");
        assertEquals(List.of(20, 10), DataExportPagination.lists(20, 10, List::of));
    }

    @Test void exportOnlyLoaderNeverRunsForOrdinaryRequest() {
        assertEquals("ordinary", DataExportPagination.list(() -> "ordinary", () -> { fail("Export bypassed ordinary loader"); return "export"; }));
        exporting("filtered");
        assertEquals("export", DataExportPagination.list(() -> { fail("Ordinary limit truncated export"); return "ordinary"; }, () -> "export"));
    }

    @Test void customExportMetadataUsesAllRowsAndGeneratedResponseMapping() {
        exporting("all");
        var mapper = org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.application.billing.invoice.mapper.InvoiceApiMapper.class);
        var result = DataExportPagination.customPage(9, 5,
                (page, size) -> new com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementPageResponse(
                        IntStream.range(page * size, Math.min((page + 1) * size, 203)).mapToObj(index ->
                                (com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementItemResponse) null).toList(),
                        page, size, 203, 3),
                com.ban.vehicle_management.entrypoint.dto.billing.invoice.response.InvoiceManagementPageResponse::items,
                mapper::toExportPageResponse);
        assertEquals(203, result.items().size()); assertEquals(0, result.page());
        assertEquals(203, result.size()); assertEquals(203L, result.totalElements()); assertEquals(1, result.totalPages());
    }
}
