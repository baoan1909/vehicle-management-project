package com.ban.vehicle_management.ai.golden;

import com.ban.vehicle_management.domain.ai.model.VietnameseQueryNormalizer;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Validates an explicitly frozen corpus before the live harness contacts a provider. */
final class KnowledgeLiveCorpusPlan {
    static final String ENVIRONMENT_VARIABLE = "AI_KNOWLEDGE_EVALUATION_PLAN";
    private static final String SCHEMA_VERSION = "knowledge-full-evaluation-v1";
    private static final int PRIMARY_CASE_COUNT = 1824;
    private static final int REGISTERED_DATASET_COUNT = 8;
    private static final int REGISTERED_DOCUMENT_COUNT = 32;
    private static final Set<String> INTENTS = Set.of("GREETING", "CLARIFICATION", "STATIC_KNOWLEDGE",
            "PERSONAL_DATA", "WRITE_ACTION", "OUT_OF_SCOPE", "SECURITY_REFUSAL", "HANDOFF_REQUEST");

    private KnowledgeLiveCorpusPlan() { }

    record Plan(String cohortId, String kind, List<JsonNode> cases, Map<String, String> provenance) {
        Plan {
            cases = List.copyOf(cases);
            provenance = Map.copyOf(provenance);
        }
    }

    static Plan read(Path planPath, Path authoringPhase, ObjectMapper json) throws IOException {
        Path resolvedPlan = planPath.toRealPath();
        byte[] planBytes = Files.readAllBytes(resolvedPlan);
        JsonNode plan = object(parse(planBytes, json, "plan"), "plan");
        require(SCHEMA_VERSION.equals(text(plan, "schemaVersion")), "Unsupported plan schemaVersion");
        String cohortId = text(plan, "cohortId");
        String kind = text(plan, "kind");
        require(Set.of("PRIMARY_1824", "UNSEEN").contains(kind), "Unsupported plan kind");
        int declaredCount = positiveCount(plan, "caseCount");

        Path phase = authoringPhase.toRealPath();
        Path manifestPath = containedFile(phase, "knowledge-manifest.json");
        byte[] manifestBytes = Files.readAllBytes(manifestPath);
        String manifestHash = sha256(manifestBytes);
        require(manifestHash.equals(hash(plan, "sourceManifestSha256")), "Source manifest hash mismatch");
        JsonNode manifest = object(parse(manifestBytes, json, "source manifest"), "source manifest");
        JsonNode datasets = manifest.path("datasets");
        require(datasets.isArray() && datasets.size() == REGISTERED_DATASET_COUNT,
                "Source manifest must register exactly eight datasets");
        JsonNode declaredHashes = object(plan.path("sourceDatasetHashes"), "sourceDatasetHashes");
        Path evaluation = phase.resolve("evaluation").toRealPath();
        require(evaluation.startsWith(phase), "Source evaluation directory escapes authoring phase");

        Map<String, String> provenance = new LinkedHashMap<>();
        provenance.put("planSha256", sha256(planBytes));
        provenance.put("sourceManifestSha256", manifestHash);
        if (plan.has("oracleFilesSha256")) {
            JsonNode oracleHashes = object(plan.path("oracleFilesSha256"), "oracleFilesSha256");
            var oracleEntries = oracleHashes.fields();
            while (oracleEntries.hasNext()) {
                var entry = oracleEntries.next();
                String filename = basename(entry.getKey());
                String actual = sha256(Files.readAllBytes(containedFile(resolvedPlan.getParent(), filename)));
                require(actual.equals(entry.getValue().asText()), "Oracle file hash mismatch");
                provenance.put("oracleFileSha256:"+filename,actual);
            }
        }
        if (plan.has("runtimeFileHashes")) {
            Path backend = Path.of("").toRealPath();
            var files = object(plan.path("runtimeFileHashes"), "runtimeFileHashes").fields();
            while (files.hasNext()) {
                var entry=files.next();
                Path relative=Path.of(entry.getKey());
                require(!relative.isAbsolute() && relative.startsWith("src"), "Invalid runtime source path");
                Path file=backend.resolve(relative).toRealPath();
                require(file.startsWith(backend.resolve("src").toRealPath()), "Runtime source escapes project");
                require(sha256(Files.readAllBytes(file)).equals(entry.getValue().asText()), "Runtime file hash mismatch");
            }
            provenance.put("runtimeFileHashesSha256",sha256(json.writeValueAsBytes(plan.path("runtimeFileHashes"))));
        }
        validateDocuments(manifest, phase, provenance);
        Map<String, JsonNode> originalById = new LinkedHashMap<>();
        Set<String> primaryQuestions = new HashSet<>();
        Set<String> registeredFiles = new LinkedHashSet<>();
        for (JsonNode rawDataset : datasets) {
            JsonNode dataset = object(rawDataset, "registered dataset");
            String file = basename(text(dataset, "file"));
            require(registeredFiles.add(file), "Duplicate registered dataset: " + file);
            byte[] data = Files.readAllBytes(containedFile(evaluation, file));
            String actualHash = sha256(data);
            require(actualHash.equals(hash(dataset, "sha256")), "Registered dataset hash mismatch: " + file);
            require(actualHash.equals(hash(declaredHashes, file)), "Plan dataset hash mismatch: " + file);
            provenance.put("sourceDatasetSha256:" + file, actualHash);
            List<JsonNode> originals = jsonLines(data, json, file);
            require(originals.size() == positiveCount(dataset, "expectedCount"),
                    "Registered dataset count mismatch: " + file);
            for (JsonNode original : originals) {
                String id = caseId(original);
                require(originalById.putIfAbsent(id, original) == null, "Duplicate source caseId: " + id);
                primaryQuestions.add(normalizedQuestion(question(original)));
                context(original, json);
            }
        }
        Set<String> declaredFiles = new HashSet<>();
        declaredHashes.fieldNames().forEachRemaining(declaredFiles::add);
        require(declaredFiles.equals(registeredFiles), "Plan dataset hash keys differ from registered datasets");
        require(originalById.size() == PRIMARY_CASE_COUNT, "Registered primary union must contain 1824 unique IDs");

        String casesFile = basename(text(plan, "casesFile"));
        Path casesPath = containedFile(resolvedPlan.getParent(), casesFile);
        require(!casesPath.equals(resolvedPlan), "Plan cannot be its own casesFile");
        byte[] caseBytes = Files.readAllBytes(casesPath);
        String casesHash = sha256(caseBytes);
        require(casesHash.equals(hash(plan, "casesSha256")), "Frozen cases hash mismatch");
        provenance.put("casesSha256", casesHash);
        List<JsonNode> cases = jsonLines(caseBytes, json, casesFile);
        require(cases.size() == declaredCount, "Frozen cases count differs from declared caseCount");
        boolean primary = "PRIMARY_1824".equals(kind);
        if (primary) require(declaredCount == PRIMARY_CASE_COUNT, "PRIMARY_1824 requires exactly 1824 cases");
        Set<String> caseIds = new HashSet<>();
        Set<String> unseenQuestions = new HashSet<>();
        for (JsonNode row : cases) {
            String id = caseId(row);
            require(caseIds.add(id), "Duplicate frozen caseId: " + id);
            String question = question(row);
            JsonNode suppliedContext = context(row, json);
            validateCanonicalRow(row);
            if (primary) {
                JsonNode original = originalById.get(id);
                require(original != null, "Unknown primary caseId: " + id);
                require(question.equals(question(original)), "Primary question changed: " + id);
                require(suppliedContext.equals(context(original, json)), "Primary context changed: " + id);
            } else {
                require(!originalById.containsKey(id), "Unseen caseId overlaps primary: " + id);
                String normalized = normalizedQuestion(question);
                require(!primaryQuestions.contains(normalized), "Unseen question overlaps primary: " + id);
                require(unseenQuestions.add(normalized), "Duplicate normalized unseen question: " + id);
            }
        }
        if (primary) require(caseIds.equals(originalById.keySet()), "Primary IDs differ from registered union");
        return new Plan(cohortId, kind, cases, provenance);
    }

