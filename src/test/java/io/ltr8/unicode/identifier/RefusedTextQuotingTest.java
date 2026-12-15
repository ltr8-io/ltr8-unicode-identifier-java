/*
 * Copyright (c) 2026, Litterat Pty Ltd. All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.ltr8.unicode.identifier;

import io.ltr8.unicode.units.Quote;
import org.junit.jupiter.api.Test;

import java.nio.CharBuffer;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A refusal's message quotes the text by ltr8-unicode-units' quotation, and holds nothing more of it: no character
 * past the quotation's 40 code points, by any path that words a message of a text.
 */
class RefusedTextQuotingTest {

    /**
     * Controls (U+0007, U+0085), a format character beyond the Basic Multilingual Plane (U+E0001) and in it (U+200B),
     * the separators, a lone high and a lone low surrogate, and the Hangul fillers, which are default ignorable: each
     * escaped. U+00E9 is written as it is.
     */
    private static final String MIXED = "\u0007\u0085​󠀁  \uD800ᅟㅤﾠ"
            + "\uDC00é";

    private static final String QUOTED = "\"\\u0007\\u0085\\u200B\\u{E0001}\\u2028\\u2029\\uD800\\u115F\\u3164"
            + "\\uFFA0\\uDC00é\"";

    private static final IdentifierProfile NFC = Unicode.identifierProfile().build();
    private static final IdentifierProfile NFKC = Unicode.identifierProfile().normalization(Normalization.NFKC).build();

    @Test
    void aRefusedTextIsQuotedByTheUnitsQuotation() {
        assertEquals(QUOTED, Quote.of(MIXED));
        String larger = "{" + MIXED + "}";
        List<String> messages = List.of(
                assertThrows(IdentifierSyntaxException.class, () -> IdentifierParser.builder(NFC).build().parse(MIXED))
                        .getMessage(),
                assertThrows(IdentifierSyntaxException.class,
                        () -> IdentifierParser.builder(NFC).build().parse(larger, 1, 1 + MIXED.length())).getMessage(),
                NFC.violation(MIXED).orElseThrow().message(),
                NFC.violation(new StringBuilder(larger), 1, 1 + MIXED.length()).orElseThrow().message(),
                Unicode.runtime().restrictedCharacter(MIXED, NFC).orElseThrow().message(),
                assertThrows(IllegalArgumentException.class, () -> UnicodeVersion.of(MIXED)).getMessage());
        for (String message : messages) {
            assertTrue(message.startsWith(QUOTED + " ") || message.startsWith(QUOTED + ":"), message);
        }
    }

    /**
     * Each text is refused after its 40th code point, at a character that is in none of the first 40: a message names
     * the code point and its index, quotes the text and the value, and holds no character of the text past those.
     */
    @Test
    void aMessageHoldsNothingOfTheTextBeyondItsQuotation() {
        String marker = "¤";
        String text = "a".repeat(44) + marker;
        String folded = "ﬁ" + "a".repeat(43) + marker;
        String unnormalized = "a".repeat(44) + "é" + marker;
        IdentifierParser nfc = IdentifierParser.builder(NFC).build();
        IdentifierParser nfkc = IdentifierParser.builder(NFKC).build();
        List<String> messages = new ArrayList<>();
        for (CharSequence each : List.of(text, new StringBuilder(text), CharBuffer.wrap(text))) {
            messages.add(assertThrows(IdentifierSyntaxException.class, () -> nfc.parse(each)).getMessage());
            messages.add(NFC.violation(each).orElseThrow().message());
            messages.add(Unicode.runtime().restrictedCharacter(each, NFC).orElseThrow().message());
        }
        messages.add(assertThrows(IdentifierSyntaxException.class, () -> nfc.parse("{" + text + "}", 1, 46))
                .getMessage());
        messages.add(assertThrows(IdentifierSyntaxException.class, () -> nfkc.parse(folded)).getMessage());
        messages.add(NFC.violation(unnormalized).orElseThrow().message());
        messages.add(assertThrows(IllegalArgumentException.class, () -> UnicodeVersion.of(text)).getMessage());
        for (String message : messages) {
            assertFalse(message.contains(marker), message);
            assertTrue(message.contains("...\""), message);
        }
        assertEquals("\"" + "a".repeat(40) + "...\" has U+00A4 at index 44, which cannot appear in an identifier",
                messages.getFirst());
        assertEquals("\"ﬁ" + "a".repeat(39) + "...\", normalized to \"fi" + "a".repeat(38) + "...\", has U+00A4 at "
                + "index 45 of its normalized form, which cannot appear in an identifier", messages.get(10));
    }
}
