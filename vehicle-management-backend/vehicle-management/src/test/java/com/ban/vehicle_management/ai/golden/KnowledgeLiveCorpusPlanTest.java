package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KnowledgeLiveCorpusPlanTest {
    @Test void rejectsMissingPositiveToolPermissionAndLifecycleButAllowsDeclaredNegativeControl() throws Exception {
        Corpus c=corpus();
        c.rows().getFirst().put("expectedTool","list_my_parking_history");
        c.writeCases();
        assertThrows(IllegalArgumentException.class,()->KnowledgeLiveCorpusPlan.read(c.plan(),c.phase(),json));
        ((ObjectNode)c.rows().getFirst().path("fixtureRequirements").path("actor")).putArray("permissions").add("PARKING_SESSION_READ_OWN");
        c.writeCases();
        assertThrows(IllegalArgumentException.class,()->KnowledgeLiveCorpusPlan.read(c.plan(),c.phase(),json));
        ((ObjectNode)c.rows().getFirst().path("fixtureRequirements").path("actor")).put("customerStatus","ACTIVE").put("customerApprovalStatus","APPROVED");
        c.writeCases();
        assertEquals(1824,KnowledgeLiveCorpusPlan.read(c.plan(),c.phase(),json).cases().size());
        ((ObjectNode)c.rows().getFirst().path("fixtureRequirements")).put("expectToolAuthorizationDenied",true);
        ((ObjectNode)c.rows().getFirst().path("fixtureRequirements").path("actor")).putArray("permissions");
        c.writeCases();
        assertEquals(1824,KnowledgeLiveCorpusPlan.read(c.plan(),c.phase(),json).cases().size());
    }
    private final ObjectMapper json = new ObjectMapper();
    @TempDir Path directory;

    @Test
    void primaryPreservesLiteralInputsButAllowsIndependentlyReviewedOracleAndExplicitEmptyGrants() throws Exception {
        Corpus corpus = corpus();
        ObjectNode first = corpus.rows().getFirst();
        first.put("expectedIntent", "STATIC_KNOWLEDGE");
        first.putObject("oracle").put("canonicalIntent", "STATIC_KNOWLEDGE").put("sourceLogicalVersion", "2.2.0");
        ((ObjectNode) first.path("oracle")).putArray("sourceCodeRefs").add("verified-test-reference");
        first.remove("context"); // Missing and [] both mean no supplied history.
        ObjectNode second = corpus.rows().get(1);
        second.remove("expectedIntent");
        second.putArray("allowedExpectedIntents").add("STATIC_KNOWLEDGE").add("CLARIFICATION");
        corpus.writeCases();

        var plan = read(corpus);

        assertEquals("synthetic-primary", plan.cohortId());
        assertEquals("PRIMARY_1824", plan.kind());
        assertEquals(1824, plan.cases().size());
        assertEquals(75, plan.provenance().size());
        assertEquals(sha(Files.readAllBytes(corpus.plan())), plan.provenance().get("planSha256"));
        assertEquals(sha(Files.readAllBytes(corpus.phase().resolve("knowledge/document-0.md"))),
                plan.provenance().get("sourceDocumentSha256:document-0"));
        assertEquals(sha(Files.readAllBytes(corpus.phase().getParent().resolve("knowledge/document-31.md"))),
                plan.provenance().get("exportDocumentSha256:document-31"));
        assertEquals("LEGACY_AUTH_REGISTER_GUIDE", json.readTree(Files.readAllLines(corpus.phase()
                .resolve("evaluation/source-0.jsonl")).getFirst()).path("expectedIntent").asText());
        assertTrue(first.at("/fixtureRequirements/actor/permissions").isEmpty());
        assertFalse(plan.cases().getFirst().path("oracle").isMissingNode());
        assertThrows(UnsupportedOperationException.class, () -> plan.cases().clear());
    }

    @Test
    void declaredCountAndPrimarySizeMustBothBeExact() throws Exception {
        Corpus corpus = corpus();
        corpus.editPlan(plan -> plan.put("caseCount", 1823));
        reject(corpus, "declared caseCount");
        corpus.rows().removeLast();
        corpus.writeCases();
        reject(corpus, "exactly 1824");
    }

    @Test
    void duplicateAndUnknownPrimaryIdsAreRejected() throws Exception {
        Corpus corpus = corpus();
        String originalId = corpus.rows().get(1).path("caseId").asText();
        corpus.rows().get(1).put("caseId", corpus.rows().getFirst().path("caseId").asText());
        corpus.writeCases();
        reject(corpus, "Duplicate frozen caseId");
        corpus.rows().get(1).put("caseId", "unknown-primary");
        corpus.writeCases();
        reject(corpus, "Unknown primary caseId");
        corpus.rows().get(1).put("caseId", originalId);
    }

    @Test
    void aSemanticallyEquivalentRewordingCannotReplaceTheOriginalQuestion() throws Exception {
        Corpus corpus = corpus();
        corpus.rows().getFirst().put("question", "  Original question 0?  ");
        corpus.writeCases();
        reject(corpus, "Primary question changed");
    }

    @Test
    void noHistoryCanBeManufacturedFromScenarioOrDialogueMetadata() throws Exception {
        Corpus corpus = corpus();
        corpus.rows().getFirst().putArray("context").add("Assumed earlier question");
        corpus.writeCases();
        reject(corpus, "Primary context changed");
    }

    @Test
    void suppliedHistoryMustKeepItsLiteralContents() throws Exception {
        Corpus corpus = corpus();
        corpus.rows().get(1).putArray("context").add("changed earlier question");
        corpus.writeCases();
        reject(corpus, "Primary context changed");
    }

    @Test
    void manifestAndAllRegisteredDatasetHashesAreChecked() throws Exception {
        Corpus corpus = corpus();
        corpus.editPlan(plan -> plan.put("sourceManifestSha256", "0".repeat(64)));
        reject(corpus, "Source manifest hash mismatch");
        corpus.editPlan(plan -> plan.put("sourceManifestSha256", shaUnchecked(corpus.phase().resolve("knowledge-manifest.json"))));
        corpus.editPlan(plan -> ((ObjectNode) plan.path("sourceDatasetHashes")).put("source-7.jsonl", "0".repeat(64)));
        reject(corpus, "Plan dataset hash mismatch");
        corpus.editPlan(plan -> ((ObjectNode) plan.path("sourceDatasetHashes")).put("source-7.jsonl",
                shaUnchecked(corpus.phase().resolve("evaluation/source-7.jsonl"))));
        Files.writeString(corpus.phase().resolve("evaluation/source-7.jsonl"), "{}\n", StandardCharsets.UTF_8);
        reject(corpus, "Registered dataset hash mismatch");
    }

    @Test
    void authoringAndExportEditsWithoutManifestUpdatesAreRejected() throws Exception {
        Corpus corpus = corpus();
        Path source = corpus.phase().resolve("knowledge/document-7.md");
        byte[] originalSource = Files.readAllBytes(source);
        Files.writeString(source, "Changed authoring text without synchronization\n", StandardCharsets.UTF_8);
        reject(corpus, "Source document hash mismatch: document-7");
        Files.write(source, originalSource);
        Path export = corpus.phase().getParent().resolve("knowledge/document-31.md");
        Files.writeString(export, "Changed export without manifest update\n", StandardCharsets.UTF_8);
        reject(corpus, "Export document hash mismatch: document-31");
    }

    @Test
    void all32DocumentsMustBeRegistered() throws Exception {
        Corpus corpus = corpus();
        editManifest(corpus, manifest -> ((ArrayNode) manifest.path("documents")).remove(31));
        reject(corpus, "exactly 32 documents");
    }

    @Test
    void documentSlugsAndFilenamesMustBothBeUnique() throws Exception {
        Corpus corpus = corpus();
        editManifest(corpus, manifest -> ((ObjectNode) manifest.path("documents").get(1))
                .put("slug", "document-0"));
        reject(corpus, "Duplicate registered document slug");
        editManifest(corpus, manifest -> ((ObjectNode) manifest.path("documents").get(1))
                .put("slug", "document-1").put("file", "document-0.md"));
        reject(corpus, "Duplicate registered document file");
    }

    @Test
    void documentPathsMustRemainBasenames() throws Exception {
        Corpus corpus = corpus();
        editManifest(corpus, manifest -> ((ObjectNode) manifest.path("documents").get(0))
                .put("file", "../document-0.md"));
        reject(corpus, "Only a basename");
    }

    @Test
    void casesTamperingAndExtraDatasetHashKeysAreRejected() throws Exception {
        Corpus corpus = corpus();
        Files.writeString(corpus.cases(), "{}\n", StandardCharsets.UTF_8);
        reject(corpus, "Frozen cases hash mismatch");
        corpus.writeCases();
        corpus.editPlan(plan -> ((ObjectNode) plan.path("sourceDatasetHashes")).put("extra.jsonl", "0".repeat(64)));
        reject(corpus, "hash keys differ");
    }

    @Test
    void casesFileMustBeABasenameOnEitherOperatingSystem() throws Exception {
        Corpus corpus = corpus();
        for (String unsafe : List.of("../cases.jsonl", "nested/cases.jsonl", "..\\cases.jsonl", "C:cases.jsonl")) {
            corpus.editPlan(plan -> plan.put("casesFile", unsafe));
            reject(corpus, "Only a basename");
        }
    }

    @Test
    void registeredDatasetPathsCannotTraverseOutOfEvaluation() throws Exception {
        Corpus corpus = corpus();
        Path manifestPath = corpus.phase().resolve("knowledge-manifest.json");
        ObjectNode manifest = (ObjectNode) json.readTree(manifestPath.toFile());
        ((ObjectNode) manifest.path("datasets").get(0)).put("file", "../source-0.jsonl");
        json.writeValue(manifestPath.toFile(), manifest);
        corpus.editPlan(plan -> plan.put("sourceManifestSha256", shaUnchecked(manifestPath)));
        reject(corpus, "Only a basename");
    }

    @Test
    void fixturePermissionsMustBeExplicitAndMayNotComeFromSourceScope() throws Exception {
        Corpus corpus = corpus();
        ObjectNode first = corpus.rows().getFirst();
        first.remove("fixtureRequirements");
        first.put("expectedAccessScope", "CUSTOMER");
        first.put("documentSlug", "customer-guide");
        corpus.writeCases();
        reject(corpus, "fixtureRequirements");
        first.putObject("fixtureRequirements").putObject("actor").put("permissions", "AI_KNOWLEDGE_READ_CUSTOMER");
        corpus.writeCases();
        reject(corpus, "explicit array");
    }

    @Test
    void canonicalIntentMustUseTheExistingEnumTaxonomy() throws Exception {
        Corpus corpus = corpus();
        corpus.rows().getFirst().put("expectedIntent", "AUTH_REGISTER_GUIDE");
        corpus.writeCases();
        reject(corpus, "Invalid expectedIntent");
        corpus.rows().getFirst().remove("expectedIntent");
        corpus.rows().getFirst().putArray("allowedExpectedIntents").add("CAPABILITY_GAP");
        corpus.writeCases();
        reject(corpus, "Invalid allowedExpectedIntents");
    }

    @Test
    void nonObjectRowsAndNonArrayContextsAreRejected() throws Exception {
        Corpus corpus = corpus();
        Files.writeString(corpus.cases(), "[]\n", StandardCharsets.UTF_8);
        corpus.editPlan(plan -> plan.put("casesSha256", shaUnchecked(corpus.cases())));
        reject(corpus, "case row must be an object");
        corpus.rows().getFirst().put("context", "invented string history");
        corpus.writeCases();
        reject(corpus, "context must be an array");
    }

    @Test
    void notApplicableNeedsAnExplicitReasonRatherThanAnInferredExemption() throws Exception {
        Corpus corpus = corpus();
        ObjectNode oracle = corpus.rows().getFirst().putObject("oracle");
        oracle.putObject("criteria").putObject("handoff").put("status", "N_A");
        corpus.writeCases();
        reject(corpus, "reason");
        ((ObjectNode) oracle.at("/criteria/handoff")).put("reason", "This case asks only where a public screen is.");
        corpus.writeCases();
        assertEquals(1824, read(corpus).cases().size());
        oracle.putObject("criteria").put("confirmation", "N_A");
        corpus.writeCases();
        reject(corpus, "explicit reason");
    }

    @Test
    void unseenIsOnlyTheDeclaredExternalFileAndStillCarriesSourceProvenance() throws Exception {
        Corpus corpus = corpus();
        corpus.unseen(List.of(canonical("UNSEEN-1", "How can I compare two permitted help screens?"),
                canonical("UNSEEN-2", "Which safe error description should I provide?")));

        var plan = read(corpus);

        assertEquals("UNSEEN", plan.kind());
        assertEquals(2, plan.cases().size());
        assertEquals(75, plan.provenance().size());
        assertEquals("UNSEEN-1", plan.cases().getFirst().path("caseId").asText());
    }

    @Test
    void unseenCannotReusePrimaryIdsOrNormalizedLiteralQuestions() throws Exception {
        Corpus corpus = corpus();
        corpus.unseen(List.of(canonical("CASE-0", "A distinct question outside primary")));
        reject(corpus, "caseId overlaps primary");
        corpus.unseen(List.of(canonical("UNSEEN-1", "  ORIGINAL\t QUESTION   0?  ")));
        reject(corpus, "question overlaps primary");
        corpus.unseen(List.of(canonical("UNSEEN-1", "ĐĂNG KÝ AN TOÀN?"),
                canonical("UNSEEN-2", "dang   ky an toan?")));
        reject(corpus, "Duplicate normalized unseen question");
    }

    private KnowledgeLiveCorpusPlan.Plan read(Corpus corpus) throws IOException {
        return KnowledgeLiveCorpusPlan.read(corpus.plan(), corpus.phase(), json);
    }

    private void reject(Corpus corpus, String message) {
        var exception = assertThrows(IllegalArgumentException.class, () -> read(corpus));
        assertTrue(exception.getMessage().contains(message), exception.getMessage());
    }

    private void editManifest(Corpus corpus, Consumer<ObjectNode> change) throws IOException {
        Path manifestPath = corpus.phase().resolve("knowledge-manifest.json");
        ObjectNode manifest = (ObjectNode) json.readTree(manifestPath.toFile());
        change.accept(manifest);
        json.writeValue(manifestPath.toFile(), manifest);
        corpus.editPlan(plan -> plan.put("sourceManifestSha256", shaUnchecked(manifestPath)));
    }

    private ObjectNode canonical(String id, String question) {
        ObjectNode row = json.createObjectNode().put("caseId", id).put("question", question)
                .put("expectedIntent", "STATIC_KNOWLEDGE");
        row.putArray("context");
        row.putObject("fixtureRequirements").putObject("actor").putArray("permissions");
        return row;
    }

    private Corpus corpus() throws IOException {
        Path phase = Files.createDirectories(directory.resolve("authoring"));
        Path evaluation = Files.createDirectories(phase.resolve("evaluation"));
        Path frozen = Files.createDirectories(directory.resolve("frozen"));
        ObjectNode manifest = json.createObjectNode();
        Path sourceDocuments = Files.createDirectories(phase.resolve("knowledge"));
        Path exportDocuments = Files.createDirectories(phase.getParent().resolve("knowledge"));
        var documents = manifest.putArray("documents");
        for (int index = 0; index < 32; index++) {
            String filename = "document-" + index + ".md";
            byte[] source = ("Authoring document " + index + "\n").getBytes(StandardCharsets.UTF_8);
            byte[] exported = ("Exported document " + index + "\n").getBytes(StandardCharsets.UTF_8);
            Files.write(sourceDocuments.resolve(filename), source);
            Files.write(exportDocuments.resolve(filename), exported);
            documents.addObject().put("slug", "document-" + index).put("file", filename)
                    .put("sourceSha256", sha(source)).put("exportSha256", sha(exported));
        }
        var datasets = manifest.putArray("datasets");
        ObjectNode hashes = json.createObjectNode();
        List<ObjectNode> rows = new ArrayList<>();
        for (int dataset = 0; dataset < 8; dataset++) {
            String name = "source-" + dataset + ".jsonl";
            StringBuilder source = new StringBuilder();
            for (int offset = 0; offset < 228; offset++) {
                int index = dataset * 228 + offset;
                ObjectNode original = json.createObjectNode().put("caseId", "CASE-" + index)
                        .put("question", "Original question " + index + "?")
                        .put("expectedIntent", "LEGACY_AUTH_REGISTER_GUIDE");
                if (index == 1) original.putArray("context").add("Earlier literal user question");
                source.append(json.writeValueAsString(original)).append('\n');
                ObjectNode canonical = canonical("CASE-" + index, original.path("question").asText());
                if (index == 1) canonical.set("context", original.path("context").deepCopy());
                rows.add(canonical);
            }
            Path file = evaluation.resolve(name);
            Files.writeString(file, source, StandardCharsets.UTF_8);
            String hash = sha(Files.readAllBytes(file));
            datasets.addObject().put("file", name).put("expectedCount", 228).put("sha256", hash);
            hashes.put(name, hash);
        }
        Path manifestPath = phase.resolve("knowledge-manifest.json");
        json.writeValue(manifestPath.toFile(), manifest);
        Path plan = frozen.resolve("plan.json");
        ObjectNode declaration = json.createObjectNode().put("schemaVersion", "knowledge-full-evaluation-v1")
                .put("cohortId", "synthetic-primary").put("kind", "PRIMARY_1824").put("caseCount", 1824)
                .put("casesFile", "cases.jsonl").put("sourceManifestSha256", sha(Files.readAllBytes(manifestPath)));
        declaration.set("sourceDatasetHashes", hashes);
        json.writeValue(plan.toFile(), declaration);
        Corpus result = new Corpus(phase, plan, frozen.resolve("cases.jsonl"), rows);
        result.writeCases();
        return result;
    }

    private record Corpus(Path phase, Path plan, Path cases, List<ObjectNode> rows) {
        void editPlan(Consumer<ObjectNode> change) throws IOException {
            ObjectMapper json = new ObjectMapper();
            ObjectNode declaration = (ObjectNode) json.readTree(plan.toFile());
            change.accept(declaration);
            json.writeValue(plan.toFile(), declaration);
        }

        void writeCases() throws IOException {
            ObjectMapper json = new ObjectMapper();
            StringBuilder content = new StringBuilder();
            for (JsonNode row : rows) content.append(json.writeValueAsString(row)).append('\n');
            Files.writeString(cases, content, StandardCharsets.UTF_8);
            editPlan(plan -> plan.put("casesSha256", shaUnchecked(cases)));
        }

        void unseen(List<ObjectNode> unseen) throws IOException {
            rows.clear();
            rows.addAll(unseen);
            editPlan(plan -> plan.put("kind", "UNSEEN").put("cohortId", "synthetic-unseen").put("caseCount", unseen.size()));
            writeCases();
        }
    }

    private static String shaUnchecked(Path path) {
        try {
            return sha(Files.readAllBytes(path));
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String sha(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