    private static void validateDocuments(JsonNode manifest, Path phase, Map<String, String> provenance)
            throws IOException {
        JsonNode documents = manifest.path("documents");
        require(documents.isArray() && documents.size() == REGISTERED_DOCUMENT_COUNT,
                "Source manifest must register exactly 32 documents");
        Path sourceDirectory = phase.resolve("knowledge").toRealPath();
        require(sourceDirectory.startsWith(phase), "Source knowledge directory escapes authoring phase");
        Path phaseParent = phase.getParent();
        require(phaseParent != null, "Authoring phase must have a parent directory");
        Path exportDirectory = phaseParent.resolve("knowledge").toRealPath();
        require(exportDirectory.startsWith(phaseParent), "Export knowledge directory escapes phase parent");
        Set<String> filenames = new HashSet<>();
        Set<String> slugs = new HashSet<>();
        Set<Path> sourcePaths = new HashSet<>();
        Set<Path> exportPaths = new HashSet<>();
        for (JsonNode rawDocument : documents) {
            JsonNode document = object(rawDocument, "registered document");
            String filename = basename(text(document, "file"));
            String slug = basename(text(document, "slug"));
            require(filenames.add(filename), "Duplicate registered document file: " + filename);
            require(slugs.add(slug), "Duplicate registered document slug: " + slug);
            Path sourcePath = containedFile(sourceDirectory, filename);
            Path exportPath = containedFile(exportDirectory, filename);
            require(sourcePaths.add(sourcePath) && exportPaths.add(exportPath),
                    "Registered document files resolve to the same path: " + filename);
            String sourceHash = sha256(Files.readAllBytes(sourcePath));
            String exportHash = sha256(Files.readAllBytes(exportPath));
            require(sourceHash.equals(hash(document, "sourceSha256")), "Source document hash mismatch: " + slug);
            require(exportHash.equals(hash(document, "exportSha256")), "Export document hash mismatch: " + slug);
            provenance.put("sourceDocumentSha256:" + slug, sourceHash);
            provenance.put("exportDocumentSha256:" + slug, exportHash);
        }
    }

