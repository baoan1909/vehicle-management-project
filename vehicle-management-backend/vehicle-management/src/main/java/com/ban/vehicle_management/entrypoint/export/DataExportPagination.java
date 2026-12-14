package com.ban.vehicle_management.entrypoint.export;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** HTTP export representation: reuse the original scoped loader for every page. */
public final class DataExportPagination {
    private static final int BATCH_SIZE = 100;
    private static final int MAX_ROWS = 500_000;
    private DataExportPagination() { }

    public static boolean fullList() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                && attributes.getRequest().getAttribute(DataExportRequest.DATASET_ATTRIBUTE) != null
                && !"page".equals(attributes.getRequest().getParameter("exportScope"));
    }

    public static <T> Page<T> pages(Pageable pageable, Function<Pageable, Page<T>> loader) {
        if (!fullList()) return loader.apply(pageable);
        List<T> rows = new ArrayList<>();
        for (int index = 0; ; index++) {
            Page<T> page = loader.apply(PageRequest.of(index, BATCH_SIZE, pageable.getSort()));
            rows.addAll(page.getContent());
            checkSize(rows.size());
            if (page.isLast()) break;
        }
        return new PageImpl<>(rows);
    }

    public static <T> List<T> lists(int page, int size, BiFunction<Integer, Integer, List<T>> loader) {
        if (!fullList()) return loader.apply(page, size);
        List<T> rows = new ArrayList<>();
        for (int index = 0; ; index++) {
            List<T> batch = loader.apply(index, BATCH_SIZE);
            rows.addAll(batch);
            checkSize(rows.size());
            if (batch.size() < BATCH_SIZE) break;
        }
        return rows;
    }

    public static <P, T> P customPage(int page, int size, BiFunction<Integer, Integer, P> loader,
                                     Function<P, List<T>> content, Function<DataExportPage<T>, P> combined) {
        if (!fullList()) return loader.apply(page, size);
        List<T> rows = lists(0, BATCH_SIZE, (next, batch) -> content.apply(loader.apply(next, batch)));
        return combined.apply(new DataExportPage<>(rows, 0, rows.size(), rows.size(), rows.isEmpty() ? 0 : 1, true, true));
    }

    public static <T> T list(Supplier<T> ordinary, Supplier<T> export) {
        return fullList() ? export.get() : ordinary.get();
    }

    private static void checkSize(int size) {
        if (size > MAX_ROWS) throw new IllegalArgumentException("Danh sách vượt 500.000 dòng. Vui lòng thu hẹp bộ lọc để xuất đủ dữ liệu.");
    }
}
