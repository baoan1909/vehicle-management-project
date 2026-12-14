package com.ban.vehicle_management.domain.ai.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Bounded evidence for one supplementary knowledge lookup; existing citation labels stay stable. */
public final class GroundedKnowledgeSession {
    private final List<KnowledgeRetrievalResult> retrievals = new ArrayList<>();
    private final GroundedContextPack.ContextPack initialPack;
    private GroundedContextPack.ContextPack pack;

    public GroundedKnowledgeSession(KnowledgeRetrievalResult initial, GroundedContextPack.ContextPack initialPack) {
        retrievals.add(Objects.requireNonNull(initial));
        this.initialPack = Objects.requireNonNull(initialPack);
        this.pack = initialPack;
    }

    public GroundedContextPack.ContextPack initialPack() { return initialPack; }
    public GroundedContextPack.ContextPack pack() { return pack; }
    public List<KnowledgeRetrievalResult> retrievals() { return List.copyOf(retrievals); }

    public GroundedContextPack.ContextPack supplement(String query, KnowledgeRetrievalResult additional) {
        if (retrievals.size() != 1) throw new IllegalStateException("KNOWLEDGE_TOOL_ROUND_LIMIT");
        retrievals.add(additional);
        if (additional.hasResults() && !additional.isCommonFaq()
                && !Objects.equals(retrievals.getFirst().activeIndexVersionId(), additional.activeIndexVersionId())) {
            throw new IllegalStateException("KNOWLEDGE_INDEX_CHANGED");
        }
        if (!additional.hasResults() || !additional.evidenceSufficient()) {
            return new GroundedContextPack.ContextPack(List.of(), 0, false, "Không có bằng chứng bổ sung đủ điều kiện.");
        }
        var selected = GroundedContextPack.build(query, GroundedContextPack.safeResults(additional.results()), 1200, 3, 1500);
        Map<UUID, GroundedContextPack.PackChunk> combined = new LinkedHashMap<>();
        pack.chunks().forEach(chunk -> combined.put(chunk.chunkId(), chunk));
        List<GroundedContextPack.PackChunk> supplied = new ArrayList<>();
        int nextLabel = combined.size() + 1;
        for (var chunk : selected.chunks()) {
            var existing = combined.get(chunk.chunkId());
            String label = existing == null ? "C" + nextLabel++ : existing.label();
            var labelled = new GroundedContextPack.PackChunk(label, chunk.chunkId(), chunk.documentId(), chunk.title(), chunk.content());
            supplied.add(labelled);
            String content = existing == null || existing.content().contains(chunk.content())
                    ? (existing == null ? chunk.content() : existing.content())
                    : existing.content() + "\n" + chunk.content();
            combined.put(chunk.chunkId(), new GroundedContextPack.PackChunk(label, chunk.chunkId(), chunk.documentId(), chunk.title(), content));
        }
        String text = supplied.stream().map(chunk -> "[" + chunk.label() + "] " + chunk.title() + "\n" + chunk.content())
                .collect(java.util.stream.Collectors.joining("\n\n"));
        var supplement = new GroundedContextPack.ContextPack(List.copyOf(supplied), selected.estimatedTokens(), selected.truncated(), text);
        pack = new GroundedContextPack.ContextPack(List.copyOf(combined.values()), pack.estimatedTokens() + supplement.estimatedTokens(),
                pack.truncated() || supplement.truncated(), pack.text() + "\n\n" + text);
        return supplement;
    }

    public KnowledgeRetrievalResult retrievalFor(UUID chunkId) {
        return retrievals.stream().filter(result -> result.results() != null
                && result.results().stream().anyMatch(chunk -> chunk.chunkId().equals(chunkId))).findFirst().orElseThrow();
    }
}
