package com.crawler.application.shared;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

public class IdGeneratorTest {

    @Test
    void shouldReturnStringOfSpecifiedLength() {
        String id = IdGenerator.nextId(8);
        assertThat(id.length(), is(8));
    }

    @RepeatedTest(5)
    void shouldContainOnlyAlphanumericCharacters() {
        String id = IdGenerator.next8();
        assertThat(id, matchesPattern("^[A-Za-z0-9]+$"));
    }

    @RepeatedTest(5)
    void shouldGenerateUniqueIds() {
        String id1 = IdGenerator.next8();
        String id2 = IdGenerator.next8();
        assertThat(id1, not(equalTo(id2)));
    }
}
