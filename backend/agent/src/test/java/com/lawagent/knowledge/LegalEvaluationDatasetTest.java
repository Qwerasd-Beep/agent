package com.lawagent.knowledge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LegalEvaluationDatasetTest {

    @Test
    void goldenSetShouldContainThirtyGroundedQuestionsWithKnownSources() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        List<EvaluationQuestion> questions = objectMapper.readValue(
                new ClassPathResource("legal-eval/golden-questions.json").getInputStream(),
                new TypeReference<>() {
                });
        List<LegalSourceRecord> sources = objectMapper.readValue(
                new ClassPathResource("legal-corpus/seed-sources.json").getInputStream(),
                new TypeReference<>() {
                });
        Set<String> sourceIds = sources.stream().map(LegalSourceRecord::id).collect(Collectors.toSet());

        assertTrue(questions.size() >= 30);
        assertEquals(questions.size(), questions.stream().map(EvaluationQuestion::id).distinct().count());
        assertTrue(questions.stream().allMatch(EvaluationQuestion::requiresCitation));
        assertTrue(questions.stream().flatMap(question -> question.expectedSources().stream())
                .allMatch(sourceIds::contains));
    }

    record EvaluationQuestion(
            String id,
            String query,
            List<String> expectedSources,
            boolean requiresCitation
    ) {
    }
}
