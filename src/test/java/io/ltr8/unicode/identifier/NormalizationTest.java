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

import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link Normalization#ASCII_CASEFOLD}: A..Z lowercased, and no other character touched; the decomposed forms the
 * JDK's {@code Normalizer} computes; and what every form answers for text already in it.
 */
class NormalizationTest {

    @Test
    void asciiCasefoldLowercasesAsciiLetters() {
        assertEquals("content-type", Normalization.ASCII_CASEFOLD.apply("Content-Type"));
        assertEquals("cafÉ", Normalization.ASCII_CASEFOLD.apply("CAFÉ"));
    }

    @Test
    void asciiCasefoldReturnsAFoldedTextAsItIs() {
        String name = "idempotency-key";
        assertSame(name, Normalization.ASCII_CASEFOLD.apply(name));
        assertTrue(Normalization.ASCII_CASEFOLD.isNormalized(name));
        assertFalse(Normalization.ASCII_CASEFOLD.isNormalized("Idempotency-Key"));
    }

    /** The decomposed forms of UAX #15, beside the composed ones: e with an acute, and the fi ligature. */
    @Test
    void theDecomposedFormsSplitWhatTheComposedFormsJoin() {
        String composed = "caf\u00E9";
        String decomposed = "cafe\u0301";
        assertEquals(decomposed, Normalization.NFD.apply(composed));
        assertEquals(decomposed, Normalization.NFKD.apply(composed));
        assertEquals(composed, Normalization.NFC.apply(decomposed));
        assertEquals("\uFB01", Normalization.NFD.apply("\uFB01"));
        assertEquals("fi", Normalization.NFKD.apply("\uFB01"));
        assertEquals("e\u0301", Normalization.NFKD.apply("\uFF45\u0301"));
        assertTrue(Normalization.NFD.isNormalized(decomposed));
        assertFalse(Normalization.NFD.isNormalized(composed));
        assertTrue(Normalization.NFKD.isNormalized(decomposed));
        assertFalse(Normalization.NFKD.isNormalized("\uFB01"));
        assertTrue(Normalization.NFD.isNormalized("\uFB01"));
    }

    @Test
    void eachFormReturnsTextAlreadyInItAsItIs() {
        String decomposed = "cafe\u0301";
        assertSame(decomposed, Normalization.NFD.apply(decomposed));
        assertSame(decomposed, Normalization.NFKD.apply(decomposed));
        for (Normalization form : Normalization.values()) {
            String text = form.apply("Caf\u00E9 \uFB01le");
            assertTrue(form.isNormalized(text), form.toString());
            assertSame(text, form.apply(text), form.toString());
        }
    }

    /**
     * An NFC profile asks this of every name it judges, and {@code Normalizer.isNormalized} allocates working
     * buffers whatever its input: text below the combining marks is answered without it.
     */
    @Test
    void nfcIsToldOfTextBelowTheCombiningMarksWithoutAllocating() {
        var threads = ManagementFactory.getThreadMXBean();
        assumeTrue(threads instanceof com.sun.management.ThreadMXBean);
        var allocation = (com.sun.management.ThreadMXBean) threads;
        assumeTrue(allocation.isThreadAllocatedMemorySupported() && allocation.isThreadAllocatedMemoryEnabled());
        String name = "caf\u00E9_total";
        int calls = 1_000;
        int normalized = 0;
        // The least of several rounds: an allocation by the call shows in every round, and one by the JVM on this
        // thread while the code is being compiled shows in one.
        long least = Long.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long before = allocation.getCurrentThreadAllocatedBytes();
            for (int i = 0; i < calls; i++) {
                normalized += Normalization.NFC.isNormalized(name) ? 1 : 0;
            }
            least = Math.min(least, allocation.getCurrentThreadAllocatedBytes() - before);
        }
        assertEquals(5 * calls, normalized);
        assertEquals(0, least, "bytes allocated by " + calls + " calls");
    }

    /** Above the combining marks the JDK answers: a composed and a decomposed spelling of one text. */
    @Test
    void nfcIsToldOfTextAboveTheCombiningMarks() {
        assertTrue(Normalization.NFC.isNormalized("\u03B1\u03B2\u03B3"));
        assertFalse(Normalization.NFC.isNormalized("cafe\u0301"));
        assertTrue(Normalization.NFC.isNormalized(""));
    }

    @Test
    void aFormIsAFunctionOverText() {
        assertEquals(List.of("strasse", "file"),
                Stream.of("Stra\u00DFe", "\uFB01le").map(Normalization.NFKC_CASEFOLD).toList());
        UnaryOperator<String> lowercase = Normalization.ASCII_CASEFOLD;
        assertEquals("content-type", lowercase.apply("Content-Type"));
    }

    /**
     * U+0345 is a mark that folds to a letter, iota. Alpha, ypogegrammeni, acute is one text with alpha, acute,
     * ypogegrammeni, its NFD, and with U+1FB4, its NFC: all three fold to alpha-with-acute and iota.
     */
    @Test
    void spellingsOfOneTextFoldToOneStringWhateverFormTheyAreIn() {
        String written = "\u03B1\u0345\u0301";
        String composed = Normalization.NFC.apply(written);
        String decomposed = Normalization.NFD.apply(written);
        assertEquals("\u1FB4", composed);
        assertEquals("\u03B1\u0301\u0345", decomposed);
        for (String spelling : List.of(written, composed, decomposed)) {
            assertEquals("\u03AC\u03B9", Normalization.NFKC_CASEFOLD.apply(spelling), spelling);
            assertEquals("\u03AC\u03B9", Unicode.nfkcCasefold(spelling), spelling);
            assertFalse(Normalization.NFKC_CASEFOLD.isNormalized(spelling), spelling);
        }
        assertTrue(Normalization.NFKC_CASEFOLD.isNormalized("\u03AC\u03B9"));
        assertEquals("\u0301\u03B9", Unicode.nfkcCasefold("\u0345\u0301"));
    }

    /** {@link Unicode#nfkc} is the form {@link Normalization#NFKC}: the fi ligature and a full-width letter fold. */
    @Test
    void nfkcAsAStaticCallIsTheForm() {
        assertEquals("file", Unicode.nfkc("\uFB01le"));
        assertEquals("Caf\u00E9", Unicode.nfkc("\uFF23afe\u0301"));
        String name = "Caf\u00E9";
        assertSame(name, Unicode.nfkc(name));
    }

    @Test
    void asciiCasefoldLeavesCompatibilityCharactersAlone() {
        assertEquals("Ｃontent", Normalization.ASCII_CASEFOLD.apply("Ｃontent"));
        assertEquals("Keep", Normalization.ASCII_CASEFOLD.apply("Keep"));
        assertEquals("preſent", Normalization.ASCII_CASEFOLD.apply("preſent"));
        assertEquals("ab­c", Normalization.ASCII_CASEFOLD.apply("AB­C"));
    }

    @Test
    void asciiCasefoldDoesNotNormalize() {
        assertEquals("é", Normalization.ASCII_CASEFOLD.apply("É"));
    }
}
