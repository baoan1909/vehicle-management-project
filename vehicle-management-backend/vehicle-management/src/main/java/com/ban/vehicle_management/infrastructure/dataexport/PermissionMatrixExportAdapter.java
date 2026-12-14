package com.ban.vehicle_management.infrastructure.dataexport;

import com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn;
import com.ban.vehicle_management.application.iam.permission.port.in.PermissionPortIn;
import com.ban.vehicle_management.application.system.dataexport.model.ExportColumn;
import com.ban.vehicle_management.infrastructure.persistence.database.repository.iam.PermissionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class PermissionMatrixExportAdapter {
    private final PermissionRepository repository;
    private final PermissionPortIn permissionPort;
    private final CurrentAccountPortIn account;
    private final Labels labels;

    public PermissionMatrixExportAdapter(PermissionRepository repository, PermissionPortIn permissionPort,
                                         CurrentAccountPortIn account, ObjectMapper mapper) throws IOException {
        this.repository = repository; this.permissionPort = permissionPort; this.account = account;
        try (var input = new ClassPathResource("exports/permission-matrix-labels.json").getInputStream()) {
            labels = mapper.readValue(input, Labels.class);
        }
    }

    public List<ExportColumn> columns() {
        Set<String> actions = repository.findAll().stream().map(permission -> parse(permission.getPermissionCode()).action())
                .collect(Collectors.toCollection(TreeSet::new));
        List<String> ordered = new ArrayList<>(labels.fixedActions());
        actions.stream().filter(action -> !ordered.contains(action)).forEach(ordered::add);
        List<ExportColumn> columns = new ArrayList<>();
        columns.add(new ExportColumn("module", "Module", "moduleLabel", "text", null));
        ordered.forEach(action -> columns.add(new ExportColumn(action, labels.actions().getOrDefault(action.toUpperCase(Locale.ROOT), "Thao tác khác"), action, "text", null)));
        return columns;
    }

    public List<Map<String, Object>> rows(List<Map<String, Object>> assigned) {
        Set<String> granted = assigned.stream().map(permission -> String.valueOf(permission.get("permissionCode"))).collect(Collectors.toSet());
        List<String> catalog = account.hasPermission("PERMISSION_READ_ALL")
                ? permissionPort.getPermissions(null).stream().map(permission -> permission.getPermissionCode()).toList()
                : new ArrayList<>(granted);
        Map<String, Map<String, Object>> modules = new LinkedHashMap<>();
        for (String code : catalog) {
            Parsed parsed = parse(code);
            String key = parsed.module() + ":" + parsed.scope();
            Map<String, Object> module = modules.computeIfAbsent(key, ignored -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("moduleKey", key); row.put("scope", parsed.scope());
                String name = labels.modules().getOrDefault(parsed.module(), "Chức năng khác");
                row.put("moduleLabel", name + ("ALL".equals(parsed.scope()) ? "" : " / " + labels.scopes().getOrDefault(parsed.scope(), "Phạm vi khác")));
                return row;
            });
            module.put(parsed.action(), granted.contains(code) ? "Có" : "Không");
        }
        var collator = java.text.Collator.getInstance(Locale.forLanguageTag("vi"));
        return modules.values().stream().sorted((left, right) -> collator.compare(left.get("moduleLabel"), right.get("moduleLabel"))).toList();
    }

    private Parsed parse(String code) {
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        String scope = labels.knownScopes().stream().filter(item -> normalized.endsWith("_" + item)).findFirst().orElse("ALL");
        String withoutScope = normalized.endsWith("_" + scope) ? normalized.substring(0, normalized.length() - scope.length() - 1) : normalized;
        String action = labels.knownActions().stream().filter(item -> withoutScope.endsWith("_" + item)).findFirst()
                .orElse(withoutScope.substring(withoutScope.lastIndexOf('_') + 1));
        String module = withoutScope.endsWith("_" + action) ? withoutScope.substring(0, withoutScope.length() - action.length() - 1) : withoutScope;
        return new Parsed(module, action.toLowerCase(Locale.ROOT), scope);
    }

    private record Parsed(String module, String action, String scope) { }
    private record Labels(Map<String, String> modules, Map<String, String> actions, Map<String, String> scopes,
                          List<String> knownActions, List<String> knownScopes, List<String> fixedActions) { }
}
