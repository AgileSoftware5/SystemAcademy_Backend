package io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class GuardedEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(GuardedEmailSender.class);
    private static final String RESEND_TEST_DOMAIN = "resend.dev";

    private final EmailSender delegate;
    private final Set<String> allowed;
    private final Consumer<EmailMessage> onSuppressed;

    public GuardedEmailSender(EmailSender delegate, List<String> allowedRecipients) {
        this(delegate, allowedRecipients, message -> { });
    }

    /** onSuppressed recibe lo que no se envía por no estar permitido; en local sirve para imprimirlo y poder seguir el enlace. */
    public GuardedEmailSender(EmailSender delegate, List<String> allowedRecipients, Consumer<EmailMessage> onSuppressed) {
        this.delegate = delegate;
        this.onSuppressed = onSuppressed;
        this.allowed = allowedRecipients.stream().map(GuardedEmailSender::normalize).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public DeliveryOutcome send(EmailMessage message) {
        if (!isAllowed(message.to())) {
            log.info("correo suprimido: destinatario fuera de la lista permitida asunto={}", message.subject());
            onSuppressed.accept(message);
            return DeliveryOutcome.suppressed("destinatario fuera de la lista permitida");
        }
        return delegate.send(message);
    }

    private boolean isAllowed(String address) {
        String normalized = normalize(address);
        return normalized.endsWith("@" + RESEND_TEST_DOMAIN) || allowed.contains(normalized);
    }

    static String normalize(String address) {
        String lower = address.trim().toLowerCase(Locale.ROOT);
        int at = lower.lastIndexOf('@');
        if (at < 0) {
            return lower;
        }
        String local = lower.substring(0, at);
        int plus = local.indexOf('+');
        return (plus < 0 ? local : local.substring(0, plus)) + lower.substring(at);
    }
}
