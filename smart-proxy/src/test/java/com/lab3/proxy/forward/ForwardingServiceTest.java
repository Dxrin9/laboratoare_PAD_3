package com.lab3.proxy.forward;

import com.lab3.proxy.balancer.RoundRobinBalancer;
import com.lab3.proxy.discovery.DwInstance;
import com.lab3.proxy.resilience.CircuitBreakerRegistry;
import com.lab3.proxy.resilience.ConcurrencyLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ForwardingServiceTest {

    private static final String POST_PATH = "/api/posts/507f1f77bcf86cd799439011";
    private static final byte[] POST = "{\"id\":\"507f1f77bcf86cd799439011\"}".getBytes(UTF_8);

    private final RequestForwarder forwarder = mock(RequestForwarder.class);
    private final ForwardingService service = new ForwardingService(new RoundRobinBalancer(), forwarder,
            new CircuitBreakerRegistry(), new ConcurrencyLimiter());
    private final HttpHeaders headers = new HttpHeaders();
    private final DwInstance first = bloc("1");
    private final DwInstance second = bloc("2");
    private final DwInstance third = bloc("3");

    @Test
    void returnsThePostObjectEvenWhenAnotherBlocIsUnavailable() {
        stub(first, POST_PATH, ResponseEntity.notFound().build());
        stub(second, POST_PATH, ResponseEntity.ok(POST));

        var response = fetch(POST_PATH, List.of(first, second));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(POST, response.getBody());
    }

    @Test
    void returnsNotFoundWhenEveryBlocConfirmsThePostIsMissing() {
        var backends = List.of(first, second, third);
        backends.forEach(backend -> stub(backend, POST_PATH, ResponseEntity.notFound().build()));

        assertEquals(HttpStatus.NOT_FOUND, fetch(POST_PATH, backends).getStatusCode());
    }

    @Test
    void returnsServiceUnavailableWhenABlocCannotConfirmAMissingPost() {
        stub(first, POST_PATH, ResponseEntity.notFound().build());
        stub(second, POST_PATH, ResponseEntity.notFound().build());

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, fetch(POST_PATH, List.of(first, second)).getStatusCode());
    }

    @Test
    void combinesTheFeedAsAnArray() {
        String feedPath = "/api/posts";
        byte[] onePostFeed = ("[" + new String(POST, UTF_8) + "]").getBytes(UTF_8);
        stub(first, feedPath, ResponseEntity.ok(onePostFeed));
        stub(second, feedPath, ResponseEntity.ok("[]".getBytes(UTF_8)));

        var response = fetch(feedPath, List.of(first, second));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(onePostFeed, response.getBody());
    }

    private void stub(DwInstance backend, String path, ResponseEntity<byte[]> response) {
        when(forwarder.forward(backend, "GET", path, null, headers)).thenReturn(response);
    }

    private ResponseEntity<byte[]> fetch(String path, List<DwInstance> backends) {
        return service.forwardWithResilience("GET", path, null, headers, backends, true, null);
    }

    private DwInstance bloc(String id) {
        return new DwInstance("dw", "dw-" + id, "http://unused", "UP", id, "primary");
    }
}
