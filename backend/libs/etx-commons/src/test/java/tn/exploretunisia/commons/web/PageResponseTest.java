package tn.exploretunisia.commons.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseTest {

    @Test
    void theLastPossiblePageHasNoNextOne() {
        assertThat(PageResponse.of(List.of(), 0, 20, 21).hasNext()).isTrue();
        assertThat(PageResponse.of(List.of(), 1, 20, 21).hasNext()).isFalse();
        assertThat(PageResponse.of(List.of(), Integer.MAX_VALUE, 100, 21).hasNext()).isFalse();
    }
}
