package com.xiaokan.llm.streaming;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SseParserTest {

    private final SseParser parser = new SseParser();

    @Test
    void shouldEmitEventOnBlankLine() {
        assertTrue(parser.parse("data: {\"content\":\"你\"}").isEmpty());
        List<SseEvent> events = parser.parse("");
        assertEquals(1, events.size());
        assertEquals("{\"content\":\"你\"}", events.get(0).getData());
    }

    @Test
    void shouldStripOneLeadingSpaceAfterColon() {
        parser.parse("data:  two spaces");
        List<SseEvent> events = parser.parse("");
        assertEquals(" two spaces", events.get(0).getData());
    }

    @Test
    void shouldIgnoreCommentLines() {
        assertTrue(parser.parse(": keep-alive").isEmpty());
        assertTrue(parser.parse("").isEmpty());
    }

    @Test
    void shouldMergeMultipleDataLinesWithNewline() {
        parser.parse("data: line1");
        parser.parse("data: line2");
        List<SseEvent> events = parser.parse("");
        assertEquals(1, events.size());
        assertEquals("line1\nline2", events.get(0).getData());
    }

    @Test
    void shouldPassThroughDoneMarker() {
        parser.parse("data: [DONE]");
        List<SseEvent> events = parser.parse("");
        assertEquals("[DONE]", events.get(0).getData());
    }

    @Test
    void shouldFlushRemainingDataOnNull() {
        assertTrue(parser.parse("data: tail").isEmpty());
        List<SseEvent> events = parser.parse(null);
        assertEquals(1, events.size());
        assertEquals("tail", events.get(0).getData());
    }

    @Test
    void shouldEmitNothingWhenBufferEmptyOnBlankLine() {
        assertTrue(parser.parse("").isEmpty());
    }

    @Test
    void shouldIgnoreOtherFields() {
        assertTrue(parser.parse("event: message").isEmpty());
        assertTrue(parser.parse("id: 1").isEmpty());
        assertTrue(parser.parse("").isEmpty());
    }
}
