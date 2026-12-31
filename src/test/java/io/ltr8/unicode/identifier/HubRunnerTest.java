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

import io.ltr8.unicode.identifier.Entries.Handed;
import io.ltr8.unicode.identifier.Entries.Kind;
import io.ltr8.unicode.identifier.Entries.Plant;
import io.ltr8.unicode.identifier.HubVectorsTest.Called;
import io.ltr8.unicode.identifier.HubVectorsTest.Given;
import io.ltr8.unicode.identifier.HubVectorsTest.Judging;
import io.ltr8.unicode.identifier.HubVectorsTest.Raw;
import io.ltr8.unicode.identifier.HubVectorsTest.Recording;
import io.ltr8.unicode.identifier.HubVectorsTest.Told;
import io.ltr8.unicode.identifier.IdentifierConstraintException.Constraint;
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.Violation.Rule;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Refusal;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigInteger;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The reader's own tests: each comparison {@link HubVectorsTest} makes, proved by an answer planted wrong in place of
 * the port's, and each of its entry points, proved to be the method it is named for and to be compared.
 */
class HubRunnerTest {

    /**
     * A case of each shape: a text read in its form, of the standard format; one read under options, whose identifier
     * is not the text; one of the standard format whose identifier is not the text; a text refused for its syntax, at
     * an index past its start; one refused for a limit; one refused for its length, whose value is written again; and
     * options refused.
     */
    static final List<Case> SHAPES = List.of(
            new Case("s.1", "identifier", null, "ab", null, null, null, "ab", null),
            new Case("s.2", "identifier", Map.of("normalization", "NFKC"), "\uFB01", null, null, null, "fi", null),
            new Case("s.3", "identifier", null, "e\u0301", null, null, null, "\u00E9", null),
            new Case("s.4", "identifier", null, "a-b", null, null,
                    new Refusal("NOT_IDENTIFIER_CHARACTER", 1, null, false), null, null),
            new Case("s.5", "identifier", null, "a" + "\u0301".repeat(31), null, null,
                    new Refusal("MARKS_IN_A_ROW", 1, null, false), null, null),
            new Case("s.6", "identifier", Map.of("max_length", BigInteger.TWO), "abc", null, null,
                    new Refusal(null, null, "max_length", false, 3L), null, null),
            new Case("s.7", "identifier", Map.of("max_length", BigInteger.ZERO), "a", null, null,
                    new Refusal(null, null, null, true), null, null));

    private static final Case ACCEPTED = SHAPES.get(1);
    private static final Case SYNTAX = SHAPES.get(3);
    private static final Case LIMIT = SHAPES.get(4);
    private static final Case LENGTH = SHAPES.get(5);

    private static List<String> judgedShapes() {
        List<String> differences = new ArrayList<>();
        for (Case c : SHAPES) {
            differences.addAll(HubVectorsTest.judge(c));
        }
        return differences;
    }

    // ---- The entry points ----

