package com.sentry.backend.service;

import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.messaging.EventMessage;
import com.sentry.backend.messaging.EventQueueListener;
import com.sentry.backend.services.eventProcessing.EventProcessingService;

@ExtendWith(MockitoExtension.class)
class EventQueueListenerTest {

    @Mock EventProcessingService eventProcessingService;

    @InjectMocks EventQueueListener listener;

    @Test
    void onEvent_delegatesToProcessingService() {
        EventRequest eventRequest = new EventRequest("Error", "oops", "java", "1.0.0", "prod",null, null, List.of(), Map.of(), List.of());
        EventMessage message = new EventMessage(UUID.randomUUID(), Instant.now(), eventRequest);

        listener.onEvent(message);

        verify(eventProcessingService).process(message);
    }
}
