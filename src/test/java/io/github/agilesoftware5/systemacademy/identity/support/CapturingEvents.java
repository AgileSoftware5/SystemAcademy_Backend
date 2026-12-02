package io.github.agilesoftware5.systemacademy.identity.support;

import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.ArrayList;
import java.util.List;

public class CapturingEvents implements ApplicationEventPublisher {

    private final List<Object> events = new ArrayList<>();

    @Override
    public void publishEvent(ApplicationEvent event) {
        events.add(event);
    }

    @Override
    public void publishEvent(Object event) {
        events.add(event);
    }

    public <T> List<T> of(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast).toList();
    }

    public <T> T only(Class<T> type) {
        var matching = of(type);
        if (matching.size() != 1) {
            throw new AssertionError("se esperaba un evento " + type.getSimpleName() + " y hay " + matching.size());
        }
        return matching.get(0);
    }

    public boolean isEmpty() {
        return events.isEmpty();
    }
}