    /**
     * The entry points are the format's reads, writes and checks and the forms' methods, each once: every method of
     * {@link Entries} that takes a format or a form first has the parameters of exactly one of its public methods
     * after it, the names are those methods' signatures both ways, and each name's handle calls the method of it.
     */
    @Test
    void theEntryPointsAreTheFormatsReadsWritesAndChecks() {
        Set<String> format = new TreeSet<>();
        Entries.methods(IdentifierFormat.class).forEach(m -> format.add(Entries.signature(m)));
        Set<String> forms = new TreeSet<>();
        Entries.methods(Normalization.class).forEach(m -> forms.add("Normalization." + Entries.signature(m)));
        assertEquals(format, new TreeSet<>(Entries.NAMES));
        assertEquals(forms, new TreeSet<>(Entries.FORMS));
        assertEquals(17, format.size());
        assertEquals(4, forms.size());
        Set<String> all = new TreeSet<>(format);
        all.addAll(forms);
        assertEquals(all, Entries.reflected());
        assertEquals(all, Entries.handled().keySet());
        Entries.handled().forEach((name, of) -> assertEquals(name, of, "the handle looked up under " + name));
        List<String> entries = new ArrayList<>();
        for (Method m : Entries.class.getDeclaredMethods()) {
            Class<?>[] types = m.getParameterTypes();
            Class<?> of = types.length == 0 ? null : types[0];
            if (m.isSynthetic() || of != IdentifierFormat.class && of != Normalization.class) {
                continue;
            }
            assertTrue(Modifier.isStatic(m.getModifiers()), m::toString);
            List<String> matched = new ArrayList<>();
            for (Method f : Entries.methods(of)) {
                Class<?>[] takes = f.getParameterTypes();
                if (f.getName().equals(m.getName()) && takes.length == types.length - 1
                        && IntStream.range(0, takes.length).allMatch(i -> takes[i] == types[i + 1])) {
                    matched.add((of == Normalization.class ? "Normalization." : "") + Entries.signature(f));
                }
            }
            assertEquals(1, matched.size(), () -> m + " is of " + matched);
            entries.add(matched.get(0));
        }
        assertEquals(all, new TreeSet<>(entries));
        assertEquals(all.size(), entries.size(), "an entry point twice");
        // Set aside: the accessors take nothing to judge. profile(), minLength() and maxLength() give a format's
        // options, which Formats.like copies into each format a case is asked through besides its own;
        // maxLengthCeiling() is no option but the greatest maxLength a builder takes, the same for every format.
        Set<String> accessors = Arrays.stream(IdentifierFormat.class.getMethods())
                .filter(m -> m.getDeclaringClass() == IdentifierFormat.class && !Modifier.isStatic(m.getModifiers())
                        && m.getParameterCount() == 0)
                .map(Method::getName).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of("maxLength", "maxLengthCeiling", "minLength", "profile"), accessors);
    }

    /** The names an entry point is counted under over the suite, each host of its text apart, without their sites. */
    private static List<String> planted() {
        Set<String> names = new TreeSet<>();
        for (String counted : HubVectorsTest.ASKED.keySet()) {
            names.add(counted.replaceFirst("@\\w+$", ""));
        }
        return List.copyOf(names);
    }

    /**
     * Each entry point answering wrongly alone, its value, its refusal or its sink, fails a case of some shape, and none
     * planted fails none: every answer of every entry point is compared. A form's apply raises no refusal, and of a
     * {@code String} answers the same instance where it is in the form, which a copy breaks; a quiet read may call
     * the format's refusal and catch it, which the quiet format's refusals, failing where called, show; only a write
     * has a sink, which it may append to when it refuses, or clear before it writes.
     */
    @Test
    void everyEntryPointAnsweringWronglyAloneFails() {
        assertEquals(List.of(), judgedShapes());
        List<String> names = planted();
        assertEquals(40, names.size(), names::toString);
        try {
            for (String name : names) {
                List<Kind> kinds = name.startsWith("Normalization.apply") && !name.endsWith("[Recording]")
                        ? List.of(Kind.VALUE, Kind.COPY)
                        : name.startsWith("Normalization.apply") ? List.of(Kind.VALUE)
                        : name.startsWith("write") ? List.of(Kind.VALUE, Kind.REFUSAL, Kind.SINK, Kind.CLEAR)
                        : name.startsWith("try") || name.startsWith("is") && !name.startsWith("isNormalized")
                        ? List.of(Kind.VALUE, Kind.REFUSAL, Kind.CALLS)
                        : List.of(Kind.VALUE, Kind.REFUSAL);
                for (Kind kind : kinds) {
                    Entries.plant(new Plant(name, kind));
                    assertFalse(judgedShapes().isEmpty(), () -> name + " answering a wrong " + kind);
                }
            }
        } finally {
            Entries.plant(null);
        }
        assertEquals(List.of(), judgedShapes());
    }

    /**
     * The name counted is that of the method called, taken from its handle: a call that takes the handle of another
     * method of the same type fails, even where the two answer alike, as {@code isWritable} and {@code isValid}
     * do, since the case's count of each name moves. Each entry point swapped so alone fails a case of some shape.
     */
    @Test
    void aHandleTakenUnderAnotherNameIsCountedAsTheMethodItCalls() {
        assertEquals("isValid(CharSequence, int, int)", Entries.sibling("isWritable(CharSequence, int, int)"));
        assertEquals("isValid(CharSequence)", Entries.sibling("isWritable(CharSequence)"));
        assertEquals(List.of(), judgedShapes());
        try {
            for (String name : List.of("isWritable(CharSequence, int, int)[String]",
                    "isWritable(CharSequence, int, int)[Recording]", "isWritable(CharSequence)[String]",
                    "isWritable(CharSequence)[Recording]")) {
                Entries.plant(new Plant(name, Kind.SWAP));
                List<String> differences = judgedShapes();
                String base = name.substring(0, name.indexOf('['));
                String host = name.substring(name.indexOf('['));
                assertTrue(differences.stream().anyMatch(d -> d.startsWith("fault of the reader: it asked "
                        + Entries.sibling(base) + host + "@")), () -> name + ": " + differences);
            }
            for (String name : planted()) {
                String base = name.replaceFirst("\\[\\w+]$", "");
                if (Entries.sibling(base).equals(base)) {
                    continue;
                }
                Entries.plant(new Plant(name, Kind.SWAP));
                assertFalse(judgedShapes().isEmpty(), () -> name + " called through the handle of "
                        + Entries.sibling(base));
            }
        } finally {
            Entries.plant(null);
        }
        assertEquals(List.of(), judgedShapes());
    }

    /**
     * Each ranged entry point read from 0, or to the end of the text it is given, alone, fails a case of some shape,
     * of each host; and one that looks one past each end of its range fails of a recording. The text before and after
     * each range is not empty, and every ranged answer is compared.
     */
    @Test
    void everyRangedEntryPointReadingOutsideItsRangeAloneFails() {
        List<String> ranged = planted().stream()
                .filter(n -> Entries.ranged().contains(n.replaceFirst("\\[\\w+]$", ""))).toList();
        assertEquals(10, Entries.ranged().size(), Entries.ranged()::toString);
        assertEquals(20, ranged.size(), ranged::toString);
        assertEquals(List.of(), judgedShapes());
        try {
            for (String name : ranged) {
                for (Kind kind : name.endsWith("[Recording]") ? List.of(Kind.FROM_ZERO, Kind.TO_END, Kind.PEEK)
                        : List.of(Kind.FROM_ZERO, Kind.TO_END)) {
                    Entries.plant(new Plant(name, kind));
                    assertFalse(judgedShapes().isEmpty(), () -> name + " read " + kind);
                }
            }
        } finally {
            Entries.plant(null);
        }
        for (String around : HubVectorsTest.AROUND) {
            assertFalse(around.isEmpty(), "the text around a range is empty");
        }
    }

    /**
     * Each shape asks its entry points as often as the shape says; a case asked nothing is a fault of each, one asked
     * once more is a fault of that one, and one asked of another site is a fault of both.
     */
    @Test
    void aCaseIsHeldToEveryEntryPointItsShapeAsks() {
        List<Integer> sizes = SHAPES.stream().map(c -> HubVectorsTest.required(c, c == LENGTH).size()).toList();
        assertEquals(List.of(86, 53, 86, 79, 79, 47, 0), sizes);
        Map<String, Integer> required = HubVectorsTest.required(ACCEPTED, false);
        List<String> unasked = HubVectorsTest.judge(ACCEPTED, Judging::new);
        assertEquals(required.size(), unasked.size(), unasked::toString);
        required.forEach((name, times) -> assertTrue(unasked.contains("fault of the reader: it asked " + name
                + " 0 times, where the case's shape asks it " + times), name));
        List<String> twice = HubVectorsTest.judge(ACCEPTED, () -> {
            Judging j = HubVectorsTest.judgeCase(ACCEPTED);
            Entries.isValid(Entries.at("quiet", IdentifierFormat.builder().build()), "a");
            return j;
        });
        assertEquals(List.of("fault of the reader: it asked isValid(CharSequence)[String]@quiet 2 times, where the"
                + " case's shape asks it 1"), twice);
        List<String> swapped = HubVectorsTest.judge(ACCEPTED, () -> {
            Judging j = HubVectorsTest.judgeCase(ACCEPTED);
            Entries.isValid(IdentifierFormat.STANDARD, "a");
            return j;
        });
        assertEquals(List.of("fault of the reader: it asked isValid(CharSequence)[String]@standard 1 times, where the"
                + " case's shape asks it 0"), swapped);
    }

    /** A case that states a count, judged without comparing it, is a fault of the reader. */
    @Test
    void aCountLeftUncomparedIsAFaultOfTheReader() {
        List<String> uncompared = HubVectorsTest.judge(LENGTH, () -> {
            Judging j = HubVectorsTest.judgeCase(LENGTH);
            j.compared = false;
            return j;
        });
        assertEquals(List.of("fault of the reader: the case states a count, which was never compared"), uncompared);
        Judging j = new Judging();
        HubVectorsTest.compare("q", HubVectorsTest.expected(LENGTH, false), HubVectorsTest.expected(LENGTH, false), j);
        assertTrue(j.compared);
        assertEquals(List.of(), j.differences);
    }

    // ---- Each kind of answer, planted wrong ----

    private static List<String> read(Case c, boolean told, String accepted, Supplier<String> call) {
        Judging j = new Judging();
        Given g = Given.of(c.input(), "String", false, "", "");
        HubVectorsTest.read(c, g, HubVectorsTest.format(c), told, "q", accepted, call, j);
        return j.differences;
    }

    private static Supplier<String> throwing(RuntimeException e) {
        return () -> {
            throw e;
        };
    }

    /**
     * A raising read is held to the case's verdict, reason, index, kind of refusal, constraint, count and bound, and to
     * the value read; and a refusal thrown where a caller's is expected differs.
     */
    @Test
    void aRaisingReadSeesEveryWrongAnswer() {
        assertEquals(List.of(), read(SYNTAX, false, null,
                throwing(new IdentifierSyntaxException(Rule.NOT_IDENTIFIER_CHARACTER, 1))));
        assertFalse(read(SYNTAX, false, null, () -> "a-b").isEmpty(), "verdict");
        for (RuntimeException wrong : List.of(new IdentifierSyntaxException(Rule.MEDIAL_AT_END, 1),
                new IdentifierSyntaxException(Rule.NOT_IDENTIFIER_CHARACTER, 2),
                new IdentifierSyntaxException(Rule.NOT_IDENTIFIER_CHARACTER, 0),
                new IdentifierLimitException(Limit.MARKS_IN_A_ROW, 30, 1),
                new IdentifierConstraintException(Constraint.MAX_LENGTH, 2, 3))) {
            assertFalse(read(SYNTAX, false, null, throwing(wrong)).isEmpty(), wrong::toString);
        }
        assertEquals(List.of(), read(LIMIT, false, null,
                throwing(new IdentifierLimitException(Limit.MARKS_IN_A_ROW, 30, 1))));
        for (RuntimeException wrong : List.of(new IdentifierLimitException(Limit.MARKS_IN_A_ROW, 31, 1),
                new IdentifierLimitException(Limit.MARKS_IN_A_ROW, 30, 2),
                new IdentifierLimitException(Limit.INPUT_LENGTH, 30, 1),
                new IdentifierSyntaxException(Rule.NOT_IDENTIFIER_CHARACTER, 1))) {
            assertFalse(read(LIMIT, false, null, throwing(wrong)).isEmpty(), wrong::toString);
        }
        assertEquals(List.of(), read(LENGTH, false, null,
                throwing(new IdentifierConstraintException(Constraint.MAX_LENGTH, 2, 3))));
        for (RuntimeException wrong : List.of(new IdentifierConstraintException(Constraint.MIN_LENGTH, 2, 3),
                new IdentifierConstraintException(Constraint.MAX_LENGTH, 3, 3),
                new IdentifierConstraintException(Constraint.MAX_LENGTH, 2, 4),
                new IdentifierConstraintException(Constraint.MAX_LENGTH, 2, -1),
                new IdentifierSyntaxException(Rule.EMPTY, 0))) {
            assertFalse(read(LENGTH, false, null, throwing(wrong)).isEmpty(), wrong::toString);
        }
        assertEquals(List.of(), read(ACCEPTED, false, "fi", () -> "fi"));
        assertFalse(read(ACCEPTED, false, "fi", () -> "fiA").isEmpty(), "value");
        assertFalse(read(ACCEPTED, false, "fi", () -> "\uFB01").isEmpty(), "the text for the value");
        assertFalse(read(ACCEPTED, false, "fi", throwing(new IdentifierSyntaxException(Rule.EMPTY, 0))).isEmpty(),
                "verdict");
        assertFalse(read(SYNTAX, true, null, throwing(new IdentifierSyntaxException(Rule.NOT_IDENTIFIER_CHARACTER, 1)))
                .isEmpty(), "thrown where a caller's is expected");
    }

    private static List<String> answered(Case c, IdentifierFormat format, Given g, Told told) {
        List<String> differences = new ArrayList<>();
        HubVectorsTest.answered(c, g, format, true, () -> {
            throw told;
        }, differences);
        return differences;
    }

    /** What a caller's refusal is handed is held to the read: the sequence, the range, the format and the value. */
    @Test
    void aReadThroughACallersRefusalSeesWhatTheRefusalIsHanded() {
        IdentifierFormat format = HubVectorsTest.telling(IdentifierFormat.builder());
        Given g = Given.of(SYNTAX.input(), "String", true, HubVectorsTest.BEFORE, HubVectorsTest.AFTER);
        Raw raw = new Raw("syntax", "NOT_IDENTIFIER_CHARACTER", g.from() + 1, -1, -1);
        assertEquals(List.of(), answered(SYNTAX, format, g, new Told(raw, g.text(), g.from(), g.to(), format,
                Optional.empty(), -1)));
        List<Told> wrong = List.of(
                new Told(raw, new StringBuilder(g.string()), g.from(), g.to(), format, Optional.empty(), -1),
                new Told(raw, g.text(), 0, g.to(), format, Optional.empty(), -1),
                new Told(raw, g.text(), g.from(), g.text().length(), format, Optional.empty(), -1),
                new Told(raw, g.text(), g.from(), g.to(), IdentifierFormat.STANDARD, Optional.empty(), -1),
                new Told(raw, g.text(), g.from(), g.to(), format, Optional.of("a-b"), 1));
        for (Told told : wrong) {
            assertFalse(answered(SYNTAX, format, g, told).isEmpty(), told.from + " " + told.to);
        }
        Case composed = new Case("t.1", "identifier", null, "e\u0301-", null, null,
                new Refusal("NOT_IDENTIFIER_CHARACTER", 2, null, false), null, null);
        Given h = Given.of(composed.input(), "String", false, "", "");
        Raw at = new Raw("syntax", "NOT_IDENTIFIER_CHARACTER", 2, -1, -1);
        assertEquals(List.of(), answered(composed, format, h, new Told(at, h.text(), 0, 3, format,
                Optional.of("\u00E9-"), 1)));
        for (Told told : List.of(new Told(at, h.text(), 0, 3, format, Optional.empty(), -1),
                new Told(at, h.text(), 0, 3, format, Optional.of("e\u0301-"), 2),
                new Told(at, h.text(), 0, 3, format, Optional.of("\u00E9-"), 0))) {
            assertFalse(answered(composed, format, h, told).isEmpty(), told.value + " " + told.valueIndex);
        }
        // A character whose form is three, of which the first is refused: an index into the value elsewhere in those
        // three comes back to the same character of the text, and only the profile's own index is the one.
        Case expanded = new Case("t.2", "identifier", Map.of("normalization", "NFKC"), "a\u2474", null, null,
                new Refusal("NOT_IDENTIFIER_CHARACTER", 1, null, false), null, null);
        IdentifierFormat nfkc = HubVectorsTest.telling(Formats.like(HubVectorsTest.format(expanded)));
        Given e = Given.of(expanded.input(), "String", false, "", "");
        Raw first = new Raw("syntax", "NOT_IDENTIFIER_CHARACTER", 1, -1, -1);
        assertEquals(List.of(), answered(expanded, nfkc, e, new Told(first, e.text(), 0, 2, nfkc, Optional.of("a(1)"),
                1)));
        assertFalse(answered(expanded, nfkc, e, new Told(first, e.text(), 0, 2, nfkc, Optional.of("a(1)"), 2))
                .isEmpty(), "an index into the value inside the character's form, not the profile's");
    }

    /** A value function handed another sequence, or another range, is seen. */
    @Test
    void aValueFunctionHandedAnotherTextSaysSo() {
        Given g = Given.of("ab", "Recording", true, HubVectorsTest.BEFORE, HubVectorsTest.AFTER);
        List<String> differences = new ArrayList<>();
        HubVectorsTest.handed("q", g, new Handed(g.text(), g.from(), g.to(), "ab"), differences);
        assertEquals(List.of(), differences);
        HubVectorsTest.handed("q", g, new Handed(g.string(), g.from(), g.to(), "ab"), differences);
        HubVectorsTest.handed("q", g, new Handed(g.text(), 0, g.to(), "ab"), differences);
        HubVectorsTest.handed("q", g, new Handed(g.text(), g.from(), g.text().length(), "ab"), differences);
        assertEquals(3, differences.size(), differences::toString);
    }

    /** A quiet read or a check is held to its verdict and value, and one that calls the format's refusal differs. */
    @Test
    void aQuietReadSeesAnotherVerdictAndAnotherValueAndACalledRefusal() {
        List<String> differences = new ArrayList<>();
        HubVectorsTest.tried("q", Optional.of("a"), () -> Optional.of("a"), differences);
        HubVectorsTest.tried("q", Optional.empty(), Optional::empty, differences);
        HubVectorsTest.checked("q", true, () -> true, differences);
        assertEquals(List.of(), differences);
        HubVectorsTest.tried("q", Optional.of("a"), Optional::empty, differences);
        HubVectorsTest.tried("q", Optional.of("a"), () -> Optional.of("b"), differences);
        HubVectorsTest.tried("q", Optional.empty(), () -> Optional.of("a"), differences);
        HubVectorsTest.tried("q", Optional.empty(), () -> {
            throw new Called();
        }, differences);
        HubVectorsTest.checked("q", true, () -> false, differences);
        HubVectorsTest.checked("q", false, () -> {
            throw new Called();
        }, differences);
        assertEquals(6, differences.size(), differences::toString);
    }

    /**
     * The reads and the write through a caller's refusals are refused by the caller's own functions, and a quiet read
     * of a format whose refusals throw where called calls none: dropping either refusal from its builder fails here.
     */
    @Test
    void theCallersRefusalIsTheOneThatRefuses() {
        IdentifierFormat told = HubVectorsTest.telling(IdentifierFormat.builder().maxLength(2));
        String marks = "a" + "\u0301".repeat(31);
        for (String text : List.of("a-b", "abc", marks)) {
            assertThrows(Told.class, () -> told.readIdentifier(text), text);
            assertThrows(Told.class, () -> told.write(new StringBuilder(), text), text);
        }
        IdentifierFormat quiet = HubVectorsTest.quieting(IdentifierFormat.builder().maxLength(2));
        assertThrows(Called.class, () -> quiet.readIdentifier("a-b"));
        assertThrows(Called.class, () -> quiet.write(new StringBuilder(), "abc"));
        assertEquals(Optional.empty(), quiet.tryReadIdentifier("a-b"));
        assertEquals(Optional.empty(), quiet.tryReadString("abc"));
        assertFalse(quiet.isWritable(marks));
        assertFalse(quiet.isValid(marks, 0, marks.length()));
        // The formats every case is asked through: each refuses by its own refusals, of the options of the case's.
        HubVectorsTest.Asked asked = HubVectorsTest.asked(HubVectorsTest.format(LENGTH));
        assertThrows(Told.class, () -> asked.told().readIdentifier("abc"));
        assertThrows(Told.class, () -> asked.told().write(new StringBuilder(), "abc"));
        assertThrows(Called.class, () -> asked.quiet().readIdentifier("abc"));
        assertThrows(Called.class, () -> asked.quiet().write(new StringBuilder(), "abc"));
        assertEquals(2, asked.quiet().maxLength());
        assertEquals(2, asked.told().maxLength());
    }

    /**
     * A write is held to its text and to its refusal; a refused write that appends to its sink differs, and so does an
     * accepted write that clears what its sink held before.
     */
    @Test
    void aWriteSeesItsTextItsRefusalAndItsSink() {
        Judging j = new Judging();
        HubVectorsTest.write(SYNTAX, IdentifierFormat.STANDARD, false, "a-b", HubVectorsTest.expected(SYNTAX, false), j);
        HubVectorsTest.write(ACCEPTED, HubVectorsTest.format(ACCEPTED), false, "\uFB01", null, j);
        assertEquals(List.of(), j.differences);
        HubVectorsTest.write(ACCEPTED, HubVectorsTest.format(ACCEPTED), false, "\uFB01",
                HubVectorsTest.expected(SYNTAX, false), j);
        assertEquals(2, j.differences.size(), j.differences::toString);
        try {
            Entries.plant(new Plant("write(StringBuilder, String)", Kind.SINK));
            HubVectorsTest.write(SYNTAX, IdentifierFormat.STANDARD, false, "a-b",
                    HubVectorsTest.expected(SYNTAX, false), j);
            assertTrue(j.differences.get(2).contains("refused, and its sink holds"), j.differences::toString);
            Entries.plant(new Plant("write(StringBuilder, String)", Kind.CLEAR));
            HubVectorsTest.write(ACCEPTED, HubVectorsTest.format(ACCEPTED), false, "\uFB01", null, j);
            assertTrue(j.differences.get(3).contains("answered the value \"\\uFB01\""), j.differences::toString);
        } finally {
            Entries.plant(null);
        }
        assertEquals(4, j.differences.size(), j.differences::toString);
    }

    /** A recording sees a read outside its range, the whole made a string, and its range never read. */
    @Test
    void aRecordingSeesAReadOutsideItsRange() {
        List<String> differences = new ArrayList<>();
        Recording r = new Recording("xaby");
        r.charAt(1);
        r.subSequence(1, 3);
        r.judge("q", 1, 3, false, differences);
        assertEquals(List.of(), differences);
        Recording before = new Recording("xaby");
        before.charAt(0);
        before.judge("q", 1, 3, false, differences);
        Recording after = new Recording("xaby");
        after.subSequence(1, 4);
        after.judge("q", 1, 3, false, differences);
        Recording whole = new Recording("xaby");
        whole.toString();
        whole.judge("q", 1, 3, false, differences);
        new Recording("xaby").judge("q", 1, 3, false, differences);
        assertEquals(5, differences.size(), differences::toString);
        differences.clear();
        new Recording("xaby").judge("q", 1, 3, true, differences);
        Recording all = new Recording("ab");
        all.toString();
        all.judge("q", 0, 2, false, differences);
        assertEquals(List.of(), differences);
    }

    /**
     * Each form of an identifier read is held to the identifier: a case whose identifier is the text, where the form
     * changes it, fails by the form's apply and its check; and a whole string in its form is answered as itself.
     */
    @Test
    void aFormIsHeldToTheIdentifier() {
        Case wrong = new Case("t.1", "identifier", null, "e\u0301", null, null, null, "e\u0301", null);
        List<String> differences = HubVectorsTest.judge(wrong);
        assertTrue(differences.stream().anyMatch(d -> d.startsWith("NFC.apply(String)")), differences::toString);
        assertTrue(differences.stream().anyMatch(d -> d.startsWith("NFC.isNormalized(String)")),
                differences::toString);
        String text = "ab";
        assertSame(text, Normalization.NFC.apply(text, 0, text.length()));
    }

    // ---- The README's own sections ----

    /** The README's own sections, as the planted one states them, hold; each planted otherwise is a fault named. */
    @Test
    void theReadmesOwnSectionsAreTheReaders() {
        String readme = HubVectorsEntryTest.README;
        assertEquals(List.of(), HubVectorsTest.readme(readme));
        assertEquals(1, HubVectorsTest.readme(readme.replace("## The limits", "## Limits")).size());
        assertEquals(1, HubVectorsTest.readme(readme.replace("No option of this library is a writer's.",
                "Every option is a writer's.")).size());
        assertEquals(1, HubVectorsTest.readme(readme.replace("| 8,192 |", "| 8,193 |")).size());
    }

    /** The suite's own entry point ends with the README's own sections, the entry points asked and the tallies. */
    @Test
    void theSuitesEntryPointHoldsTheReadmeTheEntryPointsAndTheTallies() {
        List<String> names = new HubVectorsTest().everyCaseOfTheHubsSuiteHolds().stream()
                .map(DynamicTest::getDisplayName).toList();
        assertEquals(List.of("the README's own sections", "the entry points asked", "the reader's own tallies"),
                names.subList(names.size() - 3, names.size()));
        Set<String> every = new TreeSet<>(Entries.NAMES);
        every.addAll(Entries.FORMS);
        assertEquals(every, Entries.bases(HubVectorsTest.ASKED.keySet()));
    }

    // ---- The loop that advances by the library's answer ----

    /**
     * The walk from the index a caller's refusal is handed, back to the value, is the one loop of the reader that
     * starts from an answer of the library. It ends whatever that answer is, and fails by name: an index before the
     * range, at or past its end, past the text, or inside a character, and a form that never gives a start of the
     * value, each end the walk with a fault, within a bound of time, and none reads past the range's end. The walk
     * steps by a character of its own, so no answer moves its end backwards or leaves it where it was.
     */
    @Test
    void theWalkFromTheLibrarysIndexEndsWhateverItIs() {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            String text = "xa-b\uD83D\uDE00x";
            assertEquals(List.of(), WrittenIndexTest.comesBack(Normalization.NFC, text, 1, 6, 2, 1));
            for (int index : new int[] {0, -1, 6, 7, 8, Integer.MAX_VALUE, Integer.MIN_VALUE, 5}) {
                List<String> wrong = WrittenIndexTest.comesBack(Normalization.NFC, text, 1, 6, index, 1);
                assertTrue(wrong.stream().anyMatch(w -> w.contains("starts no character")), index + ": " + wrong);
            }
            // A form that answers each call anew never gives the value again, not even of the whole range.
            int[] calls = {0};
            List<String> never = WrittenIndexTest.comesBack(s -> s + calls[0]++, text, 1, 6, 2, 1);
            assertTrue(never.stream().anyMatch(w -> w.contains("ended at the range's end")), never::toString);
            // Nor does the walk read past the range's end, whatever the form answers: a sequence that fails on any
            // read at or past it is walked to its range's end and no further.
            CharSequence bounded = new CharSequence() {
                @Override
                public int length() {
                    return text.length();
                }

                @Override
                public char charAt(int index) {
                    assertTrue(index < 6, () -> "the walk read " + index + ", past the range's end 6");
                    return text.charAt(index);
                }

                @Override
                public CharSequence subSequence(int start, int end) {
                    assertTrue(end <= 6, () -> "the walk read to " + end + ", past the range's end 6");
                    return text.subSequence(start, end);
                }

                @Override
                public String toString() {
                    return text;
                }
            };
            List<String> within = WrittenIndexTest.comesBack(s -> s + calls[0]++, bounded, 1, 6, 2, 1);
            assertTrue(within.stream().anyMatch(w -> w.contains("ended at the range's end")), within::toString);
        });
    }
}
