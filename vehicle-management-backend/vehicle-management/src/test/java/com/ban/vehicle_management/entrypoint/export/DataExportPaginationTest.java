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
}
