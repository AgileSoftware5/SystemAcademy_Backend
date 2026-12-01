package io.github.agilesoftware5.systemacademy.assessments.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.util.List;

public record AddOpenQuestionResource(
        @NotBlank String stem,
        @NotBlank String modelAnswer,
        String explanation,
        @NotEmpty List<@NotBlank String> criteriaDescriptions,
        BigDecimal points
) {

    public AddOpenQuestionResource(String stem, String modelAnswer, String explanation, List<String> criteriaDescriptions) {
        this(stem, modelAnswer, explanation, criteriaDescriptions, null);
    }
}
