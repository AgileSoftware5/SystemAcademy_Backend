package io.github.agilesoftware5.systemacademy.notifications.infrastructure.rendering;

import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.MustacheException;
import com.samskivert.mustache.Template;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.RenderedEmail;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailTemplateRenderer;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.TemplateRenderingException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public class MustacheEmailTemplateRenderer implements EmailTemplateRenderer {

    private static final String BASE = "/templates/email/";

    private record Compiled(Template subject, Template html, Template text) {
    }

    private final Map<EmailTemplate, Compiled> templates = new EnumMap<>(EmailTemplate.class);
    private final String assetsUrl;

    public MustacheEmailTemplateRenderer(String assetsUrl) {
        this.assetsUrl = assetsUrl.endsWith("/") ? assetsUrl.substring(0, assetsUrl.length() - 1) : assetsUrl;
        var escaping = Mustache.compiler();
        var plain = Mustache.compiler().escapeHTML(false);
        for (EmailTemplate template : EmailTemplate.values()) {
            templates.put(template, new Compiled(
                    plain.compile(template.subject()),
                    escaping.compile(read(template.resource() + ".html")),
                    plain.compile(read(template.resource() + ".txt"))));
        }
    }

    @Override
    public RenderedEmail render(EmailTemplate template, Map<String, String> variables) {
        var compiled = templates.get(template);
        var model = new HashMap<String, String>(variables);
        model.put("assetsUrl", assetsUrl);
        try {
            return new RenderedEmail(
                    compiled.subject().execute(model),
                    compiled.html().execute(model),
                    compiled.text().execute(model));
        } catch (MustacheException ex) {
            throw new TemplateRenderingException("no se pudo renderizar la plantilla " + template + ": " + ex.getMessage(), ex);
        }
    }

    private static String read(String file) {
        try (InputStream in = MustacheEmailTemplateRenderer.class.getResourceAsStream(BASE + file)) {
            if (in == null) {
                throw new IllegalStateException("falta la plantilla de correo " + BASE + file);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("no se pudo leer la plantilla " + file, ex);
        }
    }
}
