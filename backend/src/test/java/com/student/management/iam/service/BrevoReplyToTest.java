package com.student.management.iam.service;

import com.student.management.iam.service.impl.BrevoEmailTransport;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Flow;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BrevoReplyToTest {
    @SuppressWarnings("unchecked")
    private String sentBody(String replyTo) throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(201);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
        var transport = new BrevoEmailTransport(client, "key", "platform@myschoolcare.com", "My School Care", "noreply@myschoolcare.com");
        transport.send("staff@school.edu", "Subject", "Plain", "<p>Hi</p>", replyTo);
        var captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        var out = new StringBuilder();
        captor.getValue().bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
            public void onSubscribe(Flow.Subscription s) { s.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer item) { out.append(StandardCharsets.UTF_8.decode(item)); }
            public void onError(Throwable t) { throw new IllegalStateException(t); }
            public void onComplete() { }
        });
        return out.toString();
    }

    @Test
    void schoolReplyToReplacesThePlatformNoReplyAddress() throws Exception {
        String body = sentBody(" office@dps.edu ");
        assertTrue(body.contains("\"replyTo\":{\"email\":\"office@dps.edu\"}"), body);
        assertTrue(body.contains("\"sender\":{\"name\":\"My School Care\",\"email\":\"platform@myschoolcare.com\"}"), body);
    }

    @Test
    void withoutASchoolAddressTheExistingNoReplyIsKept() throws Exception {
        for (String none : new String[]{null, "  "}) {
            assertTrue(sentBody(none).contains("\"replyTo\":{\"name\":\"My School Care No-Reply\",\"email\":\"noreply@myschoolcare.com\"}"));
        }
    }
}