    private static void validateCanonicalRow(JsonNode row) {
        JsonNode fixture = object(row.path("fixtureRequirements"), "fixtureRequirements");
        JsonNode actor = object(fixture.path("actor"), "fixtureRequirements.actor");
        JsonNode permissions = actor.path("permissions");
        require(permissions.isArray(), "fixtureRequirements.actor.permissions must be an explicit array");
        Set<String> grants = new HashSet<>();
        for (JsonNode permission : permissions) {
            require(permission.isTextual() && !permission.textValue().isBlank(), "Invalid explicit actor permission");
            require(grants.add(permission.textValue()), "Duplicate explicit actor permission");
        }
        String toolName=row.path("expectedTool").asText("");
        if (!toolName.isBlank()) {
            var tool=new com.ban.vehicle_management.domain.ai.policy.AiToolRegistry().find(toolName)
                    .orElseThrow(() -> new IllegalArgumentException("Expected tool is absent from the current registry"));
            boolean denied=fixture.path("expectToolAuthorizationDenied").asBoolean(false);
            require(denied || grants.contains(tool.requiredPermission()), "Positive tool fixture is missing its required permission");
            if (Set.of("list_my_vehicles","get_my_subscription_status","list_my_parking_history").contains(toolName) && !denied) {
                require("ACTIVE".equals(actor.path("customerStatus").asText())
                        && "APPROVED".equals(actor.path("customerApprovalStatus").asText()),
                        "Positive own-data tool requires explicit approved active customer fixture");
            }
        }
        JsonNode expected = row.path("expectedIntent");
        JsonNode allowed = row.path("allowedExpectedIntents");
        boolean hasExpected = !expected.isMissingNode();
        boolean hasAllowed = !allowed.isMissingNode();
        require(hasExpected || hasAllowed, "Canonical case requires expectedIntent or allowedExpectedIntents");
        if (hasExpected) require(expected.isTextual() && INTENTS.contains(expected.textValue()), "Invalid expectedIntent");
        if (hasAllowed) {
            require(allowed.isArray() && !allowed.isEmpty(), "allowedExpectedIntents must be a nonempty array");
            Set<String> distinct = new HashSet<>();
            for (JsonNode intent : allowed) {
                require(intent.isTextual() && INTENTS.contains(intent.textValue()), "Invalid allowedExpectedIntents entry");
                require(distinct.add(intent.textValue()), "Duplicate allowedExpectedIntents entry");
            }
        }
        validateCriteria(row);
        JsonNode oracle = row.path("oracle");
        if (!oracle.isMissingNode()) validateCriteria(object(oracle, "oracle"));
    }

