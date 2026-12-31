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

import io.ltr8.unicode.identifier.IdentifierConstraintException.Constraint;
import io.ltr8.unicode.identifier.IdentifierFormat.ReadRefusal;
import io.ltr8.unicode.identifier.IdentifierFormat.WriteRefusal;
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.Violation.Rule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * {@link IdentifierFormat}: what it reads, what it refuses and in what order, that its ways in agree, and that a write
 * appends what a read gives back. Characters beyond ASCII are escapes.
 */
class IdentifierFormatTest {

    /** Letters of one to four bytes of UTF-8, each one code point. */
    private static final List<String> BY_BYTES = List.of("a", "\u05D0", "\u4E00", "\uD800\uDC00");

    /** The text whose marks the JDK sorts in time that grows with the square of their number. */
    private static final String MARKS = "a" + "\u0301\u0323".repeat(65_536);

    private static IdentifierProfile profile(Normalization form) {
        return Unicode.identifierProfile().startAdd("$").medial("-").normalization(form).build();
    }

    private static IdentifierFormat format(Normalization form) {
        return IdentifierFormat.builder().profile(profile(form)).build();
    }

    private static IdentifierFormat lengths(Normalization form, long min, long max) {
        return IdentifierFormat.builder().profile(profile(form)).minLength(min).maxLength(max).build();
    }

    private static IdentifierFormat lengths(long min, long max) {
        return IdentifierFormat.builder().profile(profile(Normalization.NONE)).minLength(min).maxLength(max).build();
    }

    /** What a refusal is given: the rule, the index into the text, and the value and the index into it. */
    private record Refused(Rule rule, int index, Optional<String> value, int valueIndex) {

        Refused(Rule rule, int index) {
            this(rule, index, Optional.empty(), -1);
        }

        Refused(Rule rule, int index, String value, int valueIndex) {
            this(rule, index, Optional.of(value), valueIndex);
        }
    }

    private static final IdentifierValue<Object> AS_AN_OBJECT = (text, from, to, value) -> value;

    /** What a refusal of the test's answers: an exception that carries what it was given, and no stack trace. */
    static final class Answered extends RuntimeException {

        final Object given;

        Answered(Object given) {
            super(null, null, false, false);
            this.given = given;
        }
    }

    private static final ReadRefusal REFUSED = new ReadRefusal() {

        @Override
        public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                Optional<String> value,
                                       int valueIndex) {
            return new Answered(new Refused(rule, index, value, valueIndex));
        }

