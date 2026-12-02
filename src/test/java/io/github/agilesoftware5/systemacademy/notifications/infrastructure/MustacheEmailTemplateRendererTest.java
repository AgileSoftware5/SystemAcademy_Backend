package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.TemplateRenderingException;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.rendering.MustacheEmailTemplateRenderer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MustacheEmailTemplateRendererTest {

    private final MustacheEmailTemplateRenderer renderer = new MustacheEmailTemplateRenderer("https://criteria.angelanampa.dev");

    @Test
    void escapesUserDataInTheHtmlPart() {
        var rendered = renderer.render(EmailTemplate.ACTIVATE_ACCOUNT,
                Map.of("fullName", "<script>alert(1)</script>", "intro", "Se creó una cuenta.", "validity", "7 días",
                        "actionUrl", "https://criteria.angelanampa.dev/activate?token=abc"));

        assertThat(rendered.html()).doesNotContain("<script>alert(1)</script>").contains("&lt;script&gt;");
        assertThat(rendered.html()).contains("https://criteria.angelanampa.dev/activate?token");
    }

    @Test
    void keepsTheTextPartUnescapedSoLinksStayClickable() {
        var rendered = renderer.render(EmailTemplate.ACTIVATE_ACCOUNT,
                Map.of("fullName", "Ana & Co", "intro", "Se creó una cuenta.", "validity", "7 días",
                        "actionUrl", "https://criteria.angelanampa.dev/activate?token=a=b&x=1"));

        assertThat(rendered.text()).contains("Ana & Co").contains("https://criteria.angelanampa.dev/activate?token=a=b&x=1");
    }

    @Test
    void rendersTheSubject() {
        var rendered = renderer.render(EmailTemplate.ACTIVATE_ACCOUNT, Map.of("fullName", "Ana", "intro", "i", "validity", "v", "actionUrl", "https://x.test"));

        assertThat(rendered.subject()).isEqualTo("Activa tu cuenta en Criteria");
    }

    @Test
    void failsWhenAVariableIsMissingInsteadOfSendingABrokenEmail() {
        assertThatThrownBy(() -> renderer.render(EmailTemplate.ACTIVATE_ACCOUNT, Map.of("fullName", "Ana")))
                .isInstanceOf(TemplateRenderingException.class)
                .hasMessageContaining("ACTIVATE_ACCOUNT");
    }

    @Test
    void everyTemplateHasItsHtmlAndTextResources() {
        for (EmailTemplate template : EmailTemplate.values()) {
            assertThat(MustacheEmailTemplateRendererTest.class.getResource("/templates/email/" + template.resource() + ".html")).isNotNull();
            assertThat(MustacheEmailTemplateRendererTest.class.getResource("/templates/email/" + template.resource() + ".txt")).isNotNull();
        }
    }

    private static final java.util.Map<EmailTemplate, java.util.Map<String, String>> SAMPLE = java.util.Map.of(
            EmailTemplate.ACTIVATE_ACCOUNT, java.util.Map.of("fullName", "Ana <b>Pérez</b>", "intro", "Colegio San Martín creó una cuenta para ti en Criteria.",
                    "actionUrl", "https://criteria.angelanampa.dev/activate?token=abc", "validity", "7 días"),
            EmailTemplate.PASSWORD_RESET, java.util.Map.of("fullName", "Ana <b>Pérez</b>",
                    "actionUrl", "https://criteria.angelanampa.dev/reset-password?token=abc", "validity", "30 minutos"),
            EmailTemplate.PASSWORD_CHANGED, java.util.Map.of("fullName", "Ana <b>Pérez</b>", "changedAt", "2 de diciembre de 2026, 10:30 (hora de Lima)",
                    "recoverUrl", "https://criteria.angelanampa.dev/forgot-password"),
            EmailTemplate.MFA_CHANGED, java.util.Map.of("fullName", "Ana <b>Pérez</b>", "changeText", "Activaste la verificación en dos pasos.",
                    "changedAt", "2 de diciembre de 2026, 10:30 (hora de Lima)", "recoverUrl", "https://criteria.angelanampa.dev/forgot-password"),
            EmailTemplate.INSTITUTION_PENDING_ADMIN, java.util.Map.of("institutionName", "Colegio <b>Nuevo</b>", "kind", "Colegio", "ownerFullName", "Ana <b>Pérez</b>",
                    "ownerEmail", "rosa@colegio.pe", "reviewUrl", "https://criteria.angelanampa.dev/admin/institutions"),
            EmailTemplate.INSTITUTION_VALIDATED, java.util.Map.of("fullName", "Ana <b>Pérez</b>", "institutionName", "Colegio Nuevo",
                    "loginUrl", "https://criteria.angelanampa.dev/login", "supportLine", "Si tienes dudas, escríbenos."),
            EmailTemplate.INSTITUTION_REJECTED, java.util.Map.of("fullName", "Ana <b>Pérez</b>", "institutionName", "Colegio Nuevo",
                    "reason", "Faltan datos <script>alert(1)</script>", "supportLine", "Si tienes dudas, escríbenos."));

    @Test
    void everyTemplateRendersCompletelyWithItsRealVariables() {
        for (EmailTemplate template : EmailTemplate.values()) {
            var rendered = renderer.render(template, SAMPLE.get(template));

            assertThat(rendered.html()).as(template + " html").doesNotContain("{{").contains("lang=\"es\"").doesNotContain("<b>Pérez</b>");
            assertThat(rendered.text()).as(template + " texto").doesNotContain("{{").contains("Pérez");
            if (template != EmailTemplate.INSTITUTION_REJECTED) {
                assertThat(rendered.text()).as(template + " enlace").contains("https://criteria.angelanampa.dev/");
            }
            assertThat(rendered.subject()).isNotBlank().doesNotContain("{{");
        }
    }

    @Test
    void theRejectionReasonIsEscapedInTheHtmlButReadableInTheText() {
        var rendered = renderer.render(EmailTemplate.INSTITUTION_REJECTED, SAMPLE.get(EmailTemplate.INSTITUTION_REJECTED));

        assertThat(rendered.html()).doesNotContain("<script>alert(1)</script>").contains("&lt;script&gt;");
        assertThat(rendered.text()).contains("Faltan datos <script>alert(1)</script>");
    }

    @Test
    void theSubjectCarriesTheInstitutionNameWithoutEscaping() {
        var rendered = renderer.render(EmailTemplate.INSTITUTION_VALIDATED, SAMPLE.get(EmailTemplate.INSTITUTION_VALIDATED));

        assertThat(rendered.subject()).isEqualTo("Colegio Nuevo fue validada en Criteria");
    }

    @Test
    void theCallToActionLinkAppearsInBothParts() {
        var rendered = renderer.render(EmailTemplate.PASSWORD_RESET, SAMPLE.get(EmailTemplate.PASSWORD_RESET));

        assertThat(rendered.html()).contains("reset-password?token");
        assertThat(rendered.text()).contains("https://criteria.angelanampa.dev/reset-password?token=abc");
    }

    @Test
    void theHtmlKeepsTheSingleActionButtonAccessible() {
        var rendered = renderer.render(EmailTemplate.ACTIVATE_ACCOUNT, SAMPLE.get(EmailTemplate.ACTIVATE_ACCOUNT));

        assertThat(rendered.html()).contains("Crear mi contraseña").contains("padding:14px 24px");
    }

    @Test
    void imagesPointToTheFrontendAndAlwaysCarryAlternativeText() {
        for (EmailTemplate template : EmailTemplate.values()) {
            var html = renderer.render(template, SAMPLE.get(template)).html();

            assertThat(html).contains("src=\"https://criteria.angelanampa.dev/email/logo.png\"").contains("alt=\"Criteria\"");
            var tags = java.util.Arrays.stream(html.split("<img", -1)).skip(1).map(tag -> tag.substring(0, tag.indexOf('>'))).toList();
            assertThat(tags).isNotEmpty().allSatisfy(tag -> assertThat(tag).contains("alt="));
            assertThat(html).doesNotContain("{{").doesNotContain("assetsUrl");
        }
    }
}
