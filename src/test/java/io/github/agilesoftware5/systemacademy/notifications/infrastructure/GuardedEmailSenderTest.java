package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome.DeliveryStatus;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.GuardedEmailSender;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GuardedEmailSenderTest {

    private final List<EmailMessage> delivered = new ArrayList<>();
    private final GuardedEmailSender guarded = new GuardedEmailSender(message -> {
        delivered.add(message);
        return DeliveryOutcome.sent("id");
    }, List.of("Luis@Gmail.com"));

    private static EmailMessage to(String address) {
        return new EmailMessage(address, "asunto", "<p>x</p>", "x", "key", null, Map.of());
    }

    @Test
    void letsAllowedAddressesThroughIgnoringCase() {
        assertThat(guarded.send(to("luis@gmail.com")).isSent()).isTrue();
        assertThat(delivered).hasSize(1);
    }

    @Test
    void allowsPlusAddressingOfAnAllowedMailbox() {
        assertThat(guarded.send(to("luis+alumno1@gmail.com")).isSent()).isTrue();
    }

    @Test
    void allowsResendTestAddresses() {
        assertThat(guarded.send(to("delivered@resend.dev")).isSent()).isTrue();
        assertThat(guarded.send(to("bounced@resend.dev")).isSent()).isTrue();
    }

    @Test
    void suppressesEverythingElseWithoutCallingTheProvider() {
        var outcome = guarded.send(to("juan@gmail.com"));

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.SUPPRESSED);
        assertThat(delivered).isEmpty();
    }

    @Test
    void doesNotLetAnotherDomainPassThroughAPlusTrick() {
        assertThat(guarded.send(to("luis+x@evil.com")).status()).isEqualTo(DeliveryStatus.SUPPRESSED);
        assertThat(guarded.send(to("luis@gmail.com.evil.com")).status()).isEqualTo(DeliveryStatus.SUPPRESSED);
    }

    @Test
    void handsWhatItSuppressesToTheHookSoLocalCanPrintIt() {
        var suppressed = new ArrayList<EmailMessage>();
        var withHook = new GuardedEmailSender(message -> DeliveryOutcome.sent("id"), List.of("luis@gmail.com"), suppressed::add);

        withHook.send(to("juan@gmail.com"));
        withHook.send(to("luis@gmail.com"));

        assertThat(suppressed).extracting(EmailMessage::to).containsExactly("juan@gmail.com");
    }
}
