package com.ban.vehicle_management.application.system.dataexport.model;

import java.util.List;

public record ExportSelection(String format, String scope, List<String> columns, List<String> rowKeys,
                              List<Filter> filters, List<Order> sort, List<Filter> contextFilters) {
    public record Filter(List<String> fields, String operator, List<String> values) { }
    public record Order(String field, boolean descending) { }
}
