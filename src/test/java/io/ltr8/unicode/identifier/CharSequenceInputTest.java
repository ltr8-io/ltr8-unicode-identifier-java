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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.lang.Character.UnicodeScript;
import java.lang.management.ManagementFactory;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Every method that judges text, over a {@link CharSequence} that is not a {@code String} and over a range of a larger
 * one: the answer is the {@code String}'s of the same characters, a violation's index is into the text passed, nothing
 * outside the range is read, and nothing is copied where the Javadoc says so.
 */
class CharSequenceInputTest {

    private static final Unicode UNICODE = Unicode.ofVersion(UnicodeVersion.V16_0);

    private static final List<Set<UnicodeScript>> LATIN_WITH_CYRILLIC =
            List.of(Set.of(UnicodeScript.LATIN, UnicodeScript.CYRILLIC));

    /**
     * What each rule turns on: letters of both cases, a digit, a medial and an added character, marks that compose and
     * that reorder, conjoining jamo, a ligature, two joiners with the Arabic and the Devanagari they shape (the virama
     * and a dependent vowel included), a soft hyphen, a restricted letter, other scripts, and the halves of U+1D400 and
     * U+20000, which meet as a pair or stand alone.
     */
    private static final String ALPHABET = "abbZ1-$éé̖가ﬁ‌‌‍بب"
            + "اَकक््ा­ǀаα中𝐀𠀀\uD840";

    interface Whole {
        Object apply(CharSequence text);
    }

    interface Ranged {
        Object apply(CharSequence text, int from, int to);
    }

    /**
     * One method that judges text, whole and over a range; {@code readsInPlace} is the texts it copies only to refuse.
     */
    record Entry(String name, Predicate<String> readsInPlace, Whole whole, Ranged ranged) {

        @Override
        public String toString() {
            return name;
        }
    }

    private static IdentifierProfile profile(Normalization form) {
        return Unicode.identifierProfile().medial("-").startAdd("$").continueAdd("$").normalization(form).build();
    }

    static List<Entry> entries() {
        Predicate<String> never = text -> true;
        List<Entry> entries = new ArrayList<>();
        for (Normalization form : Normalization.values()) {
            Predicate<String> limit = switch (form) {
                case NONE, ASCII_CASEFOLD -> never;
                case NFC -> below(0x300);
                case NFD, NFKC, NFKD, NFKC_CASEFOLD -> below(0x80);
            };
            IdentifierProfile profile = profile(form);
            entries.add(new Entry(form + ".isNormalized", limit, form::isNormalized, form::isNormalized));
            entries.add(new Entry("violation in " + form, limit, profile::violation, profile::violation));
            IdentifierParser parser = IdentifierParser.builder(profile).minLength(2).maxLength(9).build();
            entries.add(new Entry("isValid in " + form, limit.and(form::isNormalized), parser::isValid, parser::isValid));
        }
        IdentifierProfile profile = profile(Normalization.NFC);
        entries.add(new Entry("identifierEnd", never, text -> profile.identifierEnd(text, 0),
                (text, from, to) -> profile.identifierEnd(text, from, to) - from));
        entries.add(new Entry("joinerPermitted", never,
                text -> indices(0, text.length(), i -> Unicode.joinerPermitted(text, i)),
                (text, from, to) -> indices(from, to, i -> Unicode.joinerPermitted(text, from, to, i))));
        entries.add(new Entry("restrictedCharacter", never, text -> UNICODE.restrictedCharacter(text, profile),
                (text, from, to) -> UNICODE.restrictedCharacter(text, from, to, profile)));
        entries.add(new Entry("restrictionLevel", never, UNICODE::restrictionLevel, UNICODE::restrictionLevel));
        entries.add(new Entry("restrictionLevel with a profile", never, text -> UNICODE.restrictionLevel(text, profile),
                (text, from, to) -> UNICODE.restrictionLevel(text, from, to, profile)));
        entries.add(new Entry("scripts", never, UNICODE::scripts, UNICODE::scripts));
        entries.add(new Entry("longRunOfMarks", never, Unicode::longRunOfMarks, (text, from, to) -> {
            int begun = Unicode.longRunOfMarks(text, from, to);
            return begun < 0 ? begun : begun - from;
        }));
        for (RestrictionLevel level : RestrictionLevel.values()) {
            entries.add(new Entry("admits at " + level, never, text -> UNICODE.admits(level, text),
                    (text, from, to) -> UNICODE.admits(level, text, from, to, List.of())));
            entries.add(new Entry("admits with a combination at " + level, never,
                    text -> UNICODE.admits(level, text, LATIN_WITH_CYRILLIC),
                    (text, from, to) -> UNICODE.admits(level, text, from, to, LATIN_WITH_CYRILLIC)));
            entries.add(new Entry("admits with a profile at " + level, never,
                    text -> UNICODE.admits(level, text, profile),
                    (text, from, to) -> UNICODE.admits(level, text, from, to, profile)));
        }
        return entries;
    }

