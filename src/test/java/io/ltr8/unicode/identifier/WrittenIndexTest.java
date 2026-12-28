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
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.Violation.Rule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Where the form changed a text, a refusal's index is into the text the caller wrote: the start of the character whose
 * form holds the one refused, in each form. The value and the index into it are given beside it.
 */
class WrittenIndexTest {

    /** A text refused in {@code form}, and what the refusal is given of the whole text. */
    private record Refused(Normalization form, String text, Rule rule, int index, String value, int valueIndex) {
    }

    private static final List<Refused> REFUSED = List.of(
            // A decomposed sequence composes, and a run that composes is refused at its start.
            new Refused(Normalization.NFC, "e\u0301!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "\u00E9!", 1),
            new Refused(Normalization.NFC, "a=\u0338", Rule.NOT_IDENTIFIER_CHARACTER, 1, "a\u2260", 1),
            new Refused(Normalization.NFC, "\uD840\uDC00e\u0301!", Rule.NOT_IDENTIFIER_CHARACTER, 4,
                    "\uD840\uDC00\u00E9!", 3),
            // The form of the prefix to U+0304 is longer than the form of the run, U+1E38.
            new Refused(Normalization.NFC, "L\u0304\u0323!", Rule.NOT_IDENTIFIER_CHARACTER, 3, "\u1E38!", 1),
            new Refused(Normalization.NFD, "\u00E9!", Rule.NOT_IDENTIFIER_CHARACTER, 1, "e\u0301!", 2),
            new Refused(Normalization.NFD, "a\u2260", Rule.NOT_IDENTIFIER_CHARACTER, 1, "a=\u0338", 1),
            new Refused(Normalization.NFD, "\uD840\uDC00\u00E9!", Rule.NOT_IDENTIFIER_CHARACTER, 3,
                    "\uD840\uDC00e\u0301!", 4),
            // U+FDFA is 18 code points in a compatibility form, the fourth of them a space.
            new Refused(Normalization.NFKC, "a\uFDFA!", Rule.NOT_IDENTIFIER_CHARACTER, 1,
                    "a" + Normalization.NFKC.apply("\uFDFA") + "!", 4),
            new Refused(Normalization.NFKC, "\uFB01!", Rule.NOT_IDENTIFIER_CHARACTER, 1, "fi!", 2),
            new Refused(Normalization.NFKC, "\uD835\uDC00!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "A!", 1),
            new Refused(Normalization.NFKD, "a\uFDFA!", Rule.NOT_IDENTIFIER_CHARACTER, 1,
                    "a" + Normalization.NFKD.apply("\uFDFA") + "!", 4),
            new Refused(Normalization.NFKD, "\u00E9!", Rule.NOT_IDENTIFIER_CHARACTER, 1, "e\u0301!", 2),
            new Refused(Normalization.NFKD, "\uD835\uDC00!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "A!", 1),
            // A default-ignorable the form deletes is passed over, to the character after it.
            new Refused(Normalization.NFKC_CASEFOLD, "a\u00AD!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "a!", 1),
            new Refused(Normalization.NFKC_CASEFOLD, "a\u00AD\u00AD!", Rule.NOT_IDENTIFIER_CHARACTER, 3, "a!", 1),
            new Refused(Normalization.NFKC_CASEFOLD, "\u0130!", Rule.NOT_IDENTIFIER_CHARACTER, 1, "i\u0307!", 2),
            new Refused(Normalization.NFKC_CASEFOLD, "\u00DF!", Rule.NOT_IDENTIFIER_CHARACTER, 1, "ss!", 2),
            new Refused(Normalization.NFKC_CASEFOLD, "\uD835\uDC00!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "a!", 1),
            new Refused(Normalization.NFKC_CASEFOLD, "\uFDFA", Rule.NOT_IDENTIFIER_CHARACTER, 0,
                    Normalization.NFKC_CASEFOLD.apply("\uFDFA"), 3),
            new Refused(Normalization.NFKC_CASEFOLD, "1\u00AD", Rule.NOT_START_CHARACTER, 0, "1", 0),
            new Refused(Normalization.ASCII_CASEFOLD, "AB!", Rule.NOT_IDENTIFIER_CHARACTER, 2, "ab!", 2),
            new Refused(Normalization.ASCII_CASEFOLD, "A\uD835\uDC00!", Rule.NOT_IDENTIFIER_CHARACTER, 3,
                    "a\uD835\uDC00!", 3),
            // A text the form empties has no character refused, and is refused at its start.
            new Refused(Normalization.NFKC_CASEFOLD, "\u00AD\u00AD", Rule.EMPTY, 0, "", 0));

    @Test
    void aRefusalInTheFormIsAtTheCharacterWrittenThatItCameFrom() {
        Set<Normalization> forms = EnumSet.noneOf(Normalization.class);
        for (Refused refused : REFUSED) {
            IdentifierFormat format = IdentifierFormat.builder().profile(Unicode.identifierProfile()
                    .normalization(refused.form).build()).build();
            String text = refused.text;
            String larger = "{" + text + "}";
            int to = 1 + text.length();
            assertEquals(refused, given(format, text, 0, text.length()));
            assertEquals(refused.index + 1, given(format, larger, 1, to).index, text);
            assertEquals(refused.index, assertThrows(IdentifierSyntaxException.class,
                    () -> format.readIdentifier(text)).index());
            assertEquals(refused.index + 1, assertThrows(IdentifierSyntaxException.class,
                    () -> format.readIdentifier(larger, 1, to)).index());
            if (refused.rule != Rule.EMPTY) {
                assertEquals(List.of(), comesBack(refused.form, text, 0, text.length(), refused.index, refused.valueIndex));
                assertEquals(List.of(), comesBack(refused.form, larger, 1, to, refused.index + 1, refused.valueIndex));
            }
            forms.add(refused.form);
        }
        assertEquals(EnumSet.complementOf(EnumSet.of(Normalization.NONE)), forms);
    }

    /**
     * The longest value a format reads, refused at its last character, which a scan of every prefix normalizes 2,048
     * times. Every form changes the text: each composes {@code A} and U+030A, decomposes U+00C5 or folds {@code A}; the
     * forms that decompose are given U+00C5 alone, which each makes two.
     */
    @ParameterizedTest
    @EnumSource(names = "NONE", mode = EnumSource.Mode.EXCLUDE)
    void theLongestValueIsRefusedAtItsLastCharacter(Normalization form) {
        IdentifierFormat format = IdentifierFormat.builder().profile(Unicode.identifierProfile().normalization(form).build())
                .maxLength(2_048).build();
        String text = form == Normalization.NFD || form == Normalization.NFKD ? "\u00C5".repeat(1_023) + "a!"
                : "A\u030A\u00C5".repeat(682) + "a!";
        Refused refused = given(format, text, 0, text.length());
        assertEquals(text.length() - 1, refused.index);
        assertEquals(refused.value.length() - 1, refused.valueIndex);
    }

    /**
     * A run the form reorders or composes as one is answered by its start, the longest a format puts in a form, of 30
     * marks, included. U+0338 is reordered before every U+0301 and composes {@code =} into U+2260; and a profile that
     * excludes U+0301 refuses the first of them once U+0323, of a lower class, is reordered before them all.
     */
    @Test
    void aLongRunTheFormMakesAsOneIsAnsweredByItsStart() {
        IdentifierFormat nfc = IdentifierFormat.builder().profile(Unicode.identifierProfile().build()).maxLength(2_048)
                .build();
        String composed = "a=" + "\u0301".repeat(29) + "\u0338";
        assertEquals(new Refused(Normalization.NFC, composed, Rule.NOT_IDENTIFIER_CHARACTER, 1,
                "a\u2260" + "\u0301".repeat(29), 1), given(nfc, composed, 0, composed.length()));
        IdentifierFormat noAcute = IdentifierFormat.builder().profile(Unicode.identifierProfile().exclude("\u0301").build())
                .maxLength(2_048).build();
        String reordered = "q" + "\u0301".repeat(15) + "\u0323".repeat(15);
        assertEquals(new Refused(Normalization.NFC, reordered, Rule.NOT_IDENTIFIER_CHARACTER, 1,
                "q" + "\u0323".repeat(15) + "\u0301".repeat(15), 16),
                given(noAcute, reordered, 0, reordered.length()));
    }

    /**
     * The form of a longer prefix can be shorter, so the length of a prefix's form is no key to bisect on alone: in NFC,
     * U+0323 is reordered before U+0304, {@code L} composes with each in turn, and three characters are U+1E38.
     */
    @Test
    void theFormOfALongerPrefixCanBeShorter() {
        assertEquals("L\u0304", Normalization.NFC.apply("L\u0304"));
        assertEquals("\u1E38", Normalization.NFC.apply("L\u0304\u0323"));
    }

    /** What the bisection of {@link WrittenIndex} assumes of the forms, over random texts in every form. */
    @Test
    void theFormsOfPrefixesAreWhatTheBisectionAssumes() {
        Random random = new Random(RANDOM_SEED);
        int prefixes = 0;
        int mostShrunk = 0;
        for (int round = 0; round < 300; round++) {
            String text = randomText(random);
            for (Normalization form : Normalization.values()) {
                String value = form.apply(text);
                List<Integer> at = new ArrayList<>(List.of(0));
                for (int i = 0; i < text.length(); i += Character.charCount(text.codePointAt(i))) {
                    at.add(i + Character.charCount(text.codePointAt(i)));
                }
                String[] prefix = new String[at.size()];
                for (int k = 0; k < prefix.length; k++) {
                    prefix[k] = form.apply(text.substring(0, at.get(k)));
                }
                String lastValues = "";
                for (int k = 0; k < prefix.length; k++) {
                    assertTrue(prefix[k].startsWith(lastValues), () -> form + " " + text.codePoints().boxed().toList());
                    if (value.startsWith(prefix[k])) {
                        lastValues = prefix[k];
                    }
                }
                int shortestLater = Integer.MAX_VALUE;
                for (int k = prefix.length - 1; k >= 0; k--) {
                    mostShrunk = Math.max(mostShrunk, prefix[k].length() - shortestLater);
                    if (value.startsWith(prefix[k])) {
                        shortestLater = Math.min(shortestLater, prefix[k].length());
                    }
                }
                prefixes += prefix.length;
            }
        }
        assertTrue(mostShrunk <= WrittenIndex.SHRINK, "a prefix's form shrinks by " + mostShrunk);
        assertTrue(prefixes > 150_000, prefixes + " prefixes");
    }

    /**
     * Random texts, in every form and three profiles, each read in place and as a range of a larger text, either read or
     * are refused where the scan of every prefix refuses them, at a character the value comes back to.
     */
    @Test
    void aRandomTextIsRefusedWhereTheScanOfEveryPrefixRefusesIt() {
        List<IdentifierProfile.Builder> profiles = List.of(Unicode.identifierProfile(),
                Unicode.identifierProfile().exclude("\u0301\u0338"),
                Unicode.identifierProfile().startBase(IdentifierProfile.Base.ASCII)
                        .continueBase(IdentifierProfile.Base.ASCII));
        Random random = new Random(RANDOM_SEED);
        int refused = 0;
        int changed = 0;
        int read = 0;
        int late = 0;
        for (int round = 0; round < 1_000; round++) {
            String text = randomText(random);
            for (Normalization form : Normalization.values()) {
                for (IdentifierProfile.Builder profile : profiles) {
                    IdentifierFormat format = IdentifierFormat.builder().profile(profile.normalization(form).build())
                            .maxLength(2_048).build();
                    String value = form.apply(text);
                    Optional<Refused> whole = refusal(format, text, 0, text.length());
                    if (whole.isEmpty()) {
                        read++;
                        continue;
                    }
                    Refused answer = whole.get();
                    String larger = "{" + text + "}";
                    assertEquals(whole.map(r -> r.index + 1), refusal(format, larger, 1, 1 + text.length())
                            .map(Refused::index), () -> form + " " + text.codePoints().boxed().toList());
                    refused++;
                    if (answer.rule == Rule.EMPTY) {
                        assertEquals(0, answer.index);
                        continue;
                    }
                    if (!value.equals(text)) {
                        changed++;
                    }
                    if (answer.index >= 50) {
                        late++;
                    }
                    int valueIndex = value.equals(text) ? answer.index : answer.valueIndex;
                    assertEquals(scanOfEveryPrefix(form, text, 0, text.length(), value, valueIndex), answer.index,
                            () -> form + " " + text.codePoints().boxed().toList());
                    assertEquals(List.of(), comesBack(form, text, 0, text.length(), answer.index, valueIndex),
                            () -> form + " " + text.codePoints().boxed().toList());
                }
            }
        }
        assertTrue(read > 500 && refused > 15_000 && changed > 10_000 && late > 1_000, read + " read, " + refused
                + " refused, " + changed + " of them changed by the form and " + late + " at index 50 or later");
    }

    private static final long RANDOM_SEED = 0x1D_E471F1E5L;

    /**
     * Characters the forms move, compose, expand, fold or delete, and that the profiles refuse: combining marks of
     * several classes, Hangul jamo, compatibility characters, default ignorables, characters that fold, supplementary
     * characters, and letters that the marks compose with.
     */
    private static final int[] POOL = {
            0x0300, 0x0301, 0x0302, 0x0304, 0x0306, 0x0307, 0x0308, 0x030A, 0x0313, 0x0323, 0x0327, 0x0328, 0x0338,
            0x0342, 0x0345, 0x05B0, 0x0F71, 0x0F72, 0x0F80, 0x0B3E, 0x0B47, 0x0CC6, 0x0CD5, 0x1100, 0x1161, 0x11A8,
            0xAC00, 0x1112, 0x1175, 0xFDFA, 0x3316, 0xFB01, 0x2460, 0xFF21, 0x00BD, 0x2126, 0x212B, 0x1E9B, 0x00AD,
            0x200B, 0x200C, 0x200D, 0x034F, 0xFE0F, 0x2060, 0x03A3, 0x03C3, 0x03C2, 0x00DF, 0x0130, 0x1E9E, 0x212A,
            0x01C4, 0x1D400, 0x20000, 0x11099, 0x110BA, 0x1F600, 0x10400, 0x1D15E, 'A', 'Z', 'a', 'e', 'L', 'l', 'R',
            'r', 'q', 'o', 'u', 0x03B1, 0x03C9, 0x03B9, 0x00C5, 0x00E9};

    /** Characters each profile refuses wherever they stand. */
    private static final int[] REFUSED_ANYWHERE = {'!', ' ', '-', '$', '=', 0x2260, 0x00A0};

    /** Of {@link #POOL}, characters that an identifier in NFC may hold after its first, so that a refusal comes late. */
    private static final int[] ADMITTED = {
            0x0300, 0x0301, 0x0302, 0x0304, 0x0306, 0x0307, 0x0308, 0x030A, 0x0313, 0x0323, 0x0327, 0x0328, 0x0338,
            0x0342, 0x0345, 0x05B0, 0x0F71, 0x0F72, 0x0F80, 0x0B3E, 0x0B47, 0x0CC6, 0x0CD5, 0x1100, 0x1161, 0x11A8,
            0xAC00, 0x1112, 0x1175, 0x03A3, 0x03C3, 0x03C2, 0x00DF, 0x0130, 0x1E9E, 0x212A, 0x01C4, 0x1D400, 0x20000,
            0x11099, 0x110BA, 0x10400, 'A', 'Z', 'a', 'e', 'L', 'l', 'R', 'r', 'q', 'o', 'u', 0x03B1, 0x03C9, 0x03B9,
            0x00C5, 0x00E9};

    /**
     * A text of up to 300 code points: half of them from {@link #POOL}, with digits and refused characters among a few,
     * and half a letter and characters from {@link #ADMITTED}, with one refused character in its last quarter.
     */
    private static String randomText(Random random) {
        int length = 1 + random.nextInt(random.nextBoolean() ? 20 : 300);
        StringBuilder text = new StringBuilder();
        if (random.nextBoolean()) {
            for (int i = 0; i < length; i++) {
                int dice = random.nextInt(40);
                text.appendCodePoint(dice == 0 ? REFUSED_ANYWHERE[random.nextInt(REFUSED_ANYWHERE.length)]
                        : dice == 1 ? '0' + random.nextInt(10) : POOL[random.nextInt(POOL.length)]);
            }
            return text.toString();
        }
        int refused = length - 1 - random.nextInt(length / 4 + 1);
        text.append('a');
        for (int i = 1; i < length; i++) {
            text.appendCodePoint(i == refused ? REFUSED_ANYWHERE[random.nextInt(REFUSED_ANYWHERE.length)]
                    : ADMITTED[random.nextInt(ADMITTED.length)]);
        }
        return text.toString();
    }

    /**
     * The index the bisection of {@link WrittenIndex} must answer: the last boundary whose prefix's form is the value's
     * and no longer than {@code valueIndex}, scanned prefix by prefix up to the first whose form is the value's and
     * longer.
     */
    private static int scanOfEveryPrefix(Normalization form, String text, int from, int to, String value,
                                         int valueIndex) {
        int start = from;
        for (int i = from; i < to; ) {
            i += Character.charCount(text.codePointAt(i));
            String prefix = form.apply(text.substring(from, i));
            if (value.startsWith(prefix)) {
                if (prefix.length() > valueIndex) {
                    return start;
                }
                start = i;
            }
        }
        return start;
    }

    /** What the refusal of {@code text[from, to)} is given, with the value where the form left the text alone. */
    private static Optional<Refused> refusal(IdentifierFormat format, String text, int from, int to) {
        try {
            giving(format, text, from, to, false).readValue(text, from, to, (t, start, end, value) -> value);
            return Optional.empty();
        } catch (Carried carried) {
            return Optional.of(carried.refused);
        }
    }

    /** What the refusal is given, or a failure where the text reads. */
    private static Refused given(IdentifierFormat format, String text, int from, int to) {
        try {
            giving(format, text, from, to, true).readValue(text, from, to, (t, start, end, value) -> {
                throw new AssertionError(text + " reads");
            });
            throw new AssertionError(text + " reads");
        } catch (Carried carried) {
            return carried.refused;
        }
    }

    /** A format of {@code format}'s options whose refusal carries out what it is given, and fails a length or a limit. */
    private static IdentifierFormat giving(IdentifierFormat format, String text, int from, int to, boolean valued) {
        Normalization form = Formats.profile(format).normalization();
        String range = text.substring(from, to);
        return Formats.like(format).readRefusal(new ReadRefusal() {

                    @Override
                    public RuntimeException syntax(CharSequence t, int start, int end, IdentifierFormat by, Rule rule,
                            int index,
                                                   Optional<String> value, int valueIndex) {
                        return new Carried(new Refused(form, range, rule, index,
                                valued ? value.orElseThrow() : value.orElse(""), valueIndex));
                    }

                    @Override
                    public RuntimeException length(CharSequence t, int start, int end, IdentifierFormat by,
                            Constraint constraint, long count, long bound) {
                        throw new AssertionError(text + " refused for " + constraint);
                    }

                    @Override
                    public RuntimeException limit(CharSequence t, int start, int end, IdentifierFormat by, Limit limit,
                            long bound,
                                                  int index) {
                        throw new AssertionError(text + " refused for " + limit);
                    }
                }).build();
    }

    /** What a refusal carries out of a read, with no stack trace. */
    private static final class Carried extends RuntimeException {

        private final Refused refused;

        private Carried(Refused refused) {
            super(null, null, false, false);
            this.refused = refused;
        }
    }

    /**
     * What is wrong with {@code index} as the index into {@code text[from, to)} of the character written that {@code form}
     * makes the value's at {@code valueIndex}: it starts a character, the form of the text before it is the value's up to
     * no further than {@code valueIndex}, and the form of the text to the end of the run it starts, which is the character
     * unless the form composes or reorders it with what follows, is the value's past {@code valueIndex}.
     */
    static List<String> comesBack(Normalization form, CharSequence text, int from, int to, int index, int valueIndex) {
        return comesBack(form::apply, text, from, to, index, valueIndex);
    }

    /**
     * As {@link #comesBack(Normalization, CharSequence, int, int, int, int)}, of {@code form} as a function: the walk
     * from {@code index} ends at {@code to} whatever {@code form} answers, and says so where the form of the whole
     * range is no value it began with.
     */
    static List<String> comesBack(UnaryOperator<String> form, CharSequence text, int from, int to, int index,
                                  int valueIndex) {
        String value = form.apply(text.subSequence(from, to).toString());
        if (index < from || index >= to || index > from && Character.isLowSurrogate(text.charAt(index))
                && Character.isHighSurrogate(text.charAt(index - 1))) {
            return List.of(index + " starts no character of [" + from + ", " + to + ")");
        }
        List<String> wrong = new ArrayList<>();
        String before = form.apply(text.subSequence(from, index).toString());
        if (!value.startsWith(before) || before.length() > valueIndex) {
            wrong.add("the form of the text before " + index + " is " + before.codePoints().boxed().toList()
                    + ", not the value's to " + valueIndex);
        }
        int end = index;
        String through;
        do {
            end += Character.isHighSurrogate(text.charAt(end)) && end + 1 < to
                    && Character.isLowSurrogate(text.charAt(end + 1)) ? 2 : 1;
            through = form.apply(text.subSequence(from, end).toString());
        } while (end < to && !value.startsWith(through));
        if (!value.startsWith(through)) {
            wrong.add("the form of the text to " + to + " is no start of the value: the walk from " + index
                    + " ended at the range's end");
            return wrong;
        }
        if (through.length() <= valueIndex) {
            wrong.add("the character at " + index + " makes no more of the value than to " + through.length()
                    + ", not past " + valueIndex);
        }
        return wrong;
    }
}
