package com.ban.vehicle_management.domain.ai.model;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AssistantOwnReadRouterTest {
    @Test
    void bothBatchOwnListVariantsResolveWithoutModelSelection() throws Exception {
        var mapper = new ObjectMapper();
        int checked = 0;
        for (String batch : new String[]{"01", "02"}) {
            Path file = Path.of("docs/ai-knowledge/phase-0/authoring/evaluation/batch-" + batch + "-questions.jsonl");
            for (String line : Files.readAllLines(file)) {
                var row = mapper.readTree(line);
                String id = row.path("caseId").asText();
                if (!id.matches("(?:SUP04|B2-VEH06|B2-SUB06|B2-HIST06)-[1-6]")) continue;
                assertEquals(row.path("expectedTool").asText(),
                        AssistantOwnReadRouter.resolve(row.path("question").asText()).orElse(""), id);
                checked++;
            }
        }
        assertEquals(24, checked);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Xem xe của người khác",
            "Xem hồ sơ của tôi"
    })
    void identifiersFiltersWritesAndUnsupportedResourcesNeverBecomeUnfilteredOwnLists(String question) {
        assertTrue(AssistantOwnReadRouter.resolve(question).isEmpty());
    }
}
