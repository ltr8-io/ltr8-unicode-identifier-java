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
 * {@link IdentifierParser}: what it reads, what it refuses and in what order, and that its ways in agree. Characters
 * beyond ASCII are escapes.
 */
class IdentifierParserTest {

    /** Letters of one to four bytes of UTF-8, each one code point. */
    private static final List<String> BY_BYTES = List.of("a", "\u05D0", "\u4E00", "\uD800\uDC00");

    /** The text whose marks the JDK sorts in time that grows with the square of their number. */
    private static final String MARKS = "a" + "\u0301\u0323".repeat(65_536);

    private static IdentifierProfile profile(Normalization form) {
        return Unicode.identifierProfile().startAdd("$").medial("-").normalization(form).build();
    }

    private static IdentifierParser<String> parser(Normalization form) {
        return IdentifierParser.builder(profile(form)).build();
    }

    private static IdentifierParser<String> lengths(int min, int max) {
        return IdentifierParser.builder(profile(Normalization.NONE)).minLength(min).maxLength(max).build();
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

    private static final IdentifierRefusal<Object> REFUSED = new IdentifierRefusal<>() {

        @Override
        public Object syntax(CharSequence text, int from, int to, Rule rule, int index, Optional<String> value,
                             int valueIndex) {
            return new Refused(rule, index, value, valueIndex);
        }

        @Override
        public Object constraint(CharSequence text, int from, int to, Constraint constraint, int bound) {
            return new Bounded(constraint, bound);
        }

        @Override
        public Object limit(CharSequence text, int from, int to, Limit limit, int bound, int index) {
            return new Limited(limit, bound, index);
        }
    };

    /** What a refusal of a text past a limit is given. */
    private record Limited(Limit limit, int bound, int index) {
    }

    /** What a refusal is given for a length: the constraint, and the figure the parser held the length to. */
    private record Bounded(Constraint constraint, int bound) {
    }

    /**
     * What a parse answers of a range: the value, a {@link Refused}, a {@link Constraint} or a {@link Limited}; and what
     * {@code parse}
     * throws, which carries the rule and the index the refusal is given and nothing else.
     */
    private static Object read(IdentifierParser<String> parser, CharSequence text, int from, int to) {
        Object answer = unbound(parser, Parsers.reading(parser, AS_AN_OBJECT, REFUSED).parse(text, from, to));
        Object thrown;
        try {
            thrown = parser.parse(text, from, to);
        } catch (IdentifierSyntaxException e) {
            thrown = new Refused(e.rule(), e.index());
        } catch (IdentifierConstraintException e) {
            assertEquals(e.constraint() == Constraint.MIN_LENGTH ? parser.minLength() : parser.maxLength(), e.bound());
            thrown = e.constraint();
        } catch (IdentifierLimitException e) {
            thrown = new Limited(e.limit(), e.bound(), e.index());
        }
        assertEquals(answer instanceof Refused r ? new Refused(r.rule, r.index) : answer, thrown);
        return answer;
    }

    /** {@code answer}, or the constraint of a {@link Bounded}, whose figure must be the parser's. */
    private static Object unbound(IdentifierParser<String> parser, Object answer) {
        if (answer instanceof Bounded(Constraint constraint, int bound)) {
            assertEquals(constraint == Constraint.MIN_LENGTH ? parser.minLength() : parser.maxLength(), bound);
            return constraint;
        }
        return answer;
    }

    private static Object read(IdentifierParser<String> parser, CharSequence text) {
        return read(parser, text, 0, text.length());
    }

    @Test
    void theValueIsTheTextInTheProfilesForm() {
        assertEquals("caf\u00E9", parser(Normalization.NFC).parse("cafe\u0301"));
        assertEquals("cafe\u0301", parser(Normalization.NFD).parse("caf\u00E9"));
        assertEquals("file", parser(Normalization.NFKC).parse("\uFB01le"));
        assertEquals("strasse", parser(Normalization.NFKC_CASEFOLD).parse("Stra\u00DFe"));
        assertEquals("content-type", parser(Normalization.ASCII_CASEFOLD).parse("Content-Type"));
        assertEquals("cafe\u0301", parser(Normalization.NONE).parse("cafe\u0301"));
    }

    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aStringInTheFormIsAnsweredItself(Normalization form) {
        for (String text : List.of("total", "a-b", "\u4E00\u4E8C")) {
            String own = new String(text.toCharArray());
            assertNotSame(text, own);
            assertSame(own, parser(form).parse(own));
            assertSame(own, parser(form).parse(own, 0, own.length()));
            assertSame(own, parser(form).tryParse(own).orElseThrow());
        }
    }

    @Test
    void aRefusalIsGivenTheValueOnlyWhereTheFormChangedTheText() {
        IdentifierParser<String> nfc = parser(Normalization.NFC);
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
        assertEquals(new Refused(Rule.EMPTY, 0, "", 0), read(parser(Normalization.NFKC_CASEFOLD), "\u00AD\u00AD"));
    }

    /** U+FDFA is three words and the spaces between them in NFKC, so the text holds no character refused at 4. */
    @Test
    void aCharacterOnlyTheFormHoldsIsRefusedAtTheCharacterItCameFrom() {
        Refused refused = (Refused) read(parser(Normalization.NFKC), "a\uFDFA!");
        assertEquals(List.of(Rule.NOT_IDENTIFIER_CHARACTER, 1, 4), List.of(refused.rule, refused.index, refused.valueIndex));
        String value = refused.value.orElseThrow();
        assertEquals(20, value.length());
        assertEquals(' ', value.charAt(4));
    }

    @Test
    void inARangeAnIndexIsIntoTheLargerText() {
        IdentifierParser<String> nfc = parser(Normalization.NFC);
        for (CharSequence text : List.of("{a--b: e\u0301!}", new StringBuilder("{a--b: e\u0301!}"))) {
            assertEquals(new Refused(Rule.MEDIAL_AFTER_MEDIAL, 3), read(nfc, text, 1, 5));
            assertEquals(new Refused(Rule.MEDIAL_AT_END, 2), read(nfc, text, 1, 3));
            assertEquals(new Refused(Rule.NOT_START_CHARACTER, 2), read(nfc, text, 2, 5));
            assertEquals(new Refused(Rule.EMPTY, 7), read(nfc, text, 7, 7));
            assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 9, "\u00E9!", 1), read(nfc, text, 7, 10));
            assertEquals(new Refused(Rule.EMPTY, 7, "", 0), read(parser(Normalization.NFKC_CASEFOLD), text.toString()
                    .replace("e\u0301", "\u00AD\u00AD"), 7, 9));
            assertEquals("\u00E9", read(nfc, text, 7, 9));
            assertEquals("e", read(nfc, text, 7, 8));
        }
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
        IdentifierParser<String> parser = parser(Normalization.NFC);
        String letters = "a".repeat(8_190);
        for (String lone : List.of("\uD840", "\uDC00", "\uDC00\uD840", "\uD840\uD840\uDC00")) {
            String text = letters + lone;
            int codePoints = 8_190 + text.codePointCount(8_190, text.length());
            Object expected = codePoints > 8_192 ? new Limited(Limit.INPUT_LENGTH, 8_192, text.offsetByCodePoints(0, 8_192))
                    : new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 8_190);
            assertEquals(expected, read(parser, text), lone.chars().boxed().toList().toString());
        }
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(parser, letters + "\uDC00\uD840a"));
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
        IdentifierParser<String> parser = lengths(0, 2_048);
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 8_191), read(parser, text, 0, 8_192));
        assertEquals(Constraint.MAX_LENGTH, read(parser, text, 0, 8_193));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_193), read(parser, text, 0, 8_194));
        assertEquals(Constraint.MAX_LENGTH, read(parser, text, 1, 8_194));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 8_192), read(parser, text, 8_192, 8_194));
        assertEquals("a\uD840\uDC00", read(lengths(2, 2), text, 8_190, 8_193));
    }

    /** The value is what is kept and compared, so it is what a length holds: two ligatures fold to five letters. */
    @Test
    void aLengthIsTheValuesAndNotTheTexts() {
        IdentifierParser<String> casefold = IdentifierParser.builder(profile(Normalization.NFKC_CASEFOLD)).maxLength(5)
                .build();
        assertEquals("ffifi", casefold.parse("\uFB03\uFB01"));
        assertEquals(Constraint.MAX_LENGTH, read(casefold, "\uFB03\uFB01\uFB01"));
        assertEquals(Constraint.MAX_LENGTH, read(casefold, "\uFDFA"));
        IdentifierParser<String> nfc = IdentifierParser.builder(profile(Normalization.NFC)).maxLength(1).build();
        assertEquals("\u00E9", nfc.parse("e\u0301"));
        assertEquals("\u00E9", nfc.parse("\u00E9"));
        IdentifierParser<String> fewest = IdentifierParser.builder(profile(Normalization.NFKC_CASEFOLD)).minLength(2)
                .build();
        assertEquals(Constraint.MIN_LENGTH, read(fewest, "a\u00AD\u00AD"));
        assertEquals(Constraint.MIN_LENGTH, read(fewest, "\u00AD\u00AD"));
        assertEquals("ab", read(fewest, "a\u00ADB"));
        assertTrue(fewest.isValid("a\u00ADB"));
        assertFalse(fewest.isValid("a\u00AD"));
        assertFalse(casefold.isValid("\uFDFA"));
    }

    @Test
    void theLengthsAParserIsMadeWithByDefaultAndAtMost() {
        IdentifierParser<String> plain = parser(Normalization.NONE);
        assertEquals(List.of(0, 256), List.of(plain.minLength(), plain.maxLength()));
        assertEquals(profile(Normalization.NONE), plain.profile());
        for (String letter : BY_BYTES) {
            for (IdentifierParser<String> parser : List.of(plain, lengths(0, 2_048))) {
                String longest = letter.repeat(parser.maxLength());
                assertEquals(longest, read(parser, longest));
                assertEquals(Constraint.MAX_LENGTH, read(parser, longest + letter));
            }
        }
    }

    @Test
    void lengthsThatMakeNoParserAreRefused() {
        int[][] refused = {{-1, 256}, {Integer.MIN_VALUE, 256}, {0, 0}, {0, -1}, {0, 2_049}, {0, Integer.MAX_VALUE}, {3, 2}};
        for (int[] each : refused) {
            assertThrows(IllegalArgumentException.class, () -> lengths(each[0], each[1]), each[0] + ", " + each[1]);
        }
        IdentifierParser.Builder<String> builder = IdentifierParser.builder(profile(Normalization.NFC)).minLength(257);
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
     * than it whatever its units hold, and the parser puts none of it in a form, whatever its options: it reads only as
     * far as the code point past the limit, to say where that is.
     */
    @Test
    void aLongTextIsPutInNoForm() {
        assertEquals(131_073, MARKS.length());
        for (Normalization form : Normalization.values()) {
            IdentifierParser<String> parser = IdentifierParser.builder(profile(form)).maxLength(2_048).build();
            assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(parser, MARKS));
            assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_193), read(parser, MARKS, 1, 16_386));
            assertEquals(Optional.empty(), parser.tryParse(MARKS));
            Counted text = new Counted(MARKS);
            assertEquals(false, parser.isValid(text));
            assertEquals(0, text.reads, form.toString());
            assertThrows(IdentifierLimitException.class, () -> parser.parse(text));
            assertEquals(8_192, text.reads, form.toString());
        }
    }

    /**
     * The limit is the text's as it is written, in code points, whatever the value would be, and is judged before
     * anything else: a pair counts one, and a lone surrogate past the limit is not reached.
     */
    @Test
    void theLimitIsOfTheTextAndNotTheValue() {
        IdentifierParser<String> casefold = parser(Normalization.NFKC_CASEFOLD);
        String hyphens = "a" + "\u00AD".repeat(8_191);
        assertEquals("a", casefold.parse(hyphens));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(casefold, hyphens + "\u00AD"));
        assertFalse(casefold.isValid(hyphens + "\u00AD"));
        String pairs = "\uD840\uDC00".repeat(8_192);
        assertEquals(Constraint.MAX_LENGTH, read(parser(Normalization.NFC), pairs));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 16_384), read(parser(Normalization.NFC), pairs + "a"));
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192),
                read(parser(Normalization.NFC), "1".repeat(8_192) + "\uD800"));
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
     * NFC. The parser puts none of it in a form, in any form, and copies none of it.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aTextWithMoreThanThirtyMarksInARowIsPutInNoForm(Normalization form) {
        IdentifierParser<String> parser = IdentifierParser.builder(profile(form)).maxLength(2_048).build();
        String text = descending(8_191);
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(parser, text));
        assertFalse(parser.isValid(text));
        assertThrows(IdentifierLimitException.class, () -> parser.parse(new Counted(text)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 0), read(parser, "\u0301".repeat(31)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 3), read(parser, "a\u0301".repeat(2) + "\u0301".repeat(30)));
    }

    /**
     * Thirty marks in a row read, in every form, and so does a run the form makes longer: U+1F82 and 30 U+0344 are 63
     * marks in a row in NFD.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void thirtyMarksInARowRead(Normalization form) {
        IdentifierParser<String> parser = IdentifierParser.builder(profile(form)).maxLength(2_048).build();
        String runs = descending(30).repeat(66);
        assertEquals(2_046, runs.length());
        assertEquals(form.apply(runs), read(parser, runs));
        assertTrue(parser.isValid(runs));
        assertEquals(form.apply("a" + "\u0301".repeat(30)), read(parser, "a" + "\u0301".repeat(30)));
        String lengthened = "\u1F82" + "\u0344".repeat(30);
        assertEquals(64, Normalization.NFD.apply(lengthened).length());
        assertEquals(form.apply(lengthened), read(parser, lengthened));
    }

    /**
     * A run is counted in the text as written, whatever the form: a default ignorable that is no mark joins the marks
     * either side of it, as {@code NFKC_CASEFOLD} removes it, and the half-width sound marks count, as NFKC makes them
     * marks.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aRunIsTheTextsAsWrittenWhateverTheForm(Normalization form) {
        IdentifierParser<String> parser = parser(form);
        String fifteen = "\u0301".repeat(15);
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(parser, "a" + fifteen + "\u00AD" + fifteen + "\u0301"));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(parser, "\uFF76" + "\uFF9E".repeat(31)));
        assertFalse(read(parser, "a" + fifteen + "b" + fifteen + "\u0301") instanceof Limited);
        assertFalse(read(parser, "\uFF76" + "\uFF9E".repeat(30)) instanceof Limited);
    }

    /**
     * Marks in a row come after the input ceiling and a lone surrogate, wherever each is in the text, and before the
     * value's length and the profile.
     */
    @Test
    void marksInARowAreJudgedAfterALoneSurrogateAndBeforeTheValue() {
        String run = "a" + "\u0301".repeat(31);
        IdentifierParser<String> parser = parser(Normalization.NFC);
        assertEquals(new Limited(Limit.INPUT_LENGTH, 8_192, 8_192), read(parser, run + "b".repeat(8_161)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(parser, run + "b".repeat(8_160)));
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 32), read(parser, run + "\uD800"));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(parser, "\uDC00" + run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(lengths(0, 2), run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(lengths(40, 50), run));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 1), read(parser, "1" + run.substring(1)));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 2), read(parser, "a!" + run.substring(1)));
        assertFalse(parser.isValid(run));
        assertFalse(lengths(0, 2).isValid(run));
    }

    /** The index is into the caller's text, and the marks outside the range are not read. */
    @Test
    void aRunsIndexIsIntoTheLargerText() {
        IdentifierParser<String> parser = parser(Normalization.NFC);
        String larger = "\u0301".repeat(20) + "{ a" + "\u0301".repeat(31) + " }";
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 23), read(parser, larger, 22, 54));
        assertEquals(new Limited(Limit.MARKS_IN_A_ROW, 30, 23), read(parser, new StringBuilder(larger), 22, 54));
        assertEquals(Unicode.nfc("a" + "\u0301".repeat(30)), read(parser, larger, 22, 53));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 10), read(parser, larger, 10, 20));
    }

    /** A text with a lone surrogate has no value, so no length of one: it is refused for it whatever its length. */
    @Test
    void aLoneSurrogateIsRefusedBeforeTheValuesLength() {
        assertEquals(new Refused(Rule.NOT_IDENTIFIER_CHARACTER, 3), read(lengths(0, 2), "abc\uD800"));
        assertEquals(new Refused(Rule.NOT_START_CHARACTER, 0), read(lengths(2, 5), "\uD800"));
        assertFalse(lengths(0, 2).isValid("abc\uD800"));
    }

    @Test
    void theFunctionsOfTheCallersMakeTheValueAndAnswerARefusal() {
        List<Object> given = new ArrayList<>();
        IdentifierValue<String> value = (text, from, to, name) -> {
            given.addAll(List.of(text, from, to, name));
            return "value";
        };
        IdentifierRefusal<String> refusal = new IdentifierRefusal<>() {

            @Override
            public String syntax(CharSequence text, int from, int to, Rule rule, int index, Optional<String> name,
                                 int nameIndex) {
                given.addAll(List.of(text, from, to, rule, index, name, nameIndex));
                return "syntax";
            }

            @Override
            public String constraint(CharSequence text, int from, int to, Constraint constraint, int bound) {
                given.addAll(List.of(text, from, to, constraint, bound));
                return "constraint";
            }

            @Override
            public String limit(CharSequence text, int from, int to, Limit limit, int bound, int index) {
                given.addAll(List.of(text, from, to, limit, bound, index));
                return "limit";
            }
        };
        IdentifierParser<String> parser = IdentifierParser.builder(profile(Normalization.NFC)).minLength(1).maxLength(4)
                .reading(value, refusal).build();
        StringBuilder text = new StringBuilder("-a--e\u0301!longer");
        List<Object> expected = List.of(text, 1, 4, Rule.MEDIAL_AFTER_MEDIAL, 3, Optional.empty(), -1,
                text, 4, 7, Rule.NOT_IDENTIFIER_CHARACTER, 6, Optional.of("\u00E9!"), 1,
                text, 3, 3, Constraint.MIN_LENGTH, 1, text, 7, 13, Constraint.MAX_LENGTH, 4,
                text, 1, 2, "a", text, 4, 6, "\u00E9");
        assertEquals("syntax", parser.parse(text, 1, 4));
        assertEquals("syntax", parser.parse(text, 4, 7));
        assertEquals("constraint", parser.parse(text, 3, 3));
        assertEquals("constraint", parser.parse(text, 7, 13));
        assertEquals("value", parser.parse(text, 1, 2));
        assertEquals("value", parser.parse(text, 4, 6));
        assertEquals(expected, given);
        given.clear();
        assertEquals("value", parser.parse("e\u0301"));
        assertEquals("syntax", parser.parse("1"));
        assertEquals(List.of("e\u0301", 0, 2, "\u00E9", "1", 0, 1, Rule.NOT_START_CHARACTER, 0, Optional.empty(), -1),
                given);
        given.clear();
        assertEquals(Optional.of("value"), parser.tryParse("e\u0301"));
        assertEquals(Optional.of("value"), parser.tryParse(text, 1, 2));
        assertEquals(List.of("e\u0301", 0, 2, "\u00E9", text, 1, 2, "a"), given);
        given.clear();
        for (String refused : List.of("1", "", "longer", "a".repeat(8_193))) {
            assertEquals(Optional.empty(), parser.tryParse(refused));
            assertFalse(parser.isValid(refused));
        }
        assertTrue(parser.isValid("e\u0301"));
        assertEquals(List.of(), given);
    }

    /**
     * {@code reading} makes another builder, at the type of its functions, of the options set so far; the builder it was
     * asked of is left as it was, and builds a parser of the value as it is.
     */
    @Test
    void readingLeavesTheBuilderAsItWas() {
        IdentifierParser.Builder<String> names = IdentifierParser.builder(profile(Normalization.NFC)).minLength(2);
        IdentifierParser.Builder<Integer> lengths = names.reading((text, from, to, value) -> value.length(),
                IdentifierRefusal.of((text, from, to, rule, index, value, valueIndex) -> -1,
                        (text, from, to, constraint, bound) -> -2, (text, from, to, limit, bound, index) -> -3));
        names.maxLength(3);
        IdentifierParser<Integer> counting = lengths.build();
        assertEquals(2, counting.minLength());
        assertEquals(256, counting.maxLength());
        assertEquals(4, counting.parse("abcd"));
        assertEquals(-2, counting.parse("a"));
        assertEquals(-1, counting.parse("1a"));
        assertEquals(Optional.of(2), counting.tryParse("e\u0301e\u0301", 0, 4));
        IdentifierParser<String> named = names.build();
        assertEquals(2, named.minLength());
        assertEquals(3, named.maxLength());
        assertEquals("abc", named.parse("abc"));
        assertThrows(IdentifierConstraintException.class, () -> named.parse("abcd"));
        assertThrows(NullPointerException.class, () -> names.reading(null, IdentifierRefusal.throwing()));
        assertThrows(NullPointerException.class, () -> names.reading((text, from, to, value) -> value, null));
    }

    /** A value function that answers null makes {@code tryParse} empty, as a refusal does. */
    @Test
    void aNullValueIsTriedAsEmpty() {
        IdentifierParser<String> nothing = IdentifierParser.builder(profile(Normalization.NFC))
                .reading((text, from, to, value) -> (String) null, IdentifierRefusal.throwing()).build();
        assertEquals(Optional.empty(), nothing.tryParse("a"));
        assertTrue(nothing.isValid("a"));
        assertThrows(IdentifierSyntaxException.class, () -> nothing.parse("1"));
    }

    /** A null is an answer, and an exception is the caller's: neither is taken for a refusal, or answered again. */
    @Test
    void whatAFunctionReturnsOrThrowsIsTheParses() {
        IdentifierParser<String> parser = parser(Normalization.NFC);
        IdentifierRefusal<Integer> unasked = IdentifierRefusal.of(
                (text, from, to, rule, index, value, valueIndex) -> fail("asked of " + text),
                (text, from, to, constraint, bound) -> fail("asked of " + text),
                (text, from, to, limit, bound, index) -> fail("asked of " + text));
        for (String text : List.of("a", "e\u0301")) {
            assertNull(Parsers.reading(parser, (t, from, to, value) -> null, unasked).parse(text));
            assertEquals(1, Parsers.reading(parser, (t, from, to, value) -> value.length(), unasked).parse(text));
            IllegalStateException thrown = new IllegalStateException("a name of the caller's own rule");
            IdentifierParser<Integer> throwing = Parsers.reading(parser, (t, from, to, value) -> {
                throw thrown;
            }, unasked);
            assertSame(thrown, assertThrows(IllegalStateException.class, () -> throwing.parse(text)));
            assertSame(thrown, assertThrows(IllegalStateException.class, () -> throwing.tryParse(text)));
        }
        IdentifierValue<Integer> unmade = (text, from, to, value) -> fail("made of " + text);
        for (String text : List.of("1", "e\u0301!", "\uD800")) {
            assertNull(Parsers.reading(parser, unmade, IdentifierRefusal.of(
                    (t, from, to, rule, index, value, valueIndex) -> null, (t, from, to, constraint, bound) -> fail(
                            "a length refused"), (t, from, to, limit, bound, index) -> fail("a limit passed"))).parse(text));
            IllegalStateException thrown = new IllegalStateException("a diagnostic of the caller's");
            IdentifierParser<Integer> throwing = Parsers.reading(parser, unmade, IdentifierRefusal.of(
                    (t, from, to, rule, index, value, valueIndex) -> {
                        throw thrown;
                    }, (t, from, to, constraint, bound) -> fail("a length refused"),
                    (t, from, to, limit, bound, index) -> fail("a limit passed")));
            assertSame(thrown, assertThrows(IllegalStateException.class, () -> throwing.parse(text)));
            assertEquals(Optional.empty(), throwing.tryParse(text));
        }
    }

    @Test
    void aRefusalOfThreeFunctionsAnswersEachKindByItsOwn() {
        IdentifierParser<String> reader = IdentifierParser.builder(profile(Normalization.NFC)).minLength(1).maxLength(3)
                .reading((text, from, to, value) -> value, IdentifierRefusal.of(
                        (text, from, to, rule, index, value, valueIndex) -> rule + " at " + index + " " + value + " "
                                + valueIndex,
                        (text, from, to, constraint, bound) -> constraint + " of [" + from + ", " + to + ")",
                        (text, from, to, limit, bound, index) -> limit + " " + bound + " at " + index)).build();
        assertEquals("NOT_START_CHARACTER at 0 Optional.empty -1", reader.parse("1"));
        assertEquals("NOT_IDENTIFIER_CHARACTER at 2 Optional[\u00E9!] 1", reader.parse("e\u0301!"));
        assertEquals("MIN_LENGTH of [0, 0)", reader.parse(""));
        assertEquals("MAX_LENGTH of [1, 5)", reader.parse("{long}", 1, 5));
        assertEquals("INPUT_LENGTH 8192 at 8193", reader.parse("{" + "a".repeat(8_193) + "}", 1, 8_194));
    }

    /**
     * The default bound and the limit refuse a long text, though the caller set neither, and a refusal answers it as any
     * other.
     */
    @Test
    void aRefusalOfThreeFunctionsNeverThrowsForALongText() {
        IdentifierRefusal<String> none = IdentifierRefusal.of((text, from, to, rule, index, value, valueIndex) -> null,
                (text, from, to, constraint, bound) -> null, (text, from, to, limit, bound, index) -> null);
        IdentifierParser<String> parser = parser(Normalization.NFC);
        for (String text : List.of("a".repeat(257), "a".repeat(100_000), "1".repeat(100_000))) {
            IdentifierParser<String> reader = Parsers.reading(parser, (t, from, to, value) -> value, none);
            assertNull(reader.parse(text));
            assertNull(reader.parse("{" + text + "}", 1, 1 + text.length()));
        }
    }

    @Test
    void aRefusalOfThreeFunctionsTakesNoNull() {
        IdentifierRefusal.SyntaxFunction<String> syntax = (text, from, to, rule, index, value, valueIndex) -> null;
        IdentifierRefusal.ConstraintFunction<String> constraint = (text, from, to, broken, bound) -> null;
        IdentifierRefusal.LimitFunction<String> limit = (text, from, to, passed, bound, index) -> null;
        assertThrows(NullPointerException.class, () -> IdentifierRefusal.of(null, constraint, limit));
        assertThrows(NullPointerException.class, () -> IdentifierRefusal.of(syntax, null, limit));
        assertThrows(NullPointerException.class, () -> IdentifierRefusal.of(syntax, constraint, null));
    }

    @Test
    void theThrowingRefusalThrowsWhatParseThrows() {
        IdentifierParser<String> reader = Parsers.reading(lengths(1, 3), (text, from, to, value) -> value,
                IdentifierRefusal.throwing());
        for (String text : List.of("1", "a b", "", "long", "a".repeat(8_193))) {
            RuntimeException own = assertThrows(RuntimeException.class, () -> lengths(1, 3).parse(text));
            RuntimeException bound = assertThrows(own.getClass(), () -> reader.parse(text));
            assertEquals(own.getMessage(), bound.getMessage());
        }
    }

    /** What is given to a refusal is what words it, so a caller's message and the exception's say the same. */
    @ParameterizedTest
    @EnumSource(names = {"NFC", "NFKC_CASEFOLD"})
    void aRefusalsDetailIsTheWordsOfTheException(Normalization form) {
        IdentifierParser<String> parser = parser(form);
        IdentifierParser<String> words = Parsers.reading(parser, (text, from, to, value) -> "reads", IdentifierRefusal.of(
                (text, from, to, rule, index, value, valueIndex) -> IdentifierRefusal.detail(rule, index),
                (text, from, to, constraint, bound) -> fail("a length refused"),
                (text, from, to, limit, bound, index) -> fail("a limit passed")));
        for (String text : List.of("", "\u00AD", "1", "a--", "a b", "a-", "ad\u200Cmin!", "\u00C9!", "e\u0301!", "a\uD800",
                "\uD835\uDFCEa", "a\uDBFF\uDFFF")) {
            IdentifierSyntaxException whole = assertThrows(IdentifierSyntaxException.class, () -> parser.parse(text));
            assertEquals(whole.detail(), words.parse(text));
            String larger = "{" + text + "}";
            int to = 1 + text.length();
            IdentifierSyntaxException ranged = assertThrows(IdentifierSyntaxException.class,
                    () -> parser.parse(larger, 1, to));
            assertEquals(ranged.detail(), words.parse(larger, 1, to));
            for (IdentifierSyntaxException e : List.of(whole, ranged)) {
                assertEquals("the text " + e.detail(), e.getMessage());
            }
        }
        assertEquals("reads", words.parse("a"));
    }

    /** The words may change. That they say where the character is, and the unit of a length, may not. */
    @Test
    void aMessageSaysWhereTheCharacterIs() {
        IdentifierParser<String> nfc = parser(Normalization.NFC);
        assertEquals("the text has a character at index 3 that follows another medial character",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.parse("{a--}", 1, 4)).getMessage());
        assertEquals("the text has a character at index 2 that cannot appear in an identifier",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.parse("e\u0301!")).getMessage());
        assertEquals("the text is empty, or empty once normalized, and an identifier may not be",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.parse("")).getMessage());
        assertEquals("is empty, or empty once normalized, and an identifier may not be",
                assertThrows(IdentifierSyntaxException.class,
                        () -> parser(Normalization.NFKC_CASEFOLD).parse("\u00AD")).detail());
        assertEquals("has a character at index 1 that cannot appear in an identifier",
                assertThrows(IdentifierSyntaxException.class, () -> nfc.parse("a\uDBFF\uDFFF")).detail());
        for (int length : new int[] {1, 5}) {
            String message = assertThrows(IdentifierConstraintException.class, () -> lengths(2, 4).parse("a".repeat(length)))
                    .getMessage();
            assertTrue(message.endsWith(length == 1 ? "shorter than the parser's minLength, 2 code points"
                    : "longer than the parser's maxLength, 4 code points"), message);
        }
    }

    /** A length's figure is the option's: the parser's {@code minLength} or {@code maxLength}, set or by default. */
    @Test
    void aConstraintsBoundIsTheParsersFigure() {
        assertEquals(2, assertThrows(IdentifierConstraintException.class, () -> lengths(2, 4).parse("a")).bound());
        assertEquals(4, assertThrows(IdentifierConstraintException.class, () -> lengths(2, 4).parse("abcde")).bound());
        assertEquals(256, assertThrows(IdentifierConstraintException.class,
                () -> parser(Normalization.NFC).parse("a".repeat(257))).bound());
    }

    /**
     * Every refusal a parse throws is of the sealed base, and a switch over it needs no {@code default}: this one does
     * not compile if a kind is added.
     */
    @Test
    void everyRefusalIsOneOfTheKindsTheBasePermits() {
        IdentifierParser<String> parser = lengths(1, 3);
        List<String> kinds = new ArrayList<>();
        for (String text : List.of("1", "long", "a".repeat(8_193), "a" + "\u0301".repeat(31))) {
            IdentifierParserException refused = assertThrows(IdentifierParserException.class, () -> parser.parse(text));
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
     * U+20000, which is its own. A profile that adds a surrogate admits one, and a parser of it does not.
     */
    @ParameterizedTest
    @EnumSource(Normalization.class)
    void aLoneSurrogateIsRefusedBeforeAnythingElseOfTheText(Normalization form) {
        IdentifierProfile adding = Unicode.identifierProfile().startAdd("\uD835\uD840").continueAdd("\uDC00")
                .normalization(form).build();
        assertEquals(Optional.empty(), adding.violation("\uD835"));
        for (IdentifierParser<String> parser : List.of(parser(form), IdentifierParser.builder(adding).build())) {
            refusedAt(0, parser, "\uD835");
            refusedAt(0, parser, "\uD835\u200C\uDC00");
            refusedAt(0, parser, "\uD840\u200C\uDC00");
            refusedAt(0, parser, "\uDC00\uD835");
            refusedAt(0, parser, "\uD835A");
            refusedAt(1, parser, "b\uD835\u00AD\uDC00");
            refusedAt(1, parser, "1\uD835");
            refusedAt(1, parser, "A\uDC00");
            refusedAt(3, parser, "e\u0301!\uD840");
            refusedAt(2, parser, "\uD840\uDC00\uDC00");
            refusedAt(1, parser, "\uFDFA\uD840\uD840\uDC00");
        }
    }

    private static void refusedAt(int index, IdentifierParser<String> parser, String text) {
        Rule rule = index == 0 ? Rule.NOT_START_CHARACTER : Rule.NOT_IDENTIFIER_CHARACTER;
        String larger = "\uD840" + text + "\uDC00";
        assertEquals(new Refused(rule, index), read(parser, text));
        assertEquals(new Refused(rule, index + 1), read(parser, larger, 1, 1 + text.length()));
        assertFalse(parser.isValid(text));
        assertFalse(parser.isValid(larger, 1, 1 + text.length()));
        assertEquals(Optional.empty(), parser.tryParse(text));
    }

    /**
     * Why a parser gives no NOT_NORMALIZED, and does not ask. The characters are those a form changes, and the marks, whose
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
        IdentifierParser<String> parser = IdentifierParser.builder(profile).maxLength(6).build();
        for (int cp = 0; cp <= Character.MAX_CODE_POINT; cp++) {
            if (Character.isDefined(cp) && Character.getType(cp) != Character.PRIVATE_USE) {
                agrees(parser, "a" + Character.toString(cp));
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
            agrees(parser, text.toString());
        }
    }

    private static void agrees(IdentifierParser<String> parser, String text) {
        Object expected;
        if (text.codePoints().anyMatch(cp -> cp >= Character.MIN_SURROGATE && cp <= Character.MAX_SURROGATE)) {
            int index = 0;
            while (Character.charCount(text.codePointAt(index)) == 2 || !Character.isSurrogate(text.charAt(index))) {
                index += Character.charCount(text.codePointAt(index));
            }
            expected = new Refused(index == 0 ? Rule.NOT_START_CHARACTER : Rule.NOT_IDENTIFIER_CHARACTER, index);
        } else {
            Normalization form = parser.profile().normalization();
            String value = form.apply(text);
            Object answer = read(parser, text);
            expected = value.codePointCount(0, value.length()) > parser.maxLength() ? Constraint.MAX_LENGTH
                    : parser.profile().violation(value).<Object>map(v -> value.equals(text)
                    ? new Refused(v.rule(), Math.max(v.index(), 0))
                    : new Refused(v.rule(), written(form, text, answer, Math.max(v.index(), 0)), value,
                            Math.max(v.index(), 0))).orElse(value);
        }
        boolean reads = expected instanceof String;
        Object bound = unbound(parser, Parsers.reading(parser, AS_AN_OBJECT, REFUSED).parse(text));
        if (!expected.equals(read(parser, text)) || !expected.equals(bound) || reads != parser.isValid(text)
                || !parser.tryParse(text).equals(reads ? Optional.of(expected) : Optional.empty())) {
            assertEquals(expected, read(parser, text), text.chars().boxed().toList().toString());
            assertEquals(expected, bound, text.chars().boxed().toList().toString());
            assertEquals(reads, parser.isValid(text), text.chars().boxed().toList().toString());
            assertEquals(reads ? Optional.of(expected) : Optional.empty(), parser.tryParse(text));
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
