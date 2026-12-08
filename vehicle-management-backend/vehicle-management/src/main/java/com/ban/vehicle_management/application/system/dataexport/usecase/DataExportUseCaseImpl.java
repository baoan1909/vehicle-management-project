package com.ban.vehicle_management.application.system.dataexport.usecase;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.system.dataexport.model.*;
import com.ban.vehicle_management.application.system.dataexport.port.in.DataExportPortIn;
import com.ban.vehicle_management.application.system.dataexport.port.out.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
public class DataExportUseCaseImpl implements DataExportPortIn {
    private final CurrentAccountPortIn currentAccount;
    private final DataExportCatalogPortOut catalog;
    private final DataExportWriterPortOut writer;
    private final DataExportProjectionPortOut projection;

    public DataExportUseCaseImpl(CurrentAccountPortIn currentAccount, DataExportCatalogPortOut catalog,
                                DataExportWriterPortOut writer, DataExportProjectionPortOut projection) {
        this.currentAccount = currentAccount;
        this.catalog = catalog;
        this.writer = writer;
        this.projection = projection;
    }

    @Override
    public List<ExportDataset> availableDatasets() {
        return catalog.datasets().stream().filter(this::canRead).toList();
    }

    @Override
    public ExportDataset requireDataset(String id) {
        ExportDataset dataset = catalog.datasets().stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Danh sách xuất dữ liệu không hợp lệ"));
        if (!canRead(dataset)) throw new AccessDeniedException("Không có quyền xuất danh sách này");
        return dataset;
    }

    private boolean canRead(ExportDataset dataset) {
        return dataset.permissionGroups().stream()
                .allMatch(group -> group.stream().anyMatch(currentAccount::hasPermission));
    }

    @Override
    public ExportTable select(ExportDataset dataset, ExportSelection selection, List<Map<String, Object>> rows) {
        requireDataset(dataset.id());
        if (selection.format() == null || selection.scope() == null || !Set.of("excel", "csv", "pdf", "count").contains(selection.format())
                || !Set.of("page", "filtered", "all").contains(selection.scope())) {
            throw new IllegalArgumentException("Định dạng hoặc phạm vi xuất không hợp lệ");
        }
        Map<String, ExportColumn> allowed = dataset.columns().stream()
                .collect(Collectors.toMap(ExportColumn::key, c -> c));
        List<String> keys = selection.columns();
        if (keys == null || keys.isEmpty() || keys.stream().anyMatch(k -> !allowed.containsKey(k))
                || new HashSet<>(keys).size() != keys.size()) {
            throw new IllegalArgumentException("Vui lòng chọn các cột dữ liệu hợp lệ");
        }
        List<ExportColumn> columns = keys.stream().map(allowed::get).toList();
        List<ExportSelection.Filter> context = selection.contextFilters() == null ? List.of() : selection.contextFilters();
        List<ExportSelection.Filter> filters = new ArrayList<>(context);
        if (selection.filters() != null) filters.addAll(selection.filters());
        Set<String> filterFields = new HashSet<>(dataset.filterFields());
        dataset.columns().forEach(c -> filterFields.add(c.path()));
        if (filters.size() > 100) throw new IllegalArgumentException("Quá nhiều điều kiện lọc xuất dữ liệu");
        for (var filter : filters) {
            if (filter == null || filter.operator() == null || filter.fields() == null || filter.fields().isEmpty() || !filterFields.containsAll(filter.fields())
                    || !Set.of("eq", "in", "contains", "gte", "lte", "empty", "notEmpty", "effectiveOn").contains(filter.operator())
                    || filter.values() == null || filter.values().size() > 1000 || filter.values().stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Bộ lọc xuất dữ liệu không hợp lệ");
            }
        }
        if (rows.size() > 500_000) throw new IllegalArgumentException("Danh sách vượt 500.000 dòng. Vui lòng thu hẹp bộ lọc để xuất đủ dữ liệu.");
        List<Map<String, Object>> selected = new ArrayList<>(projection.enrich(dataset.id(), rows, context));
        if (!"all".equals(selection.scope())) {
            selected.removeIf(row -> filters.stream().anyMatch(f -> !matches(row, f)));
        } else {
            selected.removeIf(row -> context.stream().anyMatch(f -> !matches(row, f)));
        }
        if ("page".equals(selection.scope())) {
            if (selection.rowKeys() == null || selection.rowKeys().size() > 1000) {
                throw new IllegalArgumentException("Thiếu các dòng của trang hiện tại");
            }
            Map<String, Integer> positions = new HashMap<>();
            for (String key : selection.rowKeys()) positions.putIfAbsent(key, positions.size());
            selected.removeIf(row -> !positions.containsKey(text(value(row, dataset.rowKey()))));
            selected.sort(Comparator.comparingInt(row -> positions.get(text(value(row, dataset.rowKey())))));
        } else if (selection.sort() != null) {
            Comparator<Map<String, Object>> comparator = (a, b) -> 0;
            for (var order : selection.sort()) {
                if (!allowed.containsKey(order.field())) throw new IllegalArgumentException("Cột sắp xếp không hợp lệ");
                String path = allowed.get(order.field()).path();
                Comparator<Map<String, Object>> next = Comparator.comparing(row -> text(value(row, path)),
                        String.CASE_INSENSITIVE_ORDER);
                comparator = comparator.thenComparing(order.descending() ? next.reversed() : next);
            }
            selected.sort(comparator);
        }
        if ("count".equals(selection.format())) {
            return new ExportTable(dataset.title(), columns, java.util.Collections.nCopies(selected.size(), List.of()));
        }
        List<List<Object>> result = selected.stream().map(row -> columns.stream().map(c -> {
            Object raw = value(row, c.path());
            return c.labels() == null ? raw : c.labels().getOrDefault(text(raw), text(raw));
        }).toList()).toList();
        return new ExportTable(dataset.title(), columns, result);
    }