        @Override
        public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                       long count, long bound) {
            return new Answered(new Bounded(constraint, bound));
        }

        @Override
        public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit, long bound,
                                      int index) {
            return new Answered(new Limited(limit, bound, index));
        }
    };

    private static final WriteRefusal WRITE_REFUSED = new WriteRefusal() {

        @Override
        public RuntimeException syntax(CharSequence text, IdentifierFormat by, Rule rule, int index,
                                       Optional<String> value, int valueIndex) {
            return new Answered(new Refused(rule, index, value, valueIndex));
        }

        @Override
        public RuntimeException length(IdentifierFormat by, Constraint constraint, long count, long bound) {
            return new Answered(new Bounded(constraint, bound));
        }

        @Override
        public RuntimeException limit(CharSequence text, IdentifierFormat by, Limit limit, long bound, int index) {
            return new Answered(new Limited(limit, bound, index));
        }
    };

    /** A format of {@code format}'s options whose refusals answer what they were given. */
    private static IdentifierFormat answering(IdentifierFormat format) {
        return Formats.like(format).readRefusal(REFUSED).writeRefusal(WRITE_REFUSED).build();
    }

    /** What {@code read} answers, or what the refusal it throws was given. */
    private static Object answered(Supplier<Object> read) {
        try {
            return read.get();
        } catch (Answered answered) {
            return answered.given;
        }
    }

    /** What a read's library exception carries, in the terms of what a refusal is given, or the identifier read. */
    private static Object thrown(IdentifierFormat format, Supplier<Object> read) {
        try {
            return read.get();
        } catch (IdentifierSyntaxException e) {
            return new Refused(e.rule(), e.index());
        } catch (IdentifierConstraintException e) {
            assertEquals(e.constraint() == Constraint.MIN_LENGTH ? Formats.minLength(format) : Formats.maxLength(format),
                    e.bound());
            return e.constraint();
        } catch (IdentifierLimitException e) {
            return new Limited(e.limit(), e.bound(), e.index());
        }
    }

    /**
     * What a read answers of a range: the identifier, a {@link Refused}, a {@link Constraint} or a {@link Limited}. Every
     * other way in is held to it: what {@code readIdentifier} and {@code readString} throw, which carries the rule and
     * the index the refusal is given and nothing else; the text as given, which {@code readString} answers where the
     * identifier is read; the try reads and the check; and, of a whole {@code String}, the write, which appends the text
     * or refuses it as the read does and appends nothing.
     */
    private static Object read(IdentifierFormat format, CharSequence text, int from, int to) {
        IdentifierFormat answering = answering(format);
        Object answer = unbound(format, answered(() -> answering.readValue(text, from, to, AS_AN_OBJECT)));
        Object thrown = answer instanceof Refused r ? new Refused(r.rule, r.index) : answer;
        assertEquals(thrown, thrown(format, () -> format.readIdentifier(text, from, to)));
        boolean reads = answer instanceof String;
        String given = text instanceof Counted ? null : text.toString().substring(from, to);
        assertEquals(reads ? given : thrown, thrown(format, () -> format.readString(text, from, to)));
        assertEquals(reads ? given : answer, unbound(format, answered(() -> answering.readString(text, from, to))));
        assertEquals(reads ? Optional.of(answer) : Optional.empty(), format.tryReadIdentifier(text, from, to));
        assertEquals(reads ? Optional.of(given) : Optional.empty(), format.tryReadString(text, from, to));
        assertEquals(reads ? Optional.of(answer) : Optional.empty(), format.tryReadValue(text, from, to, AS_AN_OBJECT));
        assertEquals(reads, format.isValid(text, from, to));
        if (text instanceof String whole && from == 0 && to == whole.length()) {
            StringBuilder sink = new StringBuilder("{");
            Object written = unbound(format, answered(() -> {
                answering.write(sink, whole);
                return sink.toString();
            }));
            assertEquals(reads ? "{" + whole : answer, written);
            assertEquals(reads ? "{" + whole : "{", sink.toString());
            assertEquals(reads ? whole : thrown, thrown(format, () -> {
                StringBuilder appended = new StringBuilder();
                format.write(appended, whole);
                return appended.toString();
            }));
        }
        return answer;
    }

    /** {@code answer}, or the constraint of a {@link Bounded}, whose figure must be the format's. */
    private static Object unbound(IdentifierFormat format, Object answer) {
        if (answer instanceof Bounded(Constraint constraint, long bound)) {
            assertEquals(constraint == Constraint.MIN_LENGTH ? Formats.minLength(format) : Formats.maxLength(format), bound);
            return constraint;
        }
        return answer;
    }

    /** What a refusal of a text past a limit is given. */
    private record Limited(Limit limit, long bound, int index) {
    }

    /** What a refusal is given for a length: the constraint, and the figure the format held the length to. */
    private record Bounded(Constraint constraint, long bound) {
    }

    private static Object read(IdentifierFormat format, CharSequence text) {
        return read(format, text, 0, text.length());
    }

    @Test
    void theValueIsTheTextInTheProfilesForm() {
        assertEquals("caf\u00E9", format(Normalization.NFC).readIdentifier("cafe\u0301"));
        assertEquals("cafe\u0301", format(Normalization.NFD).readIdentifier("caf\u00E9"));
        assertEquals("file", format(Normalization.NFKC).readIdentifier("\uFB01le"));
        assertEquals("strasse", format(Normalization.NFKC_CASEFOLD).readIdentifier("Stra\u00DFe"));
        assertEquals("content-type", format(Normalization.ASCII_CASEFOLD).readIdentifier("Content-Type"));
        assertEquals("cafe\u0301", format(Normalization.NONE).readIdentifier("cafe\u0301"));
    }

    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aStringInTheFormIsAnsweredItself(Normalization form) {
        for (String text : List.of("total", "a-b", "\u4E00\u4E8C")) {
            String own = new String(text.toCharArray());
            assertNotSame(text, own);
            assertSame(own, format(form).readIdentifier(own));
            assertSame(own, format(form).readIdentifier(own, 0, own.length()));
            assertSame(own, format(form).tryReadIdentifier(own).orElseThrow());
        }
    }

    @Test
    void aRefusalIsGivenTheValueOnlyWhereTheFormChangedTheText() {
        IdentifierFormat nfc = format(Normalization.NFC);
        assertEquals(new Refused(Rule.EMPTY, 0), read(nfc, ""));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(nfc, "2nd"));
        assertEquals(new Refused(Rule.JOINER_OUT_OF_CONTEXT, 2), read(nfc, "ad\u200Cmin"));
        assertEquals(new Refused(Rule.MEDIAL_AFTER_MEDIAL, 2), read(nfc, "a--b"));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 1), read(nfc, "a b"));
        assertEquals(new Refused(Rule.MEDIAL_AT_END, 1), read(nfc, "a-"));

        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0, "2\u00E9", 0), read(nfc, "2e\u0301"));
        assertEquals(new Refused(Rule.JOINER_OUT_OF_CONTEXT, 2, "\u00E9\u200Cb", 1), read(nfc, "e\u0301\u200Cb"));
        assertEquals(new Refused(Rule.MEDIAL_AFTER_MEDIAL, 3, "\u00E9--", 2), read(nfc, "e\u0301--"));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 2, "\u00E9!", 1), read(nfc, "e\u0301!"));
        assertEquals(new Refused(Rule.MEDIAL_AT_END, 2, "\u00E9-", 1), read(nfc, "e\u0301-"));
        assertEquals(new Refused(Rule.EMPTY, 0, "", 0), read(format(Normalization.NFKC_CASEFOLD), "\u00AD\u00AD"));
    }

    /** U+FDFA is three words and the spaces between them in NFKC, so the text holds no character refused at 4. */
    @Test
    void aCharacterOnlyTheFormHoldsIsRefusedAtTheCharacterItCameFrom() {
        Refused refused = (Refused) read(format(Normalization.NFKC), "a\uFDFA!");
        assertEquals(List.of(Rule.NOT_IDENTIFIER_CHARACTER, 1, 4), List.of(refused.rule, refused.index, refused.valueIndex));
        String value = refused.value.orElseThrow();
        assertEquals(20, value.length());
        assertEquals(' ', value.charAt(4));
    }

    /**
     * A read's refusal is handed the very sequence the read was given, the same reference, with the range, so that a
     * caller may know its call by it; a write's {@code syntax} and {@code limit} are handed the caller's own
     * {@code String}, and its {@code length} no text. So for each kind of refusal.
     */
    @Test
    void aRefusalIsHandedTheVerySequenceItWasGiven() {
        List<Object> handed = new ArrayList<>();
        ReadRefusal read = new ReadRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> value, int valueIndex) {
                handed.addAll(List.of(text, from, to));
                return new Answered(rule);
            }

            @Override
            public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                           long count, long bound) {
                handed.addAll(List.of(text, from, to));
                return new Answered(constraint);
            }

            @Override
            public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit,
                                          long bound, int index) {
                handed.addAll(List.of(text, from, to));
                return new Answered(limit);
            }
        };
        WriteRefusal write = new WriteRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> value, int valueIndex) {
                handed.add(text);
                return new Answered(rule);
            }

            @Override
            public RuntimeException length(IdentifierFormat by, Constraint constraint, long count, long bound) {
                handed.add(constraint);
                return new Answered(constraint);
            }

            @Override
            public RuntimeException limit(CharSequence text, IdentifierFormat by, Limit limit, long bound, int index) {
                handed.add(text);
                return new Answered(limit);
            }
        };
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(Normalization.NFC)).maxLength(4)
                .readRefusal(read).writeRefusal(write).build();
        for (String refused : List.of("a--b", "longer", "a".repeat(8_193), "a" + "\u0301".repeat(31))) {
            String larger = "{" + refused + "}";
            for (CharSequence sequence : List.<CharSequence>of(refused, new StringBuilder(refused),
                    java.nio.CharBuffer.wrap(refused))) {
                handed.clear();
                Object whole = answered(() -> format.readIdentifier(sequence));
                assertSame(sequence, handed.get(0));
                assertEquals(List.of(0, refused.length()), handed.subList(1, 3));
                handed.clear();
                assertEquals(whole, answered(() -> format.readString(sequence)));
                assertSame(sequence, handed.get(0));
            }
            for (CharSequence sequence : List.<CharSequence>of(larger, new StringBuilder(larger))) {
                handed.clear();
                answered(() -> format.readValue(sequence, 1, 1 + refused.length(), (t, from, to, v) -> v));
                assertSame(sequence, handed.get(0));
                assertEquals(List.of(1, 1 + refused.length()), handed.subList(1, 3));
            }
            handed.clear();
            Object written = answered(() -> {
                format.write(new StringBuilder(), refused);
                return null;
            });
            assertEquals(1, handed.size());
            if (refused.equals("longer")) {
                assertEquals(Constraint.MAX_LENGTH, handed.get(0), "a write's length is handed no text");
            } else {
                assertSame(refused, handed.get(0));
            }
            assertEquals(answered(() -> format.readIdentifier(refused)), written);
        }
    }

    @Test
    void inARangeAnIndexIsIntoTheLargerText() {
        IdentifierFormat nfc = format(Normalization.NFC);
        for (CharSequence text : List.of("{a--b: e\u0301!}", new StringBuilder("{a--b: e\u0301!}"))) {
            assertEquals(new Refused(Rule.MEDIAL_AFTER_MEDIAL, 3), read(nfc, text, 1, 5));
            assertEquals(new Refused(Rule.MEDIAL_AT_END, 2), read(nfc, text, 1, 3));
            assertEquals(new Refused(Rule.NOT_START_CHARACTER, 2), read(nfc, text, 2, 5));
            assertEquals(new Refused(Rule.EMPTY, 7), read(nfc, text, 7, 7));
            assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 9, "\u00E9!", 1), read(nfc, text, 7, 10));
            assertEquals(new Refused(Rule.EMPTY, 7, "", 0), read(format(Normalization.NFKC_CASEFOLD), text.toString()
                    .replace("e\u0301", "\u00AD\u00AD"), 7, 9));
            assertEquals("\u00E9", read(nfc, text, 7, 9));
            assertEquals("e", read(nfc, text, 7, 8));
        }
        // A value index of -1 is handed where no value is, the form having left the range as it was, a whole read's too.
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 3), read(nfc, "xya!z", 2, 4));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 1), read(nfc, "a!"));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 4, "\u00E9!", 1), read(nfc, "xye\u0301!z", 2, 5));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 2, "\u00E9!", 1), read(nfc, "e\u0301!"));
    }

    /**
     * A read of a range is handed what a whole read of the range's text is: the rule, the index moved by the range's
     * start, and the same value and index into it; the index into the value is -1 exactly where no value is handed.
     */
    @Test
    void aRangedReadIsHandedWhatAWholeReadOfItsTextIs() {
        String alphabet = "abZ1-$e\u0301\u0316\u0344\u1100\u1161\u00E9\uFB01\uFDFA\u200C\u200D\u0628\u0915\u094D"
                + "\u00AD\u0430\uFF76\uFF9E";
        Random random = new Random(7);
        int refused = 0;
        int valued = 0;
        for (Normalization form : Normalization.values()) {
            IdentifierFormat format = answering(lengths(form, 0, 2_048));
            for (int t = 0; t < 2_000; t++) {
                StringBuilder built = new StringBuilder();
                for (int length = 1 + random.nextInt(10); length > 0; length--) {
                    built.append(alphabet.charAt(random.nextInt(alphabet.length())));
                }
                String text = built.toString();
                if (!(answered(() -> format.readIdentifier(text)) instanceof Refused whole)) {
                    continue;
                }
                refused++;
                valued += whole.value().isPresent() ? 1 : 0;
                Refused moved = new Refused(whole.rule(), whole.index() + 2, whole.value(), whole.valueIndex());
                String larger = "xy" + text + "z";
                assertEquals(moved, answered(() -> format.readIdentifier(larger, 2, 2 + text.length())), text);
                assertEquals(moved, answered(() -> format.readIdentifier(new StringBuilder(larger), 2, 2 + text.length())));
                assertEquals(whole.value().isEmpty(), whole.valueIndex() == -1, text);
            }
        }
        assertTrue(refused > 5_000 && valued > 2_000, refused + " refused, " + valued + " with a value");
    }

    @Test
    void aLengthIsInCodePoints() {
        for (String letter : BY_BYTES) {
            for (int count = 0; count <= 9; count++) {
                countsAs(letter.repeat(count), count);
                countsAs("a" + letter.repeat(count) + "\u07FF", 2 + count);
            }
        }
        for (String one : List.of("\u007F", "\u0080", "\u07FF", "\u0800", "\uFFFF", "\uDBFF\uDFFF")) {
            countsAs(one, 1);
        }
    }

    /** A lone surrogate counts one toward the limit; a text that holds one has no value, whose length is not judged. */
    @Test
    void aLoneSurrogateCountsOne() {
        IdentifierFormat format = format(Normalization.NFC);
        String letters = "a".repeat(8_190);
        for (String lone : List.of("\uD840", "\uDC00", "\uDC00\uD840", "\uD840\uD840\uDC00")) {
            String text = letters + lone;
            int codePoints = 8_190 + text.codePointCount(8_190, text.length());
            Object expected = codePoints > 8_192 ? new Limited(Limit.INPUT_LENGTH, 8_192, text.offsetByCodePoints(0, 8_192))
                    : new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 8_190);
            assertEquals(expected, read(format, text), lone.chars().boxed().toList().toString());
        }
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(format, letters + "\uDC00\uD840a"));
    }

    private static void countsAs(String text, int codePoints) {
        for (CharSequence sequence : List.of(text, new StringBuilder(text))) {
            for (int length = 1; length <= codePoints + 2; length++) {
                String what = text.chars().boxed().toList() + " as " + length;
                assertEquals(codePoints < length, read(lengths(length, 2_048), sequence) == Constraint.MIN_LENGTH, what);
                assertEquals(codePoints > length, read(lengths(0, length), sequence) == Constraint.MAX_LENGTH, what);
            }
        }
    }

    @Test
    void aPairARangeCutsCountsAsTheHalfItHolds() {
        String text = "a".repeat(8_191) + "\uD840\uDC00b";
        IdentifierFormat format = lengths(0, 2_048);
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 8_191), read(format, text, 0, 8_192));
        assertEquals(Constraint.MAX_LENGTH, read(format, text, 0, 8_193));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_193), read(format, text, 0, 8_194));
        assertEquals(Constraint.MAX_LENGTH, read(format, text, 1, 8_194));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 8_192), read(format, text, 8_192, 8_194));
        assertEquals("a\uD840\uDC00", read(lengths(2, 2), text, 8_190, 8_193));
    }

    /** The value is what is kept and compared, so it is what a length holds: two ligatures fold to five letters. */
    @Test
    void aLengthIsTheValuesAndNotTheTexts() {
        IdentifierFormat casefold = IdentifierFormat.builder().profile(profile(Normalization.NFKC_CASEFOLD)).maxLength(5)
                .build();
        assertEquals("ffifi", casefold.readIdentifier("\uFB03\uFB01"));
        assertEquals(Constraint.MAX_LENGTH, read(casefold, "\uFB03\uFB01\uFB01"));
        assertEquals(Constraint.MAX_LENGTH, read(casefold, "\uFDFA"));
        IdentifierFormat nfc = IdentifierFormat.builder().profile(profile(Normalization.NFC)).maxLength(1).build();
        assertEquals("\u00E9", nfc.readIdentifier("e\u0301"));
        assertEquals("\u00E9", nfc.readIdentifier("\u00E9"));
        IdentifierFormat fewest = IdentifierFormat.builder().profile(profile(Normalization.NFKC_CASEFOLD)).minLength(2)
                .build();
        assertEquals(Constraint.MIN_LENGTH, read(fewest, "a\u00AD\u00AD"));
        assertEquals(Constraint.MIN_LENGTH, read(fewest, "\u00AD\u00AD"));
        assertEquals("ab", read(fewest, "a\u00ADB"));
        assertTrue(fewest.isValid("a\u00ADB"));
        assertFalse(fewest.isValid("a\u00AD"));
        assertFalse(casefold.isValid("\uFDFA"));
    }

    @Test
    void theLengthsAFormatIsMadeWithByDefaultAndAtMost() {
        IdentifierFormat plain = format(Normalization.NONE);
        assertEquals(List.of(0, 256), List.of(Formats.minLength(plain), Formats.maxLength(plain)));
        assertEquals(List.of(0L, 256L), List.of(plain.minLength(), plain.maxLength()),
                "a length not set is answered as the default in force");
        assertEquals(profile(Normalization.NONE), plain.profile());
        assertEquals(List.of(3L, 2_048L), List.of(lengths(3, 2_048).minLength(), lengths(3, 2_048).maxLength()),
                "a length set is answered");
        for (String letter : BY_BYTES) {
            for (IdentifierFormat format : List.of(plain, lengths(0, 2_048))) {
                String longest = letter.repeat(Formats.maxLength(format));
                assertEquals(longest, read(format, longest));
                assertEquals(Constraint.MAX_LENGTH, read(format, longest + letter));
            }
        }
    }

    @Test
    void lengthsThatMakeNoFormatAreRefused() {
        long[][] refused = {{-1, 256}, {Long.MIN_VALUE, 256}, {0, 0}, {0, -1}, {0, 2_049}, {0, Integer.MAX_VALUE + 1L},
            {0, Long.MAX_VALUE}, {Integer.MAX_VALUE + 1L, 2_048}, {3, 2}};
        for (long[] each : refused) {
            assertThrows(IllegalArgumentException.class, () -> lengths(each[0], each[1]), each[0] + ", " + each[1]);
        }
        IdentifierFormat.Builder builder = IdentifierFormat.builder().profile(profile(Normalization.NFC)).minLength(257);
        assertThrows(IllegalArgumentException.class, builder::build);
        assertEquals(257, builder.maxLength(257).build().minLength());
        assertEquals(2_048, lengths(2_048, 2_048).minLength());
        assertEquals(1, lengths(0, 1).maxLength());
    }

    @Test
    void aTextIsRefusedForItsLengthBeforeAnythingElse() {
        assertEquals(Constraint.MIN_LENGTH, read(lengths(2, 5), "1"));
        assertEquals(Constraint.MIN_LENGTH, read(lengths(1, 5), ""));
        assertEquals(Constraint.MAX_LENGTH, read(lengths(2, 5), "1 2 3 "));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(lengths(2, 5), "1 2 3"));
    }

    /**
     * {@code violation} of this text takes seconds. It is more than twice the limit in UTF-16 units, so more code points
     * than it whatever its units hold, and the format puts none of it in a form, whatever its options: it reads only as
     * far as the code point past the limit, to say where that is.
     */
    @Test
    void aLongTextIsPutInNoForm() {
        assertEquals(131_073, MARKS.length());
        for (Normalization form : Normalization.values()) {
            IdentifierFormat format = IdentifierFormat.builder().profile(profile(form)).maxLength(2_048).build();
            assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(format, MARKS));
            assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_193), read(format, MARKS, 1, 16_386));
            assertEquals(Optional.empty(), format.tryReadIdentifier(MARKS));
            Counted text = new Counted(MARKS);
            assertEquals(false, format.isValid(text));
            assertEquals(0, text.reads, form.toString());
            assertThrows(IdentifierLimitException.class, () -> format.readIdentifier(text));
            assertEquals(8_192, text.reads, form.toString());
        }
    }

    /**
     * The limit is the text's as it is written, in code points, whatever the value would be, and is judged before
     * anything else: a pair counts one, and a lone surrogate past the limit is not reached.
     */
    @Test
    void theLimitIsOfTheTextAndNotTheValue() {
        IdentifierFormat casefold = format(Normalization.NFKC_CASEFOLD);
        String hyphens = "a" + "\u00AD".repeat(8_191);
        assertEquals("a", casefold.readIdentifier(hyphens));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(casefold, hyphens + "\u00AD"));
        assertFalse(casefold.isValid(hyphens + "\u00AD"));
        String pairs = "\uD840\uDC00".repeat(8_192);
        assertEquals(Constraint.MAX_LENGTH, read(format(Normalization.NFC), pairs));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 16_384), read(format(Normalization.NFC), pairs + "a"));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192),
                read(format(Normalization.NFC), "1".repeat(8_192) + "\uD800"));
    }

    /** One mark of each combining class from 232 down to 1, an order the JDK's sort undoes a pair at a time. */
    private static final int[] DESCENDING = {0x0315, 0x0301, 0x05AE, 0x059A, 0x0316, 0x1DFA, 0x031B, 0x1DCE, 0x0321,
            0x0F74, 0x0F72, 0x0F71, 0x0EC8, 0x0EB8, 0x0E48, 0x0E38, 0x0C56, 0x0C55, 0x0711, 0x0670, 0x0652, 0x094D, 0x093C,
            0x0334};

    /** {@code a} and then {@code marks} more, in runs of each of {@link #DESCENDING} in turn. */
    private static String descending(int marks) {
        StringBuilder text = new StringBuilder("a");
        int left = marks;
        for (int i = 0; i < DESCENDING.length; i++) {
            int run = left / (DESCENDING.length - i);
            text.append(Character.toString(DESCENDING[i]).repeat(run));
            left -= run;
        }
        return text.toString();
    }

    /**
     * The JDK sorts this text's 8,191 marks in time that grows with the square of their number, a tenth of a second in
     * NFC. The format puts none of it in a form, in any form, and copies none of it.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aTextWithMoreThanThirtyMarksInARowIsPutInNoForm(Normalization form) {
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(form)).maxLength(2_048).build();
        String text = descending(8_191);
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, text));
        assertFalse(format.isValid(text));
        assertThrows(IdentifierLimitException.class, () -> format.readIdentifier(new Counted(text)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 0), read(format, "\u0301".repeat(31)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 3), read(format, "a\u0301".repeat(2) + "\u0301".repeat(30)));
    }

    /**
     * Thirty marks in a row read, in every form, and so does a run the form makes longer: U+1F82 and 30 U+0344 are 63
     * marks in a row in NFD.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void thirtyMarksInARowRead(Normalization form) {
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(form)).maxLength(2_048).build();
        String runs = descending(30).repeat(66);
        assertEquals(2_046, runs.length());
        assertEquals(form.apply(runs), read(format, runs));
        assertTrue(format.isValid(runs));
        assertEquals(form.apply("a" + "\u0301".repeat(30)), read(format, "a" + "\u0301".repeat(30)));
        String lengthened = "\u1F82" + "\u0344".repeat(30);
        assertEquals(64, Normalization.NFD.apply(lengthened).length());
        assertEquals(form.apply(lengthened), read(format, lengthened));
    }

    /**
     * A run is counted in the text as written, whatever the form: a default ignorable that is no mark joins the marks
     * either side of it, as {@code NFKC_CASEFOLD} removes it, and the half-width sound marks count, as NFKC makes them
     * marks.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aRunIsTheTextsAsWrittenWhateverTheForm(Normalization form) {
        IdentifierFormat format = format(form);
        String fifteen = "\u0301".repeat(15);
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, "a" + fifteen + "\u00AD" + fifteen + "\u0301"));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, "\uFF76" + "\uFF9E".repeat(31)));
        assertFalse(read(format, "a" + fifteen + "b" + fifteen + "\u0301") instanceof Limited);
        assertFalse(read(format, "\uFF76" + "\uFF9E".repeat(30)) instanceof Limited);
    }

    /**
     * Marks in a row come after the input ceiling and a lone surrogate, wherever each is in the text, and before the
     * value's length and the profile.
     */
    @Test
    void marksInARowAreJudgedAfterALoneSurrogateAndBeforeTheValue() {
        String run = "a" + "\u0301".repeat(31);
        IdentifierFormat format = format(Normalization.NFC);
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(format, run + "b".repeat(8_161)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, run + "b".repeat(8_160)));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 32), read(format, run + "\uD800"));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(format, "\uDC00" + run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(lengths(0, 2), run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(lengths(40, 50), run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, "1" + run.substring(1)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 2), read(format, "a!" + run.substring(1)));
        assertFalse(format.isValid(run));
        assertFalse(lengths(0, 2).isValid(run));
    }

    /** The index is into the caller's text, and the marks outside the range are not read. */
    @Test
    void aRunsIndexIsIntoTheLargerText() {
        IdentifierFormat format = format(Normalization.NFC);
        String larger = "\u0301".repeat(20) + "{ a" + "\u0301".repeat(31) + " }";
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 23), read(format, larger, 22, 54));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 23), read(format, new StringBuilder(larger), 22, 54));
        assertEquals(Unicode.nfc("a" + "\u0301".repeat(30)), read(format, larger, 22, 53));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 10), read(format, larger, 10, 20));
    }

    /** A text with a lone surrogate has no value, so no length of one: it is refused for it whatever its length. */
    @Test
    void aLoneSurrogateIsRefusedBeforeTheValuesLength() {
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 3), read(lengths(0, 2), "abc\uD800"));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(lengths(2, 5), "\uD800"));
        assertFalse(lengths(0, 2).isValid("abc\uD800"));
    }

    /**
     * A value function, given at the read, is handed the sequence and the range the read was, and the identifier; a
     * refusal, given on the builder, is handed what the read was and why it refused, and its exception is thrown.
     */
    @Test
    void theFunctionsOfTheCallersMakeTheValueAndAnswerARefusal() {
        List<Object> given = new ArrayList<>();
        List<IdentifierFormat> handed = new ArrayList<>();
        IdentifierValue<String> value = (text, from, to, name) -> {
            given.addAll(List.of(text, from, to, name));
            return "value";
        };
        ReadRefusal refusal = new ReadRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> name, int nameIndex) {
                given.addAll(List.of(text, from, to, rule, index, name, nameIndex));
                handed.add(by);
                return new Answered("syntax");
            }

            @Override
            public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                           long count, long bound) {
                given.addAll(List.of(text, from, to, constraint, count, bound));
                handed.add(by);
                return new Answered("constraint");
            }

            @Override
            public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit,
                                          long bound, int index) {
                given.addAll(List.of(text, from, to, limit, bound, index));
                handed.add(by);
                return new Answered("limit");
            }
        };
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(Normalization.NFC)).minLength(1).maxLength(4)
                .readRefusal(refusal).build();
        StringBuilder text = new StringBuilder("-a--e\u0301!longer");
        List<Object> expected = List.of(text, 1, 4, Rule.MEDIAL_AFTER_MEDIAL, 3, Optional.empty(), -1,
                text, 4, 7, Rule.NOT_IDENTIFIER_CHARACTER, 6, Optional.of("\u00E9!"), 1,
                text, 3, 3, Constraint.MIN_LENGTH, 0L, 1L, text, 7, 13, Constraint.MAX_LENGTH, 6L, 4L,
                text, 1, 2, "a", text, 4, 6, "\u00E9");
        assertEquals("syntax", answered(() -> format.readValue(text, 1, 4, value)));
        assertEquals("syntax", answered(() -> format.readValue(text, 4, 7, value)));
        assertEquals("constraint", answered(() -> format.readValue(text, 3, 3, value)));
        assertEquals("constraint", answered(() -> format.readValue(text, 7, 13, value)));
        assertEquals("value", format.readValue(text, 1, 2, value));
        assertEquals("value", format.readValue(text, 4, 6, value));
        assertEquals(expected, given);
        given.clear();
        assertEquals("value", format.readValue("e\u0301", value));
        assertEquals("syntax", answered(() -> format.readValue("1", value)));
        assertEquals("syntax", answered(() -> format.readIdentifier("1")));
        assertEquals("limit", answered(() -> format.readString("a".repeat(8_193))));
        assertEquals(List.of("e\u0301", 0, 2, "\u00E9", "1", 0, 1, Rule.NOT_START_CHARACTER, 0, Optional.empty(), -1,
                "1", 0, 1, Rule.NOT_START_CHARACTER, 0, Optional.empty(), -1), given.subList(0, 18));
        assertEquals(List.of(Limit.INPUT_LENGTH, 8_192L, 8_192), given.subList(21, 24));
        assertEquals(7, handed.size());
        handed.forEach(by -> assertSame(format, by, "a refusal is handed the format that refused"));
        given.clear();
        assertEquals(Optional.of("value"), format.tryReadValue("e\u0301", value));
        assertEquals(Optional.of("value"), format.tryReadValue(text, 1, 2, value));
        assertEquals(List.of("e\u0301", 0, 2, "\u00E9", text, 1, 2, "a"), given);
        given.clear();
        for (String refused : List.of("1", "", "longer", "a".repeat(8_193), "a" + "\u0301".repeat(31))) {
            assertEquals(Optional.empty(), format.tryReadValue(refused, value));
            assertEquals(Optional.empty(), format.tryReadIdentifier(refused));
            assertEquals(Optional.empty(), format.tryReadString(refused));
            assertFalse(format.isValid(refused));
        }
        assertTrue(format.isValid("e\u0301"));
        assertEquals(List.of(), given);
    }

    /** One value function serves every format, and each read may take another: it is no option of the format. */
    @Test
    void aValueFunctionIsGivenAtTheRead() {
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(Normalization.NFC)).minLength(2).build();
        IdentifierValue<Integer> length = (text, from, to, value) -> value.length();
        IdentifierValue<Integer> written = (text, from, to, value) -> to - from;
        assertThrows(IdentifierConstraintException.class, () -> format.readValue("e\u0301e\u0301", 0, 2,
                (text, from, to, value) -> fail("made of a text refused")));
        assertEquals(2, format.readValue("e\u0301e\u0301", length));
        assertEquals(4, format.readValue("e\u0301e\u0301", written));
        assertEquals(Optional.of(2), format.tryReadValue("e\u0301e\u0301", 0, 4, length));
        assertEquals(4, IdentifierFormat.builder().profile(profile(Normalization.NONE)).build()
                .readValue("e\u0301e\u0301", length));
        assertThrows(IdentifierConstraintException.class, () -> format.readValue("a", length));
    }

    /** A builder states options, and a format built is not changed by what is set on its builder after. */
    @Test
    void aFormatIsNotChangedByItsBuilder() {
        IdentifierFormat.Builder names = IdentifierFormat.builder().profile(profile(Normalization.NFC)).minLength(2);
        IdentifierFormat two = names.build();
        names.maxLength(3).minLength(1).profile(profile(Normalization.NONE)).readRefusal(REFUSED);
        IdentifierFormat three = names.build();
        assertEquals(List.of(2, 256, profile(Normalization.NFC)), List.of(Formats.minLength(two), Formats.maxLength(two),
                Formats.profile(two)));
        assertEquals(List.of(1, 3, profile(Normalization.NONE)),
                List.of(Formats.minLength(three), Formats.maxLength(three), Formats.profile(three)));
        assertThrows(IdentifierConstraintException.class, () -> two.readIdentifier("a"));
        assertEquals(new Bounded(Constraint.MAX_LENGTH, 3), answered(() -> three.readIdentifier("abcd")));
        assertEquals("abc", three.readIdentifier("abc"));
    }

    /** No read answers null: a value function that answers null is a fault of the caller's, and its read throws. */
    @Test
    void aValueFunctionMayNotAnswerNull() {
        IdentifierFormat format = format(Normalization.NFC);
        IdentifierValue<String> nothing = (text, from, to, value) -> null;
        for (String text : List.of("a", "e\u0301")) {
            assertEquals("the value function answered null",
                    assertThrows(NullPointerException.class, () -> format.readValue(text, nothing)).getMessage());
            assertEquals("the value function answered null",
                    assertThrows(NullPointerException.class, () -> format.tryReadValue(text, nothing)).getMessage());
            assertTrue(format.isValid(text));
        }
        assertThrows(IdentifierSyntaxException.class, () -> format.readValue("1", nothing));
        assertEquals(Optional.empty(), format.tryReadValue("1", nothing), "a text refused calls no value function");
        // Every form, a text it leaves and one it changes, whole and as a range: the same type and message.
        for (Normalization form : Normalization.values()) {
            IdentifierFormat formed = format(form);
            for (String text : List.of("a", "e\u0301", "\u212B")) {
                String padded = "{" + text + "}";
                for (Supplier<Object> read : List.<Supplier<Object>>of(() -> formed.readValue(text, nothing),
                        () -> formed.readValue(padded, 1, padded.length() - 1, nothing),
                        () -> formed.tryReadValue(text, nothing),
                        () -> formed.tryReadValue(padded, 1, padded.length() - 1, nothing))) {
                    NullPointerException thrown = assertThrows(NullPointerException.class, read::get, form + " " + text);
                    assertEquals("the value function answered null", thrown.getMessage(), form + " " + text);
                }
            }
            assertEquals(Optional.empty(), formed.tryReadValue("1", nothing), form.name());
            assertEquals(Optional.empty(), formed.tryReadValue("{1}", 1, 2, nothing), form.name());
        }
    }

    /**
     * The format answers its ceiling, 2,048, whatever its {@code maxLength}; the builder takes it and refuses one more; a
     * value of one code point more, under a {@code maxLength} at the ceiling, is refused for {@code MAX_LENGTH} with the
     * ceiling as its bound, by a read and a write, and judged on the value after its form; and a text past 8,192 code
     * points is the limit {@code INPUT_LENGTH}, which is of the text and not the ceiling.
     */
    @Test
    void aFormatAnswersItsCeilingWhichIsOfTheValueAndNotTheLimitOfTheText() {
        assertEquals(2_048L, IdentifierFormat.STANDARD.maxLengthCeiling());
        assertEquals(2_048L, IdentifierFormat.builder().maxLength(1).build().maxLengthCeiling());
        IdentifierFormat widest = IdentifierFormat.builder().maxLength(2_048).build();
        assertEquals(List.of(2_048L, 2_048L), List.of(widest.maxLength(), widest.maxLengthCeiling()));
        assertThrows(IllegalArgumentException.class,
                () -> IdentifierFormat.builder().maxLength(widest.maxLengthCeiling() + 1).build());
        assertTrue(widest.isValid("a".repeat(2_048)));
        String past = "a".repeat(2_049);
        for (Supplier<Object> refused : List.<Supplier<Object>>of(() -> widest.readIdentifier(past), () -> {
            widest.write(new StringBuilder(), past);
            return null;
        })) {
            IdentifierConstraintException e = assertThrows(IdentifierConstraintException.class, refused::get);
            assertEquals(List.of(Constraint.MAX_LENGTH, widest.maxLengthCeiling(), 2_049L),
                    List.of(e.constraint(), e.bound(), e.count()));
        }
        // U+FDFA is eighteen code points in NFKC: 114 of them are a value of 2,052, past the ceiling.
        IdentifierFormat nfkc = IdentifierFormat.builder().profile(profile(Normalization.NFKC)).maxLength(2_048).build();
        IdentifierConstraintException formed = assertThrows(IdentifierConstraintException.class,
                () -> nfkc.readIdentifier("\uFDFA".repeat(114)));
        assertEquals(List.of(Constraint.MAX_LENGTH, nfkc.maxLengthCeiling(), 2_052L),
                List.of(formed.constraint(), formed.bound(), formed.count()));
        IdentifierLimitException limit = assertThrows(IdentifierLimitException.class,
                () -> widest.readIdentifier("a".repeat(8_193)));
        assertEquals(List.of(Limit.INPUT_LENGTH, 8_192L), List.of(limit.limit(), limit.bound()));
    }

    /**
     * An exception is the caller's: it is not taken for a refusal, or answered again. What a
     * refusal answers is thrown, and what it throws itself is thrown in its place.
     */
    @Test
    void whatAFunctionReturnsOrThrowsIsTheReads() {
        ReadRefusal unasked = new ReadRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> value, int valueIndex) {
                return fail("asked of " + text);
            }

            @Override
            public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                           long count, long bound) {
                return fail("asked of " + text);
            }

            @Override
            public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit,
                                          long bound, int index) {
                return fail("asked of " + text);
            }
        };
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(Normalization.NFC)).readRefusal(unasked)
                .build();
        for (String text : List.of("a", "e\u0301")) {
            assertEquals(1, format.<Integer>readValue(text, (t, from, to, value) -> value.length()));
            IllegalStateException thrown = new IllegalStateException("a name of the caller's own rule");
            IdentifierValue<Integer> throwing = (t, from, to, value) -> {
                throw thrown;
            };
            assertSame(thrown, assertThrows(IllegalStateException.class, () -> format.readValue(text, throwing)));
            assertSame(thrown, assertThrows(IllegalStateException.class, () -> format.tryReadValue(text, throwing)));
        }
        IdentifierValue<Integer> unmade = (text, from, to, value) -> fail("made of " + text);
        IllegalStateException diagnostic = new IllegalStateException("a diagnostic of the caller's");
        IllegalStateException failing = new IllegalStateException("a refusal that fails");
        ReadRefusal answering = new ReadRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> value, int valueIndex) {
                if (index > 0) {
                    throw failing;
                }
                return diagnostic;
            }

            @Override
            public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                           long count, long bound) {
                return fail("a length refused");
            }

            @Override
            public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit,
                                          long bound, int index) {
                return fail("a limit passed");
            }
        };
        IdentifierFormat diagnosing = IdentifierFormat.builder().profile(profile(Normalization.NFC))
                .readRefusal(answering).build();
        for (String text : List.of("1", "e\u0301!", "\uD800")) {
            RuntimeException expected = text.equals("e\u0301!") ? failing : diagnostic;
            assertSame(expected, assertThrows(IllegalStateException.class, () -> diagnosing.readValue(text, unmade)));
            assertSame(expected, assertThrows(IllegalStateException.class, () -> diagnosing.readIdentifier(text)));
            assertSame(expected, assertThrows(IllegalStateException.class, () -> diagnosing.readString(text)));
            assertEquals(Optional.empty(), diagnosing.tryReadValue(text, unmade));
        }
    }

    @Test
    void aRefusalAnswersEachKindByItsOwnMethod() {
        IdentifierFormat reader = answering(IdentifierFormat.builder().profile(profile(Normalization.NFC)).minLength(1)
                .maxLength(3).build());
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), answered(() -> reader.readIdentifier("1")));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 2, "\u00E9!", 1),
                answered(() -> reader.readString("e\u0301!")));
        assertEquals(new Bounded(Constraint.MIN_LENGTH, 1), answered(() -> reader.readIdentifier("")));
        assertEquals(new Bounded(Constraint.MAX_LENGTH, 3), answered(() -> reader.readIdentifier("{long}", 1, 5)));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_193),
                answered(() -> reader.readIdentifier("{" + "a".repeat(8_193) + "}", 1, 8_194)));
    }

    /**
     * The default bound and the limit refuse a long text, though the caller set neither, and a refusal answers it as any
     * other.
     */
    @Test
    void aRefusalAnswersALongText() {
        IdentifierFormat format = answering(format(Normalization.NFC));
        for (String text : List.of("a".repeat(257), "a".repeat(100_000), "1".repeat(100_000))) {
            Class<?> kind = text.length() == 257 ? Bounded.class : Limited.class;
            assertEquals(kind, answered(() -> format.readIdentifier(text)).getClass());
            assertEquals(kind, answered(() -> format.readIdentifier("{" + text + "}", 1, 1 + text.length())).getClass());
        }
    }

    @Test
    void aRefusalAndAValueFunctionTakeNoNull() {
        IdentifierFormat.Builder builder = IdentifierFormat.builder();
        assertThrows(NullPointerException.class, () -> builder.readRefusal(null));
        assertThrows(NullPointerException.class, () -> builder.writeRefusal(null));
        assertThrows(NullPointerException.class, () -> builder.profile(null));
        assertThrows(NullPointerException.class, () -> IdentifierFormat.STANDARD.readValue("a", null));
        assertThrows(NullPointerException.class, () -> IdentifierFormat.STANDARD.tryReadValue("a", 0, 1, null));
    }

    /** The library's refusals are the format's defaults, and a write's throws what a read of the same text throws. */
    @Test
    void theThrowingRefusalsThrowWhatAReadThrows() {
        IdentifierFormat given = IdentifierFormat.builder().profile(profile(Normalization.NONE)).minLength(1).maxLength(3)
                .readRefusal(ReadRefusal.throwing()).writeRefusal(WriteRefusal.throwing()).build();
        for (String text : List.of("1", "a b", "", "long", "a".repeat(8_193), "a" + "\u0301".repeat(31))) {
            RuntimeException own = assertThrows(RuntimeException.class, () -> lengths(1, 3).readIdentifier(text));
            RuntimeException bound = assertThrows(own.getClass(), () -> given.readIdentifier(text));
            RuntimeException written = assertThrows(own.getClass(), () -> given.write(new StringBuilder(), text));
            assertEquals(own.getMessage(), bound.getMessage());
            assertEquals(own.getMessage(), written.getMessage());
        }
    }

    /** What is given to a refusal is what words it, so a caller's message and the exception's say the same. */
    @ParameterizedTest
    @EnumSource(names = {"NFC", "NFKC_CASEFOLD"})
    void aRefusalsDetailIsTheWordsOfTheException(Normalization form) {
        IdentifierFormat format = format(form);
        IdentifierFormat words = IdentifierFormat.builder().profile(Formats.profile(format)).readRefusal(new ReadRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat by, Rule rule, int index,
                                           Optional<String> value, int valueIndex) {
                return new Answered(ReadRefusal.detail(rule, index));
            }

            @Override
            public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat by, Constraint constraint,
                                           long count, long bound) {
                return fail("a length refused");
            }

            @Override
            public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat by, Limit limit,
                                          long bound, int index) {
                return fail("a limit passed");
            }
        }).build();
        for (String text : List.of("", "\u00AD", "1", "a--", "a b", "a-", "ad\u200Cmin!", "\u00C9!", "e\u0301!", "a\uD800",
                "\uD835\uDFCEa", "a\uDBFF\uDFFF")) {
            IdentifierSyntaxException whole = assertThrows(IdentifierSyntaxException.class,
                    () -> format.readIdentifier(text));
            assertEquals(whole.detail(), answered(() -> words.readIdentifier(text)));
            String larger = "{" + text + "}";
            int to = 1 + text.length();
            IdentifierSyntaxException ranged = assertThrows(IdentifierSyntaxException.class,
                    () -> format.readIdentifier(larger, 1, to));
            assertEquals(ranged.detail(), answered(() -> words.readIdentifier(larger, 1, to)));
            for (IdentifierSyntaxException e : List.of(whole, ranged)) {
                assertEquals("the text " + e.detail(), e.getMessage());
            }
        }
        assertEquals("a", words.readIdentifier("a"));
    }

    /** The words may change. That they say where the character is, and the unit of a length, may not. */
    @Test
    void aMessageSaysWhereTheCharacterIs() {
        IdentifierFormat nfc = format(Normalization.NFC);
        assertEquals("the text has a character at index 3 that follows another medial character",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.readIdentifier("{a--}", 1, 4)).getMessage());
        assertEquals("the text has a character at index 2 that cannot appear in an identifier",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.readIdentifier("e\u0301!")).getMessage());
        assertEquals("the text is empty, or empty once normalized, and an identifier may not be",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.readIdentifier("")).getMessage());
        assertEquals("is empty, or empty once normalized, and an identifier may not be",
                assertThrows(IdentifierSyntaxException.class,
                        () -> format(Normalization.NFKC_CASEFOLD).readIdentifier("\u00AD")).detail());
        assertEquals("has a character at index 1 that cannot appear in an identifier",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.readIdentifier("a\uDBFF\uDFFF")).detail());
        for (int length : new int[] {1, 5}) {
            String message = assertThrows(IdentifierConstraintException.class,
                    () -> lengths(2, 4).readIdentifier("a".repeat(length))).getMessage();
            assertTrue(message.endsWith(length == 1 ? "shorter than the format's minLength, 2 code points"
                    : "longer than the format's maxLength, 4 code points"), message);
        }
    }

    /** A length's figure is the option's: the format's {@code minLength} or {@code maxLength}, set or by default. */
    @Test
    void aConstraintsBoundIsTheFormatsFigure() {
        assertEquals(2, assertThrows(IdentifierConstraintException.class, () -> lengths(2, 4).readIdentifier("a")).bound());
        assertEquals(4, assertThrows(IdentifierConstraintException.class,
                () -> lengths(2, 4).readIdentifier("abcde")).bound());
        assertEquals(256, assertThrows(IdentifierConstraintException.class,
                () -> format(Normalization.NFC).readIdentifier("a".repeat(257))).bound());
    }

    /**
     * A length's count is the value's code points, the text in the profile's form: of a read and of a write, of a whole
     * text and of a range, of a {@code String} and of another sequence, the one the caller's refusals are handed. A
     * supplementary character counts one, and a form that lengthens or shortens the text moves the count with it. The
     * message is unchanged, and states the bound and no count.
     */
    @Test
    void aConstraintsCountIsTheValuesCodePoints() {
        record Length(IdentifierFormat format, String text, Constraint constraint, long count, long bound) {
        }
        String bold = "\uD835\uDC00";
        List<Length> lengths = List.of(
                new Length(lengths(2, 4), "a", Constraint.MIN_LENGTH, 1, 2),
                new Length(lengths(2, 4), "abcde", Constraint.MAX_LENGTH, 5, 4),
                new Length(lengths(0, 2), bold.repeat(3), Constraint.MAX_LENGTH, 3, 2),
                new Length(lengths(Normalization.NFC, 2, 4), "e\u0301", Constraint.MIN_LENGTH, 1, 2),
                new Length(lengths(Normalization.NFKC, 0, 17), "\uFDFA", Constraint.MAX_LENGTH, 18, 17),
                new Length(lengths(Normalization.NFKC_CASEFOLD, 1, 4), "\u00AD".repeat(3), Constraint.MIN_LENGTH, 0, 1),
                new Length(format(Normalization.NFC), "a".repeat(257), Constraint.MAX_LENGTH, 257, 256));
        for (Length length : lengths) {
            IdentifierFormat format = length.format();
            String text = length.text();
            List<IdentifierConstraintException> thrown = List.of(
                    assertThrows(IdentifierConstraintException.class, () -> format.readIdentifier(text)),
                    assertThrows(IdentifierConstraintException.class,
                            () -> format.readString(new StringBuilder("(" + text + ")"), 1, text.length() + 1)),
                    assertThrows(IdentifierConstraintException.class, () -> format.write(new StringBuilder(), text)));
            for (IdentifierConstraintException e : thrown) {
                assertEquals(length.constraint(), e.constraint(), text);
                assertEquals(length.count(), e.count(), text);
                assertEquals(length.bound(), e.bound(), text);
                assertTrue(e.getMessage().endsWith(", " + length.bound() + " code points"), e.getMessage());
            }
            long[] handed = new long[2];
            IdentifierFormat told = Formats.like(format).readRefusal(new ReadRefusal() {
                @Override
                public RuntimeException syntax(CharSequence t, int from, int to, IdentifierFormat f, Rule rule,
                                               int index, Optional<String> value, int valueIndex) {
                    return new IllegalStateException("syntax");
                }

                @Override
                public RuntimeException length(CharSequence t, int from, int to, IdentifierFormat f,
                                               Constraint constraint, long count, long bound) {
                    handed[0] = count;
                    return new IllegalStateException("length");
                }

                @Override
                public RuntimeException limit(CharSequence t, int from, int to, IdentifierFormat f, Limit limit,
                                              long bound, int index) {
                    return new IllegalStateException("limit");
                }
            }).writeRefusal(new WriteRefusal() {
                @Override
                public RuntimeException syntax(CharSequence t, IdentifierFormat f, Rule rule, int index,
                                               Optional<String> value, int valueIndex) {
                    return new IllegalStateException("syntax");
                }

                @Override
                public RuntimeException length(IdentifierFormat f, Constraint constraint, long count, long bound) {
                    handed[1] = count;
                    return new IllegalStateException("length");
                }

                @Override
                public RuntimeException limit(CharSequence t, IdentifierFormat f, Limit limit, long bound, int index) {
                    return new IllegalStateException("limit");
                }
            }).build();
            assertEquals("length", assertThrows(IllegalStateException.class, () -> told.readIdentifier(text))
                    .getMessage());
            assertEquals("length", assertThrows(IllegalStateException.class,
                    () -> told.write(new StringBuilder(), text)).getMessage());
            assertEquals(length.count(), handed[0], text);
            assertEquals(length.count(), handed[1], text);
        }
        String message = assertThrows(IdentifierConstraintException.class, () -> lengths(2, 4).readIdentifier("abcde"))
                .getMessage();
        assertEquals("the text, in the profile's form, is longer than the format's maxLength, 4 code points", message);
    }

    /**
     * Every refusal a read throws is of the sealed base, and a switch over it needs no {@code default}: this one does
     * not compile if a kind is added.
     */
    @Test
    void everyRefusalIsOneOfTheKindsTheBasePermits() {
        IdentifierFormat format = lengths(1, 3);
        List<String> kinds = new ArrayList<>();
        for (String text : List.of("1", "long", "a".repeat(8_193), "a" + "\u0301".repeat(31))) {
            IdentifierParserException refused = assertThrows(IdentifierParserException.class,
                    () -> format.readIdentifier(text));
            kinds.add(switch (refused) {
                case IdentifierSyntaxException s -> "syntax " + s.rule();
                case IdentifierConstraintException c -> "constraint " + c.constraint() + " " + c.bound();
                case IdentifierLimitException l -> "limit " + l.limit() + " " + l.bound();
            });
            assertInstanceOf(IllegalArgumentException.class, refused);
        }
        assertEquals(List.of("syntax NOT_START_CHARACTER", "constraint MAX_LENGTH 3", "limit INPUT_LENGTH 8192",
                "limit MARKS_IN_A_ROW 30"), kinds);
        assertEquals(Set.of(IdentifierSyntaxException.class, IdentifierConstraintException.class,
                IdentifierLimitException.class), Set.of(IdentifierParserException.class.getPermittedSubclasses()));
    }

    /**
     * Whatever the form would make of it: U+200C removed joins the halves of U+1D400, whose form is {@code a}, and those of
     * U+20000, which is its own. A profile that adds a surrogate admits one, and a format of it does not.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aLoneSurrogateIsRefusedBeforeAnythingElseOfTheText(Normalization form) {
        IdentifierProfile adding = Unicode.identifierProfile().startAdd("\uD835\uD840").continueAdd("\uDC00")
                .normalization(form).build();
        assertEquals(Optional.empty(), adding.violation("\uD835"));
        for (IdentifierFormat format : List.of(format(form), IdentifierFormat.builder().profile(adding).build())) {
            refusedAt(0, format, "\uD835");
            refusedAt(0, format, "\uD835\u200C\uDC00");
            refusedAt(0, format, "\uD840\u200C\uDC00");
            refusedAt(0, format, "\uDC00\uD835");
            refusedAt(0, format, "\uD835A");
            refusedAt(1, format, "b\uD835\u00AD\uDC00");
            refusedAt(1, format, "1\uD835");
            refusedAt(1, format, "A\uDC00");
            refusedAt(3, format, "e\u0301!\uD840");
            refusedAt(2, format, "\uD840\uDC00\uDC00");
            refusedAt(1, format, "\uFDFA\uD840\uD840\uDC00");
        }
    }

    private static void refusedAt(int index, IdentifierFormat format, String text) {
        Rule rule = index == 0 ? Rule.NOT_START_CHARACTER : Rule.NOT_IDENTIFIER_CHARACTER;
        String larger = "\uD840" + text + "\uDC00";
        assertEquals(new Refused(rule, index), read(format, text));
        assertEquals(new Refused(rule, index + 1), read(format, larger, 1, 1 + text.length()));
        assertFalse(format.isValid(text));
        assertFalse(format.isValid(larger, 1, 1 + text.length()));
        assertEquals(Optional.empty(), format.tryReadIdentifier(text));
    }

    /**
     * Why a format gives no NOT_NORMALIZED, and does not ask. The characters are those a form changes, and the marks, whose
     * order it does: the ones that could leave a value out of its form.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void theValueOfAWellFormedTextIsInTheForm(Normalization form) {
        int[] characters = IntStream.rangeClosed(0, Character.MAX_CODE_POINT)
                .filter(cp -> cp < Character.MIN_SURROGATE || cp > Character.MAX_SURROGATE)
                .filter(cp -> Character.getType(cp) == Character.NON_SPACING_MARK
                        || !Normalization.NFKC_CASEFOLD.isNormalized(Character.toString(cp))
                        || !Normalization.NFD.isNormalized(Character.toString(cp)))
                .toArray();
        Random random = new Random(31);
        for (int t = 0; t < 100_000; t++) {
            int[] text = random.ints(1 + random.nextInt(6), 0, characters.length).map(i -> characters[i]).toArray();
            String value = form.apply(new String(text, 0, text.length));
            assertTrue(form.isNormalized(value), () -> Arrays.toString(text));
        }
    }

    /** Over each assigned code point, and over random texts of what composes, reorders, folds, vanishes and is refused. */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void everyWayInAgreesWithTheViolationOfTheNormalizedText(Normalization form) {
        IdentifierProfile profile = profile(form);
        IdentifierFormat format = IdentifierFormat.builder().profile(profile).maxLength(6).build();
        for (int cp = 0; cp <= Character.MAX_CODE_POINT; cp++) {
            if (Character.isDefined(cp) && Character.getType(cp) != Character.PRIVATE_USE) {
                agrees(format, "a" + Character.toString(cp));
            }
        }
        String alphabet = "abZ1-$e\u0301\u0316\u1100\u1161\u00E9\uFB01\uFDFA\u200C\u200D\u0628\u0915\u094D\u00AD\u0430"
                + "\uD835\uDC00\uD840\uDC00";
        Random random = new Random(30);
        for (int t = 0; t < 50_000; t++) {
            StringBuilder text = new StringBuilder();
            for (int length = random.nextInt(9); length > 0; length--) {
                text.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            agrees(format, text.toString());
        }
    }

    private static void agrees(IdentifierFormat format, String text) {
        Object expected;
        if (text.codePoints().anyMatch(cp -> cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE)) {
            int index = 0;
            while (Character.charCount(text.codePointAt(index)) == 2 || !Character.isSurrogate(text.charAt(index))) {
                index += Character.charCount(text.codePointAt(index));
            }
            expected = new Refused(index == 0 ? Rule.NOT_START_CHARACTER : Rule.NOT_IDENTIFIER_CHARACTER, index);
        } else {
            Normalization form = Formats.profile(format).normalization();
            String value = form.apply(text);
            Object answer = read(format, text);
            expected = value.codePointCount(0, value.length()) > Formats.maxLength(format) ? Constraint.MAX_LENGTH
                    : Formats.profile(format).violation(value).<Object>map(v -> value.equals(text)
                    ? new Refused(v.rule(), Math.max(v.index(), 0))
                    : new Refused(v.rule(), written(form, text, answer, Math.max(v.index(), 0)), value,
                            Math.max(v.index(), 0))).orElse(value);
        }
        boolean reads = expected instanceof String;
        Object bound = unbound(format, answered(() -> answering(format).readValue(text, AS_AN_OBJECT)));
        if (!expected.equals(read(format, text)) || !expected.equals(bound) || reads != format.isValid(text)
                || !format.tryReadIdentifier(text).equals(reads ? Optional.of(expected) : Optional.empty())) {
            assertEquals(expected, read(format, text), text.chars().boxed().toList().toString());
            assertEquals(expected, bound, text.chars().boxed().toList().toString());
            assertEquals(reads, format.isValid(text), text.chars().boxed().toList().toString());
            assertEquals(reads ? Optional.of(expected) : Optional.empty(), format.tryReadIdentifier(text));
        }
    }

    /** The index {@code answer} gives the text, where it comes back to the value's at {@code valueIndex}. */
    private static int written(Normalization form, String text, Object answer, int valueIndex) {
        if (!(answer instanceof Refused refused)) {
            return -1;
        }
        if (refused.rule != Rule.EMPTY) {
            assertEquals(List.of(), WrittenIndexTest.comesBack(form, text, 0, text.length(), refused.index, valueIndex),
                    () -> text.chars().boxed().toList().toString());
        }
        return refused.index;
    }

    /**
     * The format of no option set reads UAX #31's default identifier, the profile a builder of one starts as, in NFC, of
     * up to 256 code points.
     */
    @Test
    void theStandardFormatIsTheDefaultIdentifierInNfc() {
        IdentifierFormat standard = IdentifierFormat.STANDARD;
        assertEquals(Unicode.identifierProfile().build(), Formats.profile(standard));
        assertEquals(Normalization.NFC, Formats.profile(standard).normalization());
        assertEquals(List.of(0, 256), List.of(Formats.minLength(standard), Formats.maxLength(standard)));
        assertEquals("caf\u00E9", standard.readIdentifier("cafe\u0301"));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 1), read(standard, "a-b"));
        assertEquals(Unicode.identifierProfile().build(), standard.profile(), "the profile in force, by default");
        assertEquals(List.of(0L, 256L), List.of(standard.minLength(), standard.maxLength()));
    }

    /**
     * {@code readString} answers the text as it was given, and {@code readIdentifier} the identifier, the text in the
     * profile's form; both judge the same value, so a length is the identifier's whichever is answered.
     */
    @Test
    void theTextAsGivenIsJudgedAsTheIdentifierIs() {
        IdentifierFormat casefold = format(Normalization.NFKC_CASEFOLD);
        assertEquals("Stra\u00DFe", casefold.readString("Stra\u00DFe"));
        assertEquals("strasse", casefold.readIdentifier("Stra\u00DFe"));
        assertEquals("Content-Type", casefold.readString("{Content-Type}", 1, 13));
        IdentifierFormat one = IdentifierFormat.builder().profile(profile(Normalization.NFC)).maxLength(1).build();
        assertEquals("e\u0301", one.readString("e\u0301"));
        assertEquals("\u00E9", one.readIdentifier("e\u0301"));
        assertEquals(Constraint.MAX_LENGTH, read(one, "ee"));
        for (Normalization form : Normalization.values()) {
            String own = new String("Total".toCharArray());
            assertSame(own, format(form).readString(own));
            assertSame(own, format(form).tryReadString(own).orElseThrow());
        }
    }

    /** A write appends the text as given, or refuses it as a read does and appends nothing; it is handed the text. */
    @Test
    void aWriteAppendsTheTextAsGivenOrRefusesItAsTheReadDoes() {
        IdentifierFormat nfc = format(Normalization.NFC);
        List<IdentifierFormat> formats = new ArrayList<>();
        StringBuilder sink = new StringBuilder("x=");
        nfc.write(sink, "e\u0301");
        nfc.write(sink.append(','), "Total");
        assertEquals("x=e\u0301,Total", sink.toString());
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 2, "\u00E9!", 1),
                answered(() -> {
                    answering(nfc).write(sink, "e\u0301!");
                    return null;
                }));
        assertEquals("x=e\u0301,Total", sink.toString());
        List<Object> handed = new ArrayList<>();
        String refused = "a--b";
        IdentifierFormat handing = IdentifierFormat.builder().profile(Formats.profile(nfc)).writeRefusal(new WriteRefusal() {

            @Override
            public RuntimeException syntax(CharSequence text, IdentifierFormat by, Rule rule, int index,
                    Optional<String> value,
                                           int valueIndex) {
                handed.addAll(List.of(text, rule, index, value, valueIndex));
                formats.add(by);
                return new Answered(null);
            }

            @Override
            public RuntimeException length(IdentifierFormat by, Constraint constraint, long count, long bound) {
                handed.addAll(List.of(constraint, count, bound));
                formats.add(by);
                return new Answered(null);
            }

            @Override
            public RuntimeException limit(CharSequence text, IdentifierFormat by, Limit limit, long bound, int index) {
                handed.addAll(List.of(text, limit, bound, index));
                formats.add(by);
                return new Answered(null);
            }
        }).build();
        String long257 = "a".repeat(257);
        String run = "a" + "\u0301".repeat(31);
        for (String text : List.of(refused, long257, run)) {
            assertThrows(Answered.class, () -> handing.write(sink, text));
        }
        assertEquals(List.of(refused, Rule.MEDIAL_AFTER_MEDIAL, 2, Optional.empty(), -1, Constraint.MAX_LENGTH, 257L,
                256L, run, Limit.MARKS_IN_A_ROW, 30L, 1), handed);
        assertEquals(List.of(handing, handing, handing), formats, "a write's refusal is handed the format that refused");
        assertSame(refused, handed.get(0));
        assertThrows(NullPointerException.class, () -> nfc.write(null, "a"));
        assertThrows(NullPointerException.class, () -> nfc.write(sink, null));
    }

    /**
     * Under the two forms that lengthen no run of marks, the identifier of {@code a} and 30 of U+0344 is written, and
     * read back to itself.
     */
    @ParameterizedTest
    @EnumSource(names = {"NONE", "ASCII_CASEFOLD"})
    void anIdentifierOfAFormThatLengthensNoRunIsWritten(Normalization form) {
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(form)).build();
        String identifier = format.readIdentifier("a" + "\u0344".repeat(30));
        StringBuilder sink = new StringBuilder();
        format.write(sink, identifier);
        assertEquals(identifier, sink.toString());
        assertEquals(identifier, format.readIdentifier(sink));
    }

    /**
     * A form can make a run of marks longer than the text holds, so an identifier read can be a text the same format
     * refuses as a limit: {@code a} and 30 of U+0344 read, under NFC, to {@code ä} and 59 marks in a row, and the other
     * four forms that decompose U+0344 lengthen it too.
     */
    @ParameterizedTest
    @EnumSource(names = {"NFC", "NFD", "NFKC", "NFKD", "NFKC_CASEFOLD"})
    void anIdentifierReadCanBeATextTheFormatRefuses(Normalization form) {
        IdentifierFormat format = IdentifierFormat.builder().profile(profile(form)).maxLength(2_048).build();
        String text = "a" + "\u0344".repeat(30);
        String identifier = format.readIdentifier(text);
        assertEquals(form.apply(text), identifier);
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(format, identifier));
        StringBuilder sink = new StringBuilder();
        assertThrows(IdentifierLimitException.class, () -> format.write(sink, identifier));
        format.write(sink, text);
        assertEquals(text, sink.toString());
    }

    /**
     * Over random texts and several formats: a write of the text as given appends what {@code readString} gives back,
     * and reads to the same identifier; and an identifier read is read again to itself, but where its marks in a row
     * are more than a format reads.
     */
    @Test
    void aWriteIsReadBackAndAnIdentifierIsItsOwn() {
        String alphabet = "abZ1-$e\u0301\u0316\u0344\u1100\u1161\u00E9\uFB01\uFDFA\u200C\u200D\u0628\u0915\u094D\u00AD"
                + "\u0430\uFF76\uFF9E\uD835\uDC00\uD840\uDC00";
        List<IdentifierFormat> formats = new ArrayList<>();
        for (Normalization form : Normalization.values()) {
            formats.add(format(form));
            formats.add(IdentifierFormat.builder().profile(profile(form)).minLength(2).maxLength(5).build());
            formats.add(IdentifierFormat.builder().profile(Unicode.identifierProfile().continueAdd("-")
                    .normalization(form).build()).maxLength(2_048).build());
        }
        Random random = new Random(32);
        int written = 0;
        int ownMarks = 0;
        for (int t = 0; t < 20_000; t++) {
            StringBuilder text = new StringBuilder();
            for (int length = random.nextInt(12); length > 0; length--) {
                text.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            if (random.nextInt(8) == 0) {
                text.append("\u0344".repeat(10 + random.nextInt(25)));
            }
            String given = text.toString();
            for (IdentifierFormat format : formats) {
                Optional<String> identifier = format.tryReadIdentifier(given);
                StringBuilder sink = new StringBuilder();
                if (identifier.isEmpty()) {
                    assertThrows(IdentifierParserException.class, () -> format.write(sink, given));
                    assertEquals("", sink.toString());
                    continue;
                }
                written++;
                format.write(sink, given);
                assertEquals(given, format.readString(sink));
                assertEquals(identifier.get(), format.readIdentifier(sink));
                String value = identifier.get();
                Object again = thrown(format, () -> format.readIdentifier(value));
                if (!value.equals(again)) {
                    assertEquals(Limit.MARKS_IN_A_ROW, ((Limited) again).limit(), () -> given.chars().boxed().toList()
                            .toString());
                    ownMarks++;
                }
            }
        }
        assertTrue(written > 30_000, "texts written: " + written);
        assertTrue(ownMarks > 0, "no identifier was a text its format refuses");
    }

    /** A sequence that counts the characters read of it, and is never copied. */
    private static final class Counted implements CharSequence {

        private final String text;
        private int reads;

        private Counted(String text) {
            this.text = text;
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            reads++;
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            throw new AssertionError("subSequence(" + start + ", " + end + ")");
        }

        @Override
        public String toString() {
            throw new AssertionError("toString()");
        }
    }
}
