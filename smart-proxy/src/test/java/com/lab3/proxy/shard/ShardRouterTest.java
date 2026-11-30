package com.lab3.proxy.shard;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShardRouterTest {

    private final ShardRouter router = new ShardRouter();

    // The last input has Integer.MIN_VALUE as its Java hash code.
    @ParameterizedTest
    @CsvSource({"a, 2", "b, 3", "c, 1", "polygenelubricants, 3"})
    void usesTheNumericBlocIdsPublishedByDiscovery(String userId, String expectedBloc) {
        assertEquals(expectedBloc, router.getBlocIdForUser(userId));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void leavesUnscopedRequestsWithoutABloc(String userId) {
        assertNull(router.getBlocIdForUser(userId));
    }
}