    private static Predicate<String> below(int limit) {
        return text -> text.chars().allMatch(c -> c < limit);
    }

    private static List<Integer> indices(int from, int to, IntPredicate test) {
        List<Integer> found = new ArrayList<>();
        for (int i = from; i < to; i++) {
            if (test.test(i)) {
                found.add(i - from);
            }
        }
        return found;
    }

    /** {@code answer} with a violation's index, and the index its message states, moved {@code by}. */
    private static Object shifted(Object answer, int by) {
        if (answer instanceof Optional<?> optional && optional.orElse(null) instanceof Violation v && v.index() >= 0) {
            return Optional.of(new Violation(v.rule(), v.index() + by, v.codePoint(),
                    v.message().replace("at index " + v.index(), "at index " + (v.index() + by))));
        }
        return answer;
    }

    private static List<String> randomTexts(int seed, int count, int longest) {
        Random random = new Random(seed);
        List<String> texts = new ArrayList<>();
        for (int t = 0; t < count; t++) {
            StringBuilder text = new StringBuilder();
            for (int length = random.nextInt(longest + 1); length > 0; length--) {
                text.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            texts.add(text.toString());
        }
        return texts;
    }

    @ParameterizedTest
    @MethodSource("entries")
    void aRangeIsJudgedAsTheTextItHoldsAndIsIndexedInTheWhole(Entry entry) {
        Set<Object> answers = new HashSet<>();
        for (String text : randomTexts(29, 1_000, 9)) {
            for (int from = 0; from <= text.length(); from++) {
                for (int to = from; to <= text.length(); to++) {
                    String part = text.substring(from, to);
                    Object expected = entry.whole.apply(part);
                    Guarded range = new Guarded(text, from, to, true);
                    assertEquals(shifted(expected, from), entry.ranged.apply(range, from, to),
                            entry + " over [" + from + ", " + to + ") of " + text.chars().boxed().toList());
                    answers.add(expected);
                }
            }
        }
        boolean alwaysTrue = entry.name.startsWith("NONE") || entry.name.endsWith("UNRESTRICTED")
                || entry.name.equals("admits at MINIMALLY_RESTRICTIVE")
                || entry.name.equals("admits with a combination at MINIMALLY_RESTRICTIVE");
        // No text here is long enough for a run of 31, which MarksInARowTest ranges over.
        Set<Object> always = alwaysTrue ? Set.of(true) : entry.name.equals("longRunOfMarks") ? Set.of(-1) : null;
        assertTrue(always != null ? answers.equals(always) : answers.size() > 1, entry + " answered " + answers.size());
    }

    @ParameterizedTest
    @MethodSource("entries")
    void aSequenceOtherThanAStringIsJudgedAsTheString(Entry entry) {
        for (String text : randomTexts(30, 1_000, 12)) {
            Object expected = entry.whole.apply(text);
            String larger = "b\uD840" + text + "\uDC00́";
            Object within = shifted(expected, 2);
            for (CharSequence sequence : List.of(new StringBuilder(text), CharBuffer.wrap(text.toCharArray()),
                    new Guarded(text, 0, text.length(), true))) {
                assertEquals(expected, entry.whole.apply(sequence),
                        entry + " over a " + sequence.getClass().getSimpleName() + " of " + text.chars().boxed().toList());
            }
            for (CharSequence sequence : List.of(larger, new StringBuilder(larger), CharBuffer.wrap(larger),
                    CharBuffer.wrap(larger.toCharArray()))) {
                assertEquals(within, entry.ranged.apply(sequence, 2, 2 + text.length()),
                        entry + " within a " + sequence.getClass().getSimpleName() + " of "
                                + larger.chars().boxed().toList());
            }
        }
    }

    /** A refusal quotes the range, so only a text that passes, or a rule that answers no violation, can copy nothing. */
    @ParameterizedTest
    @MethodSource("entries")
    void textTheLibraryJudgesItselfIsNotCopied(Entry entry) {
        List<String> texts = new ArrayList<>(List.of("", "name", "a-b", "café", "Total", "$1", "𠀀"));
        texts.addAll(randomTexts(31, 2_000, 5));
        int judged = 0;
        for (String text : texts) {
            Object expected = entry.whole.apply(text);
            if (!entry.readsInPlace.test(text) || expected instanceof Optional<?> violation && violation.isPresent()) {
                continue;
            }
            assertEquals(expected, entry.whole.apply(new Guarded(text, 0, text.length(), false)), text);
            String larger = "-b" + text + "Z-";
            assertEquals(expected,
                    entry.ranged.apply(new Guarded(larger, 2, 2 + text.length(), false), 2, 2 + text.length()), text);
            judged++;
        }
        assertTrue(judged >= 4, entry + " judged " + judged);
    }

    @Test
    void aMethodThatAnswersATextReadsAnySequence() {
        for (String text : randomTexts(32, 2_000, 8)) {
            for (CharSequence sequence : List.of(new StringBuilder(text), CharBuffer.wrap(text.toCharArray()))) {
                assertEquals(Unicode.nfc(text), Unicode.nfc(sequence));
                assertEquals(Unicode.nfkc(text), Unicode.nfkc(sequence));
                assertEquals(Unicode.nfkcCasefold(text), Unicode.nfkcCasefold(sequence));
                assertEquals(UNICODE.skeleton(text), UNICODE.skeleton(sequence));
            }
        }
        assertTrue(UNICODE.confusable(new StringBuilder("admin"), "аdmin"));
        assertFalse(UNICODE.confusable("admin", new StringBuilder("admin")));
        assertFalse(UNICODE.confusable(CharBuffer.wrap("admin"), new StringBuilder("order")));
    }

    /** {@code ketab-ha}, Persian: the ZWNJ at 4 is permitted between the beh before it and the heh after it. */
    @Test
    void aJoinersContextIsWithinTheRange() {
        String persian = "کتاب‌ها";
        assertTrue(Unicode.joinerPermitted(persian, 4));
        assertTrue(Unicode.joinerPermitted(new Guarded(persian, 3, 6, false), 3, 6, 4));
        assertFalse(Unicode.joinerPermitted(new Guarded(persian, 4, 7, false), 4, 7, 4));
        assertFalse(Unicode.joinerPermitted(new Guarded(persian, 0, 5, false), 0, 5, 4));

        // KA, VIRAMA, ZWJ, VOWEL SIGN AA: a dependent vowel after the joiner refuses it, and outside the range it is
        // not after it.
        String devanagari = "क्‍ा";
        assertFalse(Unicode.joinerPermitted(devanagari, 2));
        assertTrue(Unicode.joinerPermitted(new Guarded(devanagari, 0, 3, false), 0, 3, 2));
        assertFalse(Unicode.joinerPermitted(new Guarded(devanagari, 1, 3, false), 1, 3, 2));
    }

    @Test
    void aProfileReadsAJoinersContextWithinTheRange() {
        IdentifierProfile profile = Unicode.identifierProfile().normalization(Normalization.NONE).build();
        String persian = "کتاب‌ها";
        assertEquals(Optional.empty(), profile.violation(persian));
        Violation violation = profile.violation(new Guarded(persian, 2, 5, true), 2, 5).orElseThrow();
        assertEquals(List.of(Violation.Rule.JOINER_OUT_OF_CONTEXT, 4, 0x200C),
                List.of(violation.rule(), violation.index(), violation.codePoint()));
        assertTrue(violation.message().startsWith("'اب‌': U+200C at index 4 "), violation.message());
    }

    @Test
    void aRangeThatCutsASurrogatePairIsRefusedAtTheHalfItHolds() {
        IdentifierProfile profile = Unicode.identifierProfile().normalization(Normalization.NONE).build();
        String text = "_a𠀀b";
        assertEquals(4, profile.identifierEnd(text, 1, 4));
        assertEquals(2, profile.identifierEnd(new Guarded(text, 1, 3, false), 1, 3));
        assertEquals(3, profile.identifierEnd(new Guarded(text, 3, 5, false), 3, 5));
        Violation high = profile.violation(new Guarded(text, 1, 3, true), 1, 3).orElseThrow();
        assertEquals(List.of(Violation.Rule.NOT_IDENTIFIER_CHARACTER, 2, 0xD840),
                List.of(high.rule(), high.index(), high.codePoint()));
        Violation low = profile.violation(new Guarded(text, 3, 5, true), 3, 5).orElseThrow();
        assertEquals(List.of(Violation.Rule.NOT_START_CHARACTER, 3, 0xDC00),
                List.of(low.rule(), low.index(), low.codePoint()));
    }

    /**
     * The sources are read, since no answer shows it: a {@code charAt} on the sequence itself is right and several times
     * slower over a {@code String}, once the program has passed three kinds of sequence.
     */
    @Test
    void everyCharacterIsReadThroughTextRange() throws IOException {
        List<Path> sources;
        try (Stream<Path> files = Files.list(Path.of("src/main/java/io/ltr8/unicode/identifier"))) {
            sources = files.filter(file -> file.toString().endsWith(".java")).toList();
        }
        Pattern direct = Pattern.compile("(?<!TextRange)\\.charAt\\(|Character\\.codePoint(At|Before)\\(");
        List<String> found = new ArrayList<>();
        for (Path source : sources) {
            for (String line : Files.readAllLines(source, StandardCharsets.UTF_8)) {
                if (direct.matcher(line).find()) {
                    found.add(source.getFileName() + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of("TextRange.java: return text instanceof String string ? string.charAt(i) : text.charAt(i);"),
                found);
    }

    /** The names a profile in each form can be asked of without the JDK's normalizer, each within a larger text. */
    @Test
    void aRangeThatPassesAllocatesNothing() {
        var threads = ManagementFactory.getThreadMXBean();
        assumeTrue(threads instanceof com.sun.management.ThreadMXBean);
        var allocation = (com.sun.management.ThreadMXBean) threads;
        assumeTrue(allocation.isThreadAllocatedMemorySupported() && allocation.isThreadAllocatedMemoryEnabled());
        IdentifierProfile nfc = profile(Normalization.NFC);
        IdentifierProfile casefold = profile(Normalization.NFKC_CASEFOLD);
        IdentifierParser parser = IdentifierParser.builder(nfc).minLength(11).maxLength(11).build();
        String text = "{ café_total: total_count }";
        for (CharSequence larger : List.of(text, new StringBuilder(text), CharBuffer.wrap(text.toCharArray()))) {
            int calls = 1_000;
            int passed = 0;
            // The least of several rounds: an allocation by a call shows in every round, and one by the JVM on this
            // thread while the code is being compiled shows in one.
            long least = Long.MAX_VALUE;
            for (int round = 0; round < 5; round++) {
                long before = allocation.getCurrentThreadAllocatedBytes();
                for (int i = 0; i < calls; i++) {
                    passed += nfc.identifierEnd(larger, 2, 20) == 12 ? 1 : 0;
                    passed += nfc.violation(larger, 2, 12).isEmpty() ? 1 : 0;
                    passed += casefold.violation(larger, 14, 25).isEmpty() ? 1 : 0;
                    passed += parser.isValid(larger, 2, 12) ? 1 : 0;
                    passed += UNICODE.restrictedCharacter(larger, 2, 12, nfc).isEmpty() ? 1 : 0;
                    passed += UNICODE.admits(RestrictionLevel.SINGLE_SCRIPT, larger, 2, 12, nfc) ? 1 : 0;
                    passed += UNICODE.restrictionLevel(larger, 2, 12) == RestrictionLevel.SINGLE_SCRIPT ? 1 : 0;
                    passed += Unicode.longRunOfMarks(larger, 2, 12) < 0 ? 1 : 0;
                }
                least = Math.min(least, allocation.getCurrentThreadAllocatedBytes() - before);
            }
            assertEquals(5 * 8 * calls, passed);
            assertEquals(0, least, "bytes allocated by " + calls + " rounds over a " + larger.getClass().getSimpleName());
        }
    }

    /**
     * A sequence that fails the test where it is read outside {@code [from, to)}, or, unless {@code copyable}, copied. A
     * copy of a part holds the range it was made of and no more.
     */
    private record Guarded(String backing, int from, int to, boolean copyable) implements CharSequence {

        @Override
        public int length() {
            return backing.length();
        }

        @Override
        public char charAt(int index) {
            if (index < from || index >= to) {
                throw new AssertionError("read index " + index + " outside [" + from + ", " + to + ")");
            }
            return backing.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            if (!copyable || start < from || end > to) {
                throw new AssertionError("subSequence(" + start + ", " + end + ") of [" + from + ", " + to + ")");
            }
            return backing.substring(start, end);
        }

        @Override
        public String toString() {
            if (!copyable || from != 0 || to != backing.length()) {
                throw new AssertionError("toString() of [" + from + ", " + to + ")");
            }
            return backing;
        }
    }
}