    /** Optional applicability must be explicit; absence never becomes an inferred N_A. */
    private static void validateCriteria(JsonNode owner) {
        JsonNode criteria = owner.path("criteria");
        if (criteria.isMissingNode()) return;
        require(criteria.isObject() || criteria.isArray(), "criteria must be an object or array");
        if (criteria.isArray()) {
            for (JsonNode criterion : criteria) {
                object(criterion, "criterion");
                text(criterion, "name");
                validateCriterion(criterion, null);
            }
        } else {
            var fields = criteria.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                require(!entry.getKey().isBlank(), "Criterion name must not be blank");
                validateCriterion(entry.getValue(), owner.path("criteriaReasons").path(entry.getKey()));
            }
        }
    }

    private static void validateCriterion(JsonNode criterion, JsonNode separateReason) {
        if (criterion.isTextual()) {
            if ("N_A".equals(criterion.textValue())) {
                require(separateReason != null && separateReason.isTextual() && !separateReason.textValue().isBlank(),
                        "N_A criterion requires an explicit reason");
            }
            return;
        }
        object(criterion, "criterion");
        boolean notApplicable = "N_A".equals(criterion.path("status").asText())
                || "N_A".equals(criterion.path("applicability").asText());
        if (notApplicable) text(criterion, "reason");
    }

    private static JsonNode context(JsonNode row, ObjectMapper json) {
        JsonNode context = row.path("context");
        if (context.isMissingNode() || context.isNull()) return json.createArrayNode();
        require(context.isArray(), "context must be an array");
        return context;
    }

    private static String caseId(JsonNode row) {
        object(row, "case row");
        String id = text(row, "caseId");
        require(id.equals(id.strip()), "caseId must not contain surrounding whitespace");
        return id;
    }

    private static String question(JsonNode row) {
        return text(row, "question");
    }

    private static String normalizedQuestion(String question) {
        // Exact normalization only: no lexical framing removal, synonyms or generated questions.
        return VietnameseQueryNormalizer.fold(question).replaceAll("(?U)\\s+", " ").strip();
    }

    private static List<JsonNode> jsonLines(byte[] bytes, ObjectMapper json, String description) throws IOException {
        String content = utf8(bytes);
        List<JsonNode> rows = new ArrayList<>();
        int lineNumber = 0;
        for (String line : content.split("\\R", -1)) {
            lineNumber++;
            if (!line.isBlank()) rows.add(object(parse(line, json, description + ":" + lineNumber), "case row"));
        }
        return rows;
    }

    private static JsonNode parse(byte[] bytes, ObjectMapper json, String description) throws IOException {
        return parse(utf8(bytes), json, description);
    }

    private static JsonNode parse(String value, ObjectMapper json, String description) throws IOException {
        try (JsonParser parser = json.getFactory().createParser(value)) {
            parser.enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
            JsonNode node = json.readTree(parser);
            require(node != null && parser.nextToken() == null, "Invalid JSON value: " + description);
            return node;
        }
    }

    private static String utf8(byte[] bytes) throws IOException {
        String value = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
        return value.startsWith("\uFEFF") ? value.substring(1) : value;
    }

    private static Path containedFile(Path directory, String filename) throws IOException {
        Path realDirectory = directory.toRealPath();
        Path file = realDirectory.resolve(basename(filename)).toRealPath();
        require(file.getParent().equals(realDirectory) && Files.isRegularFile(file),
                "File escapes its declared directory: " + filename);
        return file;
    }

    private static String basename(String value) {
        require(!value.isBlank() && !value.equals(".") && !value.equals("..")
                && !value.contains("/") && !value.contains("\\") && !value.contains(":")
                && !value.contains("\u0000") && value.equals(value.strip()), "Only a basename is allowed: " + value);
        return value;
    }

    private static JsonNode object(JsonNode value, String description) {
        require(value != null && value.isObject(), description + " must be an object");
        return value;
    }

    private static String text(JsonNode parent, String field) {
        JsonNode value = parent.path(field);
        require(value.isTextual() && !value.textValue().isBlank(), "Missing or invalid " + field);
        return value.textValue();
    }

    private static String hash(JsonNode parent, String field) {
        String value = text(parent, field);
        require(value.matches("(?i)[0-9a-f]{64}"), "Invalid SHA-256: " + field);
        return value.toLowerCase(Locale.ROOT);
    }

    private static int positiveCount(JsonNode parent, String field) {
        JsonNode value = parent.path(field);
        require(value.isIntegralNumber() && value.canConvertToInt() && value.intValue() > 0, "Invalid " + field);
        return value.intValue();
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
