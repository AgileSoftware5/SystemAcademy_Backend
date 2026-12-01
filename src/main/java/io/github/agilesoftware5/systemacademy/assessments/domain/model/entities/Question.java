package io.github.agilesoftware5.systemacademy.assessments.domain.model.entities;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Entidad interna del aggregate Assessment: solo se crea/lee a través de Assessment,
 * nunca tiene su propio repositorio. MVP: solo preguntas abiertas (ver decisión de alcance
 * en assessments — preguntas cerradas quedan fuera hasta que el negocio las pida).
 */
public class Question {

    private final UUID id;
    private final int position;
    private final String stem;
    private final String modelAnswer;
    private final String explanation;
    private final List<RubricCriterion> criteria;
    /** Puntaje de la pregunta sobre el total de la evaluación; null en evaluaciones anteriores a los puntajes. */
    private final BigDecimal points;

    private Question(UUID id, int position, String stem, String modelAnswer, String explanation, List<RubricCriterion> criteria, BigDecimal points) {
        this.id = id;
        this.position = position;
        this.stem = stem;
        this.modelAnswer = modelAnswer;
        this.explanation = explanation;
        this.criteria = criteria;
        this.points = points;
    }

    /** Alta de pregunta abierta: exige al menos un criterio, si no el motor de IA no tiene contra qué comparar. */
    public static Question openQuestion(int position, String stem, String modelAnswer, String explanation, List<String> criteriaDescriptions) {
        return openQuestion(position, stem, modelAnswer, explanation, criteriaDescriptions, null);
    }

    public static Question openQuestion(int position, String stem, String modelAnswer, String explanation, List<String> criteriaDescriptions, BigDecimal points) {
        validatePoints(points);
        validateStem(stem);
        validateModelAnswer(modelAnswer);
        if (criteriaDescriptions == null || criteriaDescriptions.isEmpty()) {
            throw new IllegalArgumentException("una pregunta abierta necesita al menos un criterio de evaluación");
        }
        List<RubricCriterion> criteria = new ArrayList<>();
        int criterionPosition = 1;
        for (String description : criteriaDescriptions) {
            criteria.add(RubricCriterion.create(criterionPosition++, description));
        }
        return new Question(UUID.randomUUID(), position, stem, modelAnswer, explanation, criteria, points);
    }

    /**
     * Construye una versión actualizada de la pregunta,
     * conservando su identidad y posición.
     */
    public Question updateContent(
            String stem,
            String modelAnswer,
            String explanation,
            List<String> criteriaDescriptions) {
        return updateContent(stem, modelAnswer, explanation, criteriaDescriptions, this.points);
    }

    public Question updateContent(
            String stem,
            String modelAnswer,
            String explanation,
            List<String> criteriaDescriptions,
            BigDecimal points) {

        validatePoints(points);
        validateStem(stem);
        validateModelAnswer(modelAnswer);

        if (criteriaDescriptions == null || criteriaDescriptions.isEmpty()) {
            throw new IllegalArgumentException(
                    "una pregunta abierta necesita al menos un criterio de evaluación");
        }

        List<RubricCriterion> criteria = new ArrayList<>();
        int criterionPosition = 1;

        for (String description : criteriaDescriptions) {
            criteria.add(RubricCriterion.create(criterionPosition++, description));
        }

        return new Question(
                this.id,
                this.position,
                stem,
                modelAnswer,
                explanation,
                criteria,
                points
        );
    }

    /**
     * Construye una versión de la pregunta con una nueva posición,
     * conservando su identidad, contenido y criterios de evaluación.
     */
    public Question updatePosition(int position) {
        if (position < 1) {
            throw new IllegalArgumentException(
                    "la posición de la pregunta debe ser mayor o igual a 1");
        }

        return new Question(
                this.id,
                position,
                this.stem,
                this.modelAnswer,
                this.explanation,
                new ArrayList<>(this.criteria),
                this.points
        );
    }

    public static Question fromPersistence(UUID id, int position, String stem, String modelAnswer, String explanation, List<RubricCriterion> criteria) {
        return fromPersistence(id, position, stem, modelAnswer, explanation, criteria, null);
    }

    public static Question fromPersistence(UUID id, int position, String stem, String modelAnswer, String explanation, List<RubricCriterion> criteria, BigDecimal points) {
        return new Question(id, position, stem, modelAnswer, explanation, new ArrayList<>(criteria), points);
    }

    private static void validatePoints(BigDecimal points) {
        if (points != null && points.signum() <= 0) {
            throw new IllegalArgumentException("el puntaje de la pregunta debe ser mayor que 0");
        }
        if (points != null && points.scale() > 2 && points.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("el puntaje admite como máximo 2 decimales");
        }
    }

    private static void validateStem(String stem) {
        if (stem == null || stem.isBlank()) {
            throw new IllegalArgumentException("el enunciado de la pregunta no puede estar vacío");
        }
    }

    private static void validateModelAnswer(String modelAnswer) {
        if (modelAnswer == null || modelAnswer.isBlank()) {
            throw new IllegalArgumentException("la respuesta modelo no puede estar vacía");
        }
    }

    public UUID getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public String getStem() {
        return stem;
    }

    public String getModelAnswer() {
        return modelAnswer;
    }

    public String getExplanation() {
        return explanation;
    }

    public BigDecimal getPoints() {
        return points;
    }

    public List<RubricCriterion> getCriteria() {
        return Collections.unmodifiableList(criteria);
    }
}