    @Override
    public ExportFile write(ExportDataset dataset, ExportSelection selection, ExportTable table) {
        requireDataset(dataset.id());
        return writer.write(dataset.id(), selection.format(), table);
    }

    private boolean matches(Map<String, Object> row, ExportSelection.Filter filter) {
        if ("effectiveOn".equals(filter.operator())) {
            if (filter.fields().size() != 2 || filter.values().size() != 1) throw new IllegalArgumentException("Ngày hiệu lực không hợp lệ");
            String start = text(value(row, filter.fields().get(0)));
            String end = text(value(row, filter.fields().get(1)));
            String day = filter.values().getFirst();
            return (start.isEmpty() || start.compareTo(day) <= 0) && (end.isEmpty() || end.compareTo(day) >= 0);
        }
        return filter.fields().stream().anyMatch(field -> {
            Object raw = value(row, field);
            String actual = normalized(text(raw));
            return switch (filter.operator()) {
                case "empty" -> actual.isEmpty();
                case "notEmpty" -> !actual.isEmpty();
                case "eq", "in" -> filter.values().stream().anyMatch(v -> actual.equals(normalized(v)));
                case "contains" -> filter.values().stream().anyMatch(v -> actual.contains(normalized(v)));
                case "gte" -> !actual.isEmpty() && filter.values().size() == 1 && actual.compareTo(normalized(filter.values().getFirst())) >= 0;
                case "lte" -> !actual.isEmpty() && filter.values().size() == 1 && actual.compareTo(normalized(filter.values().getFirst())) <= 0;
                default -> false;
            };
        });
    }

    public static Object value(Map<String, Object> row, String path) {
        if (path.contains("+")) return Arrays.stream(path.split("\\+")).map(part -> text(value(row, part)))
                .collect(Collectors.joining(":"));
        // Paths come exclusively from the server's catalog, including fallback display values.
        for (String alternative : path.split("\\|")) {
            Object current = row;
            for (String segment : alternative.split("\\.")) {
                current = current instanceof Map<?, ?> map ? map.get(segment) : null;
            }
            if (current != null && !text(current).isBlank()) return current;
        }
        return "";
    }

    private static String text(Object value) { return value == null ? "" : String.valueOf(value); }
    private static String normalized(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
