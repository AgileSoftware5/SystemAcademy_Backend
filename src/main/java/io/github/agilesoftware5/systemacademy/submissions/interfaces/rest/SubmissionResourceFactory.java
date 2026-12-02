package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.submissions.application.queryservices.SubmissionPresentationQueryService;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources.SubmissionResource;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.transform.GradingVisibility;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.transform.SubmissionResourceFromDomainAssembler;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Arma el recurso de una entrega con el puntaje de cada pregunta (nota sobre 20) y la marca de examen en papel. */
@Component
public class SubmissionResourceFactory {

    private final SubmissionPresentationQueryService presentation;

    public SubmissionResourceFactory(SubmissionPresentationQueryService presentation) {
        this.presentation = presentation;
    }

    public SubmissionResource toResource(Submission submission, GradingVisibility visibility) {
        return toResources(List.of(submission), s -> visibility).get(0);
    }

    /** Resuelve los puntajes una sola vez por evaluación y la marca de papel con una sola consulta. */
    public List<SubmissionResource> toResources(List<Submission> submissions, Function<Submission, GradingVisibility> visibility) {
        Map<UUID, Map<UUID, BigDecimal>> pointsByAssessment = new HashMap<>();
        Set<UUID> paper = presentation.paperSubmissionIds(submissions.stream().map(Submission::getId).toList());
        return submissions.stream()
                .map(s -> SubmissionResourceFromDomainAssembler.toResource(
                        s,
                        visibility.apply(s),
                        pointsByAssessment.computeIfAbsent(s.getAssessmentId(), presentation::questionPoints),
                        paper.contains(s.getId())))
                .toList();
    }
}
