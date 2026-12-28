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
import io.ltr8.unicode.identifier.IdentifierConstraintException.Constraint;
import io.ltr8.unicode.identifier.IdentifierFormat.ReadRefusal;
import io.ltr8.unicode.identifier.IdentifierFormat.WriteRefusal;
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;
import io.ltr8.unicode.identifier.IdentifierProfile.Base;
import io.ltr8.unicode.identifier.Violation.Rule;
import io.ltr8.vectors.HubSuite;
import io.ltr8.vectors.HubSuite.Case;
import io.ltr8.vectors.HubSuite.Counts;
import io.ltr8.vectors.HubSuite.Format;
import io.ltr8.vectors.HubSuite.Judge;
import io.ltr8.vectors.HubSuite.Refusal;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The hub's stated cases ({@code ltr8-unicode-identifier/conformance/cases/}, version 3 of the case format), every case
 * asked through every public form of an {@link IdentifierFormat} of its options, through {@link Entries} alone: each
 * read, try read and check, of a whole text and of a range of a larger one, of a {@code String} and of a
 * {@link Recording}, another {@code CharSequence} that holds a read to its range; each raising read and the write with
 * the library's exceptions and with a caller's refusals; each quiet read of a format whose refusals fail where called;
 * the write of the text of every case, into a sink holding text already; and, where the case states no options, each
 * of {@link IdentifierFormat#STANDARD} as well. Where a case is accepted, its identifier is the form's value of its
 * text, so each form of its profile's {@link Normalization} is asked of it too. A text refused for a length whose value
 * a read gives, under the case's options but the lengths and with a {@code max_length} of 2,048, has that value written
 * again and refused for the case's constraint and count.
 *
 * <p>Each case is held to the names its shape asks, and the suite to its tallies at the pin, inside the entry point
 * {@link #tests} that every test of the reader uses. {@code HubRunnerTest} proves each comparison by a planted answer.
 *
 * <p>The answers hold on a JDK of every Unicode version carried. The cases the hub marks {@code joiners} are asked on
 * each, 15.0 included, where this library has the two joiners in {@code XID_Continue} as from 15.1.
 */
class HubVectorsTest {

    static final String HUB = "ltr8-unicode-identifier";

    private static final Set<String> LENGTHS = Set.of("min_length", "max_length");

    /** The reasons of a read that are a profile's rules; the others are limits, of {@link #LIMITS}. */
    static final Set<String> RULES = Stream.of(Rule.EMPTY, Rule.NOT_START_CHARACTER, Rule.JOINER_OUT_OF_CONTEXT,
            Rule.MEDIAL_AFTER_MEDIAL, Rule.NOT_IDENTIFIER_CHARACTER, Rule.MEDIAL_AT_END).map(Rule::name)
            .collect(Collectors.toUnmodifiableSet());

    /** The README's limits, each with its bound: The limits. */
    static final Map<String, Long> LIMITS = Map.of("INPUT_LENGTH", 8_192L, "MARKS_IN_A_ROW", 30L);

    /** The README's defaults of the two lengths, and the greatest {@code max_length}, its ceiling. */
    static final Map<String, Long> DEFAULTS = Map.of("min_length", 0L, "max_length", 256L);
    static final long GREATEST = 2_048;

    static final Map<String, Format> FORMATS = Map.of("identifier", new Format(
            Set.of("start_base", "continue_base", "start_add", "continue_add", "medial", "exclude", "normalization",
                    "min_length", "max_length"),
            Stream.concat(RULES.stream(), LIMITS.keySet().stream()).collect(Collectors.toMap(name -> name,
                    name -> true)),
            LENGTHS, LENGTHS).writingNothing());

    /** The capability this port lacks, as the hub's {@code docs/differences.md} declares it: it reads characters. */
    static final Set<String> LACKS = Set.of("octets");

    /** What the suite at the pin comes to. It changes with the pin. */
    static final Counts COUNTS = new Counts(2182, Map.of("octets", 296));

    /** The cases of the suite at the pin that state a count, each compared. It changes with the pin. */
    static final int COUNTED = 68;

    /** The cases refused for a length whose value a read gives, each written again. It changes with the pin. */
    static final int AGAIN = 44;

    /** How often the suite at the pin asks each entry point, by the name {@link Entries} counts. */
    static final Map<String, Integer> ASKED = Map.ofEntries(
            Map.entry("Normalization.apply(CharSequence, int, int)[Recording]@form", 2_162),
            Map.entry("Normalization.apply(CharSequence, int, int)[String]@form", 2_162),
            Map.entry("Normalization.apply(String)@form", 1_081),
            Map.entry("Normalization.isNormalized(CharSequence)[Recording]@form", 1_081),
            Map.entry("Normalization.isNormalized(CharSequence)[String]@form", 2_162),
            Map.entry("Normalization.isNormalized(CharSequence, int, int)[Recording]@form", 1_081),
            Map.entry("Normalization.isNormalized(CharSequence, int, int)[String]@form", 1_081),
            Map.entry("isValid(CharSequence)[Recording]@quiet", 2_074),
            Map.entry("isValid(CharSequence)[Recording]@standard", 381),
            Map.entry("isValid(CharSequence)[String]@quiet", 2_074),
            Map.entry("isValid(CharSequence)[String]@standard", 381),
            Map.entry("isValid(CharSequence, int, int)[Recording]@quiet", 2_074),
            Map.entry("isValid(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("isValid(CharSequence, int, int)[String]@quiet", 2_074),
            Map.entry("isValid(CharSequence, int, int)[String]@standard", 381),
            Map.entry("isWritable(CharSequence)[Recording]@quiet", 2_074),
            Map.entry("isWritable(CharSequence)[Recording]@standard", 381),
            Map.entry("isWritable(CharSequence)[String]@quiet", 2_118),
            Map.entry("isWritable(CharSequence)[String]@standard", 390),
            Map.entry("isWritable(CharSequence, int, int)[Recording]@quiet", 2_074),
            Map.entry("isWritable(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("isWritable(CharSequence, int, int)[String]@quiet", 2_074),
            Map.entry("isWritable(CharSequence, int, int)[String]@standard", 381),
            Map.entry("readIdentifier(CharSequence)[Recording]@built", 2_074),
            Map.entry("readIdentifier(CharSequence)[Recording]@standard", 381),
            Map.entry("readIdentifier(CharSequence)[Recording]@told", 2_074),
            Map.entry("readIdentifier(CharSequence)[String]@built", 2_074),
            Map.entry("readIdentifier(CharSequence)[String]@standard", 381),
            Map.entry("readIdentifier(CharSequence)[String]@told", 2_074),
            Map.entry("readIdentifier(CharSequence, int, int)[Recording]@built", 2_074),
            Map.entry("readIdentifier(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("readIdentifier(CharSequence, int, int)[Recording]@told", 2_074),
            Map.entry("readIdentifier(CharSequence, int, int)[String]@built", 2_074),
            Map.entry("readIdentifier(CharSequence, int, int)[String]@standard", 381),
            Map.entry("readIdentifier(CharSequence, int, int)[String]@told", 2_074),
            Map.entry("readString(CharSequence)[Recording]@built", 2_074),
            Map.entry("readString(CharSequence)[Recording]@standard", 381),
            Map.entry("readString(CharSequence)[Recording]@told", 2_074),
            Map.entry("readString(CharSequence)[String]@built", 2_074),
            Map.entry("readString(CharSequence)[String]@standard", 381),
            Map.entry("readString(CharSequence)[String]@told", 2_074),
            Map.entry("readString(CharSequence, int, int)[Recording]@built", 2_074),
            Map.entry("readString(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("readString(CharSequence, int, int)[Recording]@told", 2_074),
            Map.entry("readString(CharSequence, int, int)[String]@built", 2_074),
            Map.entry("readString(CharSequence, int, int)[String]@standard", 381),
            Map.entry("readString(CharSequence, int, int)[String]@told", 2_074),
            Map.entry("readValue(CharSequence, IdentifierValue)[Recording]@built", 2_074),
            Map.entry("readValue(CharSequence, IdentifierValue)[Recording]@standard", 381),
            Map.entry("readValue(CharSequence, IdentifierValue)[Recording]@told", 2_074),
            Map.entry("readValue(CharSequence, IdentifierValue)[String]@built", 2_074),
            Map.entry("readValue(CharSequence, IdentifierValue)[String]@standard", 381),
            Map.entry("readValue(CharSequence, IdentifierValue)[String]@told", 2_074),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[Recording]@built", 2_074),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[Recording]@standard", 381),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[Recording]@told", 2_074),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[String]@built", 2_074),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[String]@standard", 381),
            Map.entry("readValue(CharSequence, int, int, IdentifierValue)[String]@told", 2_074),
            Map.entry("tryReadIdentifier(CharSequence)[Recording]@quiet", 2_074),
            Map.entry("tryReadIdentifier(CharSequence)[Recording]@standard", 381),
            Map.entry("tryReadIdentifier(CharSequence)[String]@again", 68),
            Map.entry("tryReadIdentifier(CharSequence)[String]@quiet", 2_074),
            Map.entry("tryReadIdentifier(CharSequence)[String]@standard", 381),
            Map.entry("tryReadIdentifier(CharSequence, int, int)[Recording]@quiet", 2_074),
            Map.entry("tryReadIdentifier(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("tryReadIdentifier(CharSequence, int, int)[String]@quiet", 2_074),
            Map.entry("tryReadIdentifier(CharSequence, int, int)[String]@standard", 381),
            Map.entry("tryReadString(CharSequence)[Recording]@quiet", 2_074),
            Map.entry("tryReadString(CharSequence)[Recording]@standard", 381),
            Map.entry("tryReadString(CharSequence)[String]@quiet", 2_074),
            Map.entry("tryReadString(CharSequence)[String]@standard", 381),
            Map.entry("tryReadString(CharSequence, int, int)[Recording]@quiet", 2_074),
            Map.entry("tryReadString(CharSequence, int, int)[Recording]@standard", 381),
            Map.entry("tryReadString(CharSequence, int, int)[String]@quiet", 2_074),
            Map.entry("tryReadString(CharSequence, int, int)[String]@standard", 381),
            Map.entry("tryReadValue(CharSequence, IdentifierValue)[Recording]@quiet", 2_074),
            Map.entry("tryReadValue(CharSequence, IdentifierValue)[Recording]@standard", 381),
            Map.entry("tryReadValue(CharSequence, IdentifierValue)[String]@quiet", 2_074),
            Map.entry("tryReadValue(CharSequence, IdentifierValue)[String]@standard", 381),
            Map.entry("tryReadValue(CharSequence, int, int, IdentifierValue)[Recording]@quiet", 2_074),
            Map.entry("tryReadValue(CharSequence, int, int, IdentifierValue)[Recording]@standard", 381),
            Map.entry("tryReadValue(CharSequence, int, int, IdentifierValue)[String]@quiet", 2_074),
            Map.entry("tryReadValue(CharSequence, int, int, IdentifierValue)[String]@standard", 381),
            Map.entry("write(StringBuilder, String)@built", 2_118),
            Map.entry("write(StringBuilder, String)@standard", 390),
            Map.entry("write(StringBuilder, String)@told", 2_118));

    // About a range of a format's read, each a half that would pair with a lone surrogate at the range's edge.
    static final String BEFORE = "a\uD83D";
    static final String AFTER = "\uDE00a";
    // About a range of a form: a capital, a ligature, a composed and a decomposed letter, each out of some form.
    static final String BEFORE_FORM = "A\uFB01\u00E9e\u0301";
    static final String AFTER_FORM = "e\u0301\u00E9A\uFB01";

    /** The texts about each range read, none of them empty. */
    static final List<String> AROUND = List.of(BEFORE, AFTER, BEFORE_FORM, AFTER_FORM);

    /** What a write's sink holds before the write: a refused write leaves it so, and an accepted one appends to it. */
    static final String SINK = "ab";

    private static final List<String> HOSTS = List.of("String", "Recording");

    @TestFactory
    List<DynamicTest> everyCaseOfTheHubsSuiteHolds() {
        return tests(HubSuite.casesDirectory(HUB), COUNTS, COUNTED, AGAIN, ASKED, HubVectorsTest::judge);
    }

    // ---- The entry point ----

    /**
     * The suite's tests, of the suite in {@code cases}, each case judged by {@code judge}, and last tests holding the
     * README's own sections to the reader's, the count of each entry point asked over the suite to {@code asked} where
     * it is given, and the reader's tallies to the figures given: the cases judged through the reader's own faults to
     * the cases run, the cases whose count was compared to {@code counted}, and the values written again to
     * {@code again}. The reader's own tests give it a planted suite and a judge of their own.
     */
    static List<DynamicTest> tests(Path cases, Counts counts, int counted, int again, Map<String, Integer> asked,
                                   Judge judge) {
        Tally.reset();
        Entries.reset();
        List<DynamicTest> tests = new ArrayList<>(HubSuite.tests(cases, HUB, FORMATS, HubVectorsTest::marks, LACKS,
                counts, judge));
        tests.add(DynamicTest.dynamicTest("the README's own sections", () -> {
            List<String> faults = readme(read(cases.resolve("README.md")));
            assertEquals(List.of(), faults, String.join("\n", faults));
        }));
        if (asked != null) {
            tests.add(DynamicTest.dynamicTest("the entry points asked", () -> asked(asked)));
        }
        tests.add(DynamicTest.dynamicTest("the reader's own tallies", () -> {
            assertEquals(counts.run(), Tally.judged(),
                    "fault of the reader: the cases judged through the reader's own faults, against the cases run");
            assertEquals(counted, Tally.compared(),
                    "fault of the reader: the cases whose count was compared, against the suite's at the pin");
            assertEquals(again, Tally.again(),
                    "fault of the reader: the values written again, against the suite's at the pin");
        }));
        return tests;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Holds each entry point's count over the suite to {@code expected}: every one asked, each as often. */
    static void asked(Map<String, Integer> expected) {
        assertEquals(new TreeMap<>(expected), new TreeMap<>(Entries.counted()), "fault of the reader: the count of"
                + " each entry point asked over the suite, against the suite's at the pin");
        Set<String> every = new TreeSet<>(Entries.NAMES);
        every.addAll(Entries.FORMS);
        assertEquals(every, Entries.bases(expected.keySet()), "fault of the reader: an entry point never asked");
    }

    /** The tallies of the reader over the suite the entry point last began. */
    static final class Tally {
        private static int judged;
        private static int compared;
        private static int again;

        private Tally() {
        }

        static synchronized void reset() {
            judged = 0;
            compared = 0;
            again = 0;
        }

        static synchronized void add(Judging j) {
            judged++;
            compared += j.compared ? 1 : 0;
            again += j.again ? 1 : 0;
        }

        static synchronized int judged() {
            return judged;
        }

        static synchronized int compared() {
            return compared;
        }

        static synchronized int again() {
            return again;
        }
    }

    /** The capability of the hub's own a case marks: {@code joiners}, as the README's The capabilities states it. */
    static List<String> marks(Case c) {
        if (c.input() == null || c.input().indexOf('\u200C') < 0 && c.input().indexOf('\u200D') < 0) {
            return List.of();
        }
        Object base = c.option("continue_base");
        boolean continues = base == null || base.equals("XID") || base.equals("ID");
        return continues && !"NFKC_CASEFOLD".equals(c.option("normalization")) ? List.of("joiners") : List.of();
    }

    // ---- The README's own sections ----

    private static final Pattern ROW = Pattern.compile("(?m)^\\| `([A-Za-z_]+)` \\|(.*)\\|\\s*$");

    /** The text of the README's section under {@code ## heading}, or null where it has none. */
    private static String section(String readme, String heading) {
        int from = readme.indexOf("\n## " + heading + "\n");
        if (from < 0) {
            return null;
        }
        int to = readme.indexOf("\n## ", from + 1);
        return readme.substring(from, to < 0 ? readme.length() : to);
    }

    /** The cells of a row of {@code table} whose first cell is {@code first} in backquotes, or null. */
    private static List<String> row(String table, String first) {
        for (Matcher m = ROW.matcher(table); m.find(); ) {
            if (m.group(1).equals(first)) {
                return Stream.of(m.group(2).split("\\|")).map(String::strip).toList();
            }
        }
        return null;
    }

    private static Long figure(String cell) {
        String digits = cell.replace(",", "");
        return digits.matches("[0-9]+") ? Long.valueOf(digits) : null;
    }

    /**
     * Where the README's own sections part from this reader: its writer's reasons and writer's options, which are none,
     * by its one sentence of each; its limits and their bounds; the default and the ceiling of {@code max_length}; and
     * the defaults of the two lengths in its table of options.
     */
    static List<String> readme(String readme) {
        List<String> faults = new ArrayList<>();
        for (String[] none : List.of(
                new String[] {"The writer's reasons", "No format of this library has a writer's reason."},
                new String[] {"The writer's options", "No option of this library is a writer's."})) {
            String text = section(readme, none[0]);
            if (text == null) {
                faults.add("fault of the suite: its README has no section " + none[0]);
            } else if (!text.contains("\n" + none[1] + "\n") || ROW.matcher(text).find()) {
                faults.add("fault of the suite or of the reader: the README's " + none[0] + " are not \"" + none[1]
                        + "\", and the reader's are none");
            }
        }
        Format identifier = FORMATS.get("identifier");
        if (!identifier.writerReasons().isEmpty() || !identifier.writerOptions().isEmpty()) {
            faults.add("fault of the reader: it declares a writer's reason or option, and the README none");
        }
        String limits = section(readme, "The limits");
        if (limits == null) {
            faults.add("fault of the suite: its README has no section The limits");
        } else {
            Map<String, Long> listed = new TreeMap<>();
            for (Matcher m = ROW.matcher(limits); m.find(); ) {
                List<String> cells = Stream.of(m.group(2).split("\\|")).map(String::strip).toList();
                if (cells.size() == 3) {
                    listed.put(m.group(1), figure(cells.get(2)));
                }
            }
            if (!listed.equals(new TreeMap<>(LIMITS))) {
                faults.add("fault of the suite or of the reader: the README's limits are " + listed + ", and the"
                        + " reader's " + new TreeMap<>(LIMITS));
            }
            List<String> ceiling = row(limits, "identifier");
            if (ceiling == null || ceiling.size() != 2 || !DEFAULTS.get("max_length").equals(figure(ceiling.get(0)))
                    || !Long.valueOf(GREATEST).equals(figure(ceiling.get(1)))) {
                faults.add("fault of the suite or of the reader: the README's max_length of identifier is " + ceiling
                        + ", and the reader's default " + DEFAULTS.get("max_length") + " and ceiling " + GREATEST);
            }
        }
        String options = section(readme, "The options");
        for (String length : new TreeSet<>(LENGTHS)) {
            List<String> cells = options == null ? null : row(options, length);
            if (cells == null || cells.size() != 2 || !DEFAULTS.get(length).equals(figure(cells.get(1)))) {
                faults.add("fault of the suite or of the reader: the README's default of " + length + " is "
                        + (cells == null ? "absent" : cells) + ", and the reader's " + DEFAULTS.get(length));
            }
        }
        return faults;
    }

    // ---- A case's judgement, held to the reader's own faults ----

    /** What the judgement of one case found and did: its differences, and whether it compared a count and wrote again. */
    static final class Judging {
        final List<String> differences = new ArrayList<>();
        boolean compared;
        boolean again;
    }

    static List<String> judge(Case c) {
        return judge(c, () -> judgeCase(c));
    }

    /**
     * {@code judgement} of {@code c}, held to every entry point the port has for the case, each as often as the case's
     * shape asks it, and to a count compared wherever the case states one; and counted in the reader's tallies.
     */
    static List<String> judge(Case c, Supplier<Judging> judgement) {
        Entries.begin();
        Judging j;
        Map<String, Integer> asked;
        try {
            j = judgement.get();
        } finally {
            asked = Entries.end();
        }
        List<String> differences = new ArrayList<>(j.differences);
        Map<String, Integer> required = required(c, j.again);
        Set<String> names = new TreeSet<>(required.keySet());
        names.addAll(asked.keySet());
        for (String name : names) {
            int times = asked.getOrDefault(name, 0);
            int wanted = required.getOrDefault(name, 0);
            if (times != wanted) {
                differences.add("fault of the reader: it asked " + name + " " + times + " times, where the case's shape"
                        + " asks it " + wanted);
            }
        }
        if (c.refused() != null && c.refused().count() != null && !j.compared) {
            differences.add("fault of the reader: the case states a count, which was never compared");
        }
        Tally.add(j);
        return differences;
    }

    private static final List<String> RAISING = List.of("readIdentifier", "readString", "readValue");
    private static final List<String> QUIET = List.of("tryReadIdentifier", "tryReadString", "tryReadValue", "isValid",
            "isWritable");

    /** The name {@link Entries} counts of {@code method}, whole or of a range, of a text of {@code host}, at a site. */
    static String name(String method, boolean ranged, String host, String site) {
        boolean value = method.endsWith("Value");
        String parameters = (ranged ? "CharSequence, int, int" : "CharSequence") + (value ? ", IdentifierValue" : "");
        return method + "(" + parameters + ")[" + host + "]@" + site;
    }

    private static final String WRITE = "write(StringBuilder, String)";

    /**
     * How often the case's shape asks each entry point, by the name {@link Entries} counts: of each format it is asked
     * of, every read of its text, whole and of a range, of each host; the write of its text; where it is accepted, each
     * form of its identifier; and where it is refused for a length, the read again of its value, and, where
     * {@code again} says that read gave one, every write of it.
     */
    static Map<String, Integer> required(Case c, boolean again) {
        Map<String, Integer> required = new TreeMap<>();
        if (c.refused() != null && c.refused().options() || c.input() == null) {
            return required;
        }
        boolean plain = c.options() == null;
        List<String> raising = plain ? List.of("built", "told", "standard") : List.of("built", "told");
        List<String> quiet = plain ? List.of("quiet", "standard") : List.of("quiet");
        for (String host : HOSTS) {
            for (boolean ranged : new boolean[] {false, true}) {
                for (String site : raising) {
                    RAISING.forEach(m -> required.merge(name(m, ranged, host, site), 1, Integer::sum));
                }
                for (String site : quiet) {
                    QUIET.forEach(m -> required.merge(name(m, ranged, host, site), 1, Integer::sum));
                }
            }
        }
        raising.forEach(site -> required.merge(WRITE + "@" + site, 1, Integer::sum));
        if (c.accepted() != null) {
            required.merge("Normalization.apply(String)@form", 1, Integer::sum);
            required.merge("Normalization.isNormalized(CharSequence)[String]@form", 1, Integer::sum);
            for (String host : HOSTS) {
                required.merge("Normalization.apply(CharSequence, int, int)[" + host + "]@form", 2, Integer::sum);
                required.merge("Normalization.isNormalized(CharSequence)[" + host + "]@form", 1, Integer::sum);
                required.merge("Normalization.isNormalized(CharSequence, int, int)[" + host + "]@form", 1,
                        Integer::sum);
            }
        }
        if (c.refused() != null && c.refused().constraint() != null) {
            required.merge(name("tryReadIdentifier", false, "String", "again"), 1, Integer::sum);
            if (again) {
                raising.forEach(site -> required.merge(WRITE + "@" + site, 1, Integer::sum));
                quiet.forEach(site -> required.merge(name("isWritable", false, "String", site), 1, Integer::sum));
            }
        }
        return required;
    }

    // ---- What one case is asked ----

    static Judging judgeCase(Case c) {
        Judging j = new Judging();
        IdentifierFormat built;
        try {
            built = format(c);
        } catch (IllegalArgumentException e) {
            if (c.refused() == null || !c.refused().options()) {
                j.differences.add("no format was made: " + e.getMessage());
            }
            return j;
        }
        if (c.refused() != null && c.refused().options()) {
            j.differences.add("a format was made, and the case refuses its options");
            return j;
        }
        if (c.input() == null) {
            j.differences.add("the case holds no input, and a format reads a text");
            return j;
        }
        Entries.at("built", built);
        Asked asked = asked(built);
        IdentifierFormat told = Entries.at("told", asked.told());
        IdentifierFormat quiet = Entries.at("quiet", asked.quiet());
        raising(c, built, false, j);
        raising(c, told, true, j);
        quiet(c, quiet, j);
        if (c.options() == null) {
            raising(c, IdentifierFormat.STANDARD, false, j);
            quiet(c, IdentifierFormat.STANDARD, j);
        }
        if (c.accepted() != null) {
            forms(c, built.profile().normalization(), j);
        }
        if (c.refused() != null && c.refused().constraint() != null) {
            again(c, built, told, quiet, j);
        }
        return j;
    }

    /**
     * The two formats a case is asked through beside its own: of the same options, one whose refusals are a caller's,
     * and one whose refusals fail where called, for the quiet reads.
     */
    record Asked(IdentifierFormat told, IdentifierFormat quiet) {
    }

    static Asked asked(IdentifierFormat built) {
        return new Asked(telling(Formats.like(built)), quieting(Formats.like(built)));
    }

    /** The format of a case's options, or the refusal of them, which is the profile's or the format's own. */
    static IdentifierFormat format(Case c) {
        IdentifierProfile.Builder profile = Unicode.identifierProfile();
        Long minLength = null;
        Long maxLength = null;
        for (Map.Entry<String, Object> option : (c.options() == null ? Map.<String, Object>of() : c.options())
                .entrySet()) {
            Object value = option.getValue();
            switch (option.getKey()) {
                case "start_base" -> profile.startBase(named(Base.values(), value));
                case "continue_base" -> profile.continueBase(named(Base.values(), value));
                case "start_add" -> profile.startAdd((String) value);
                case "continue_add" -> profile.continueAdd((String) value);
                case "medial" -> profile.medial((String) value);
                case "exclude" -> profile.exclude((String) value);
                case "normalization" -> profile.normalization(named(Normalization.values(), value));
                case "min_length" -> minLength = HubSuite.longValue(value);
                case "max_length" -> maxLength = HubSuite.longValue(value);
                default -> throw new IllegalStateException("the option " + option.getKey() + " is not read");
            }
        }
        IdentifierFormat.Builder format = IdentifierFormat.builder().profile(profile.build());
        if (minLength != null) {
            format.minLength(minLength);
        }
        if (maxLength != null) {
            format.maxLength(maxLength);
        }
        return format.build();
    }

    /** Not {@code valueOf}, whose exception for a name that is none would pass for a refusal of the options. */
    private static <E extends Enum<E>> E named(E[] values, Object name) {
        return Stream.of(values).filter(v -> v.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalStateException("no option is named " + name));
    }

    /** The figure a length of the case is held to: the case's, or the README's default. */
    static long figure(Case c, String length) {
        Object set = c.option(length);
        return set != null ? HubSuite.longValue(set) : DEFAULTS.get(length);
    }

    // ---- Answers ----

    /**
     * An answer in a case's terms: a value read or written, or a refusal of a kind, {@code syntax}, {@code constraint}
     * or {@code limit}, with its name, its index in code points from the start of the text read, its count and its
     * bound, each null where the refusal carries none; and whether a caller's refusal gave it.
     */
    record Answer(String kind, String name, Integer index, Long count, Long bound, boolean told, String value) {

        static Answer of(String value) {
            return new Answer("value", null, null, null, null, false, value);
        }

        @Override
        public String toString() {
            return kind.equals("value") ? "the value " + HubSuite.show(value) : (told ? "told " : "thrown ") + kind
                    + " " + name + (index == null ? "" : " at " + index) + (count == null ? "" : " of the count "
                    + count) + (bound == null ? "" : " against " + bound);
        }
    }

    /** The refusal the case states, as a format of the case's options gives it, thrown or told. */
    static Answer expected(Case c, boolean told) {
        Refusal r = c.refused();
        if (r.reason() != null) {
            Long bound = LIMITS.get(r.reason());
            return new Answer(bound != null ? "limit" : "syntax", r.reason(), r.index(), null, bound, told, null);
        }
        return new Answer("constraint", r.constraint().toUpperCase(Locale.ROOT), null, r.count(),
                figure(c, r.constraint()), told, null);
    }

    /** A refusal, of the library's or of a caller's, as the raw figures a port gives: an index in UTF-16 units. */
    record Raw(String kind, String name, int index, long count, long bound) {

        /**
         * In a case's terms, its index into {@code text} read from {@code from}, in code points: of an index outside
         * the text or inside a character, the UTF-16 index less than -1, never the index of a case.
         */
        Answer answer(String text, int from, boolean told) {
            Integer at = null;
            if (!kind.equals("constraint")) {
                try {
                    at = Case.codePoints(text, index - from);
                } catch (IllegalArgumentException e) {
                    at = -2 - Math.abs(index);
                }
            }
            return new Answer(kind, name, at, kind.equals("constraint") ? count : null, kind.equals("syntax") ? null
                    : bound, told, null);
        }
    }

    /** The library's refusal, as its raw figures; null of anything else. */
    static Raw raw(RuntimeException e) {
        return switch (e) {
            case IdentifierSyntaxException s -> new Raw("syntax", s.rule().name(), s.index(), -1, -1);
            case IdentifierConstraintException c -> new Raw("constraint", c.constraint().name(), -1, c.count(),
                    c.bound());
            case IdentifierLimitException l -> new Raw("limit", l.limit().name(), l.index(), -1, l.bound());
            default -> null;
        };
    }

    /**
     * What a caller's refusal throws, carrying what it was handed: the refusal's figures, the sequence and the range,
     * the format, and of a syntax the value and the index into it.
     */
    static final class Told extends RuntimeException {
        final Raw raw;
        final CharSequence text;
        final int from;
        final int to;
        final IdentifierFormat format;
        final Optional<String> value;
        final int valueIndex;

        Told(Raw raw, CharSequence text, int from, int to, IdentifierFormat format, Optional<String> value,
             int valueIndex) {
            super(null, null, false, false);
            this.raw = raw;
            this.text = text;
            this.from = from;
            this.to = to;
            this.format = format;
            this.value = value;
            this.valueIndex = valueIndex;
        }

        /** This refusal with its index, or its count, one more. */
        Told wrong() {
            Raw other = raw.kind().equals("constraint")
                    ? new Raw(raw.kind(), raw.name(), raw.index(), raw.count() + 1, raw.bound())
                    : new Raw(raw.kind(), raw.name(), raw.index() + 1, raw.count(), raw.bound());
            return new Told(other, text, from, to, format, value, valueIndex);
        }
    }

    /** A caller's refusals, of a read and of a write, each throwing a {@link Told} of what it was handed. */
    private static final class Telling implements ReadRefusal, WriteRefusal {

        @Override
        public RuntimeException syntax(CharSequence text, int from, int to, IdentifierFormat format, Rule rule,
                                       int index, Optional<String> value, int valueIndex) {
            return new Told(new Raw("syntax", rule.name(), index, -1, -1), text, from, to, format, value,
                    valueIndex);
        }

        @Override
        public RuntimeException length(CharSequence text, int from, int to, IdentifierFormat format,
                                       Constraint constraint, long count, long bound) {
            return new Told(new Raw("constraint", constraint.name(), -1, count, bound), text, from, to, format,
                    Optional.empty(), -1);
        }

        @Override
        public RuntimeException limit(CharSequence text, int from, int to, IdentifierFormat format, Limit limit,
                                      long bound, int index) {
            return new Told(new Raw("limit", limit.name(), index, -1, bound), text, from, to, format,
                    Optional.empty(), -1);
        }

        @Override
        public RuntimeException syntax(CharSequence text, IdentifierFormat format, Rule rule, int index,
                                       Optional<String> value, int valueIndex) {
            return new Told(new Raw("syntax", rule.name(), index, -1, -1), text, 0, text.length(), format, value,
                    valueIndex);
        }

        @Override
        public RuntimeException length(IdentifierFormat format, Constraint constraint, long count, long bound) {
            return new Told(new Raw("constraint", constraint.name(), -1, count, bound), null, -1, -1, format,
                    Optional.empty(), -1);
        }

        @Override
        public RuntimeException limit(CharSequence text, IdentifierFormat format, Limit limit, long bound, int index) {
            return new Told(new Raw("limit", limit.name(), index, -1, bound), text, 0, text.length(), format,
                    Optional.empty(), -1);
        }
    }

    private static final Telling TELLING = new Telling();

    /** The format of {@code builder}'s options whose read and write refusals are a caller's, each a {@link Told}. */
    static IdentifierFormat telling(IdentifierFormat.Builder builder) {
        return builder.readRefusal(TELLING).writeRefusal(TELLING).build();
    }

    /** The format of {@code builder}'s options whose refusals fail where called, as a quiet read must never call one. */
    static IdentifierFormat quieting(IdentifierFormat.Builder builder) {
        return builder.readRefusal(NEVER).writeRefusal(NEVER).build();
    }

    /** What a refusal throws that must never be called: a quiet read's. */
    static final class Called extends RuntimeException {
        Called() {
            super("a quiet read called the format's refusal", null, false, false);
        }
    }

    /** Refusals that a quiet read must never call. */
    static final Never NEVER = new Never();

    static final class Never implements ReadRefusal, WriteRefusal {
        @Override
        public RuntimeException syntax(CharSequence t, int f, int to, IdentifierFormat by, Rule r, int i,
                                       Optional<String> v, int vi) {
            return new Called();
        }

        @Override
        public RuntimeException length(CharSequence t, int f, int to, IdentifierFormat by, Constraint c, long n,
                                       long b) {
            return new Called();
        }

        @Override
        public RuntimeException limit(CharSequence t, int f, int to, IdentifierFormat by, Limit l, long b, int i) {
            return new Called();
        }

        @Override
        public RuntimeException syntax(CharSequence t, IdentifierFormat by, Rule r, int i, Optional<String> v,
                                       int vi) {
            return new Called();
        }

        @Override
        public RuntimeException length(IdentifierFormat by, Constraint c, long n, long b) {
            return new Called();
        }

        @Override
        public RuntimeException limit(CharSequence t, IdentifierFormat by, Limit l, long b, int i) {
            return new Called();
        }
    }

    // ---- The sequences a read is given ----

    /**
     * A {@code CharSequence} that is no {@code String}, and records what of it is read: the least and the most index
     * read, by {@code charAt} and {@code subSequence}, and whether the whole was made a {@code String}. A read of a
     * range is held to it by {@link #judge}.
     */
    static final class Recording implements CharSequence {

        private final String text;
        private int least = Integer.MAX_VALUE;
        private int most = -1;
        private boolean whole;

        Recording(String text) {
            this.text = text;
        }

        private void note(int start, int end) {
            if (start < end) {
                least = Math.min(least, start);
                most = Math.max(most, end);
            }
        }

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            note(index, index + 1);
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            note(start, end);
            return text.substring(start, end);
        }

        @Override
        public String toString() {
            whole = true;
            note(0, text.length());
            return text;
        }

        /**
         * The faults of what was read, against the range {@code [from, to)} the call was given: a read outside it, the
         * whole made a {@code String} where the range is not the whole, and a range never read where something of it
         * must be, which {@code unread} excuses.
         */
        void judge(String question, int from, int to, boolean unread, List<String> differences) {
            if (most >= 0 && (least < from || most > to)) {
                differences.add(question + " read [" + least + ", " + most + "), outside its range [" + from + ", "
                        + to + ")");
            }
            if (whole && (from != 0 || to != text.length())) {
                differences.add(question + " made a String of the whole text, of a range [" + from + ", " + to + ")");
            }
            if (most < 0 && from < to && !unread) {
                differences.add(question + " never read its range [" + from + ", " + to + ")");
            }
        }
    }

    /** One text a question is asked of: the sequence, the range, the {@code String} it holds, and its host. */
    record Given(CharSequence text, int from, int to, String string, String host, boolean ranged) {

        /** The text {@code input}, whole or about {@code before} and {@code after}, of {@code host}. */
        static Given of(String input, String host, boolean ranged, String before, String after) {
            String string = ranged ? before + input + after : input;
            int from = ranged ? before.length() : 0;
            CharSequence text = host.equals("String") ? string : new Recording(string);
            return new Given(text, from, from + input.length(), string, host, ranged);
        }

        String label(String method) {
            return method + "(" + host + (ranged ? ", from, to)" : ")");
        }

        /** The faults of what a {@link Recording} read; none of a {@code String}. */
        void judge(String question, boolean unread, List<String> differences) {
            if (text instanceof Recording r) {
                r.judge(question, from, to, unread, differences);
            }
        }
    }

    /** Whether a read may answer of the case without reading its text: a length past the limit is told from its size. */
    private static boolean unread(Case c) {
        return c.refused() != null && "INPUT_LENGTH".equals(c.refused().reason());
    }

    // ---- A raising read, and the write ----

    /**
     * Every raising read of {@code format}, whole and of a range of each host, and the write of the case's text: each
     * held to the case's value or its refusal, thrown where {@code told} is false and a caller's where it is true.
     */
    private static void raising(Case c, IdentifierFormat format, boolean told, Judging j) {
        String input = c.input();
        for (String host : HOSTS) {
            for (boolean ranged : new boolean[] {false, true}) {
                Given g = Given.of(input, host, ranged, BEFORE, AFTER);
                read(c, g, format, told, g.label("readIdentifier"), c.accepted() == null ? null
                        : (String) c.accepted(), () -> g.ranged()
                        ? Entries.readIdentifier(format, g.text(), g.from(), g.to())
                        : Entries.readIdentifier(format, g.text()), j);
                Given s = Given.of(input, host, ranged, BEFORE, AFTER);
                read(c, s, format, told, s.label("readString"), c.accepted() == null ? null : input, () -> s.ranged()
                        ? Entries.readString(format, s.text(), s.from(), s.to())
                        : Entries.readString(format, s.text()), j);
                Given v = Given.of(input, host, ranged, BEFORE, AFTER);
                IdentifierValue<Handed> collect = Handed::new;
                read(c, v, format, told, v.label("readValue"), c.accepted() == null ? null : (String) c.accepted(),
                        () -> {
                            Handed handed = v.ranged() ? Entries.readValue(format, v.text(), v.from(), v.to(), collect)
                                    : Entries.readValue(format, v.text(), collect);
                            handed(v.label("readValue"), v, handed, j.differences);
                            return handed.value();
                        }, j);
            }
        }
        write(c, format, told, input, c.accepted() == null ? expected(c, told) : null, j);
    }

    /** That a value function was handed the very sequence the read was, its range, and nothing else. */
    static void handed(String question, Given g, Handed handed, List<String> differences) {
        if (handed.text() != g.text() || handed.from() != g.from() || handed.to() != g.to()) {
            differences.add(question + " handed its value function [" + handed.from() + ", " + handed.to() + ") of "
                    + (handed.text() == g.text() ? "the text it was given" : "another sequence") + ", not ["
                    + g.from() + ", " + g.to() + ") of the text it was given");
        }
    }

    /**
     * One raising read of {@code g}, held to {@code accepted}, the value the case has it read, or where that is null to
     * the case's refusal; of the kind {@code told} says.
     */
    static void read(Case c, Given g, IdentifierFormat format, boolean told, String question, String accepted,
                     Supplier<String> call, Judging j) {
        Answer expected = accepted != null ? Answer.of(accepted) : expected(c, told);
        Answer answer = answered(c, g, format, told, call, j.differences);
        compare(question, expected, answer, j);
        g.judge(question, unread(c), j.differences);
    }

    /**
     * What a raising call answered: its value, or its refusal in the case's terms. A caller's refusal is held to what it
     * was handed: the very sequence, its range, the format that refused, and of a syntax the value the form made.
     */
    static Answer answered(Case c, Given g, IdentifierFormat format, boolean told, Supplier<String> call,
                           List<String> differences) {
        try {
            return Answer.of(call.get());
        } catch (Told t) {
            boolean write = t.raw.kind().equals("constraint") && t.text == null;
            if (!write && (t.text != g.text() || t.from != g.from() || t.to != g.to())) {
                differences.add("a caller's refusal was handed [" + t.from + ", " + t.to + ") of " + (t.text == g.text()
                        ? "the text read" : "another sequence") + ", not [" + g.from() + ", " + g.to() + ")");
            }
            if (t.format != format) {
                differences.add("a caller's refusal was handed another format than the one that refused");
            }
            if (t.raw.kind().equals("syntax")) {
                syntaxValue(format, g, t, differences);
            }
            return t.raw.answer(g.string().substring(g.from(), g.to()), g.from(), true);
        } catch (IdentifierParserException e) {
            return raw(e).answer(g.string().substring(g.from(), g.to()), g.from(), false);
        }
    }

    /**
     * What a caller's syntax refusal is handed of the value: the form's value exactly where the form changed the text
     * and the refusal is at no lone surrogate, and the index into it where the profile refuses it, which comes back to
     * the index into the text.
     */
    private static void syntaxValue(IdentifierFormat format, Given g, Told t, List<String> differences) {
        Normalization form = format.profile().normalization();
        String text = g.string().substring(g.from(), g.to());
        String formed = form.apply(text);
        int index = t.raw.index();
        boolean lone = lone(g.string(), g.from(), g.to(), index);
        if (t.value.isPresent() != !(formed.equals(text) || lone)) {
            differences.add("a caller's syntax was handed the value " + t.value.map(HubSuite::show).orElse("none")
                    + " where the form " + (formed.equals(text) ? "left" : "changed") + " the text"
                    + (lone ? ", at a lone surrogate" : ""));
        }
        if (t.value.isPresent()) {
            if (!t.value.get().equals(formed)) {
                differences.add("a caller's syntax was handed the value " + HubSuite.show(t.value.get())
                        + ", not the form's");
            }
            int expected = t.raw.name().equals(Rule.EMPTY.name()) ? 0
                    : format.profile().violation(t.value.get()).map(Violation::index).orElse(-2);
            if (t.valueIndex != expected) {
                differences.add("a caller's syntax was handed the index " + t.valueIndex + " into the value, not "
                        + expected);
            }
            if (!t.raw.name().equals(Rule.EMPTY.name())) {
                differences.addAll(WrittenIndexTest.comesBack(form, g.string(), g.from(), g.to(), index,
                        t.valueIndex));
            }
        } else if (t.valueIndex != -1) {
            differences.add("a caller's syntax was handed the index " + t.valueIndex + " into no value");
        }
    }

    private static boolean lone(String text, int start, int end, int index) {
        if (index < start || index >= end) {
            return false;
        }
        char at = text.charAt(index);
        return Character.isHighSurrogate(at) ? !(index + 1 < end && Character.isLowSurrogate(text.charAt(index + 1)))
                : Character.isLowSurrogate(at) && !(index > start && Character.isHighSurrogate(text.charAt(index - 1)));
    }

    /**
     * One comparison of an answer to the expected one, which marks the case's count compared where the expected answer
     * holds one and is compared with it.
     */
    static void compare(String question, Answer expected, Answer answer, Judging j) {
        if (expected.count() != null) {
            j.compared = true;
        }
        if (!expected.equals(answer)) {
            j.differences.add(question + " answered " + answer + ", expected " + expected);
        }
    }

    /**
     * The write of {@code text} into a sink that holds {@link #SINK}: where {@code refused} is null it appends the text
     * as given, and otherwise refuses as {@code refused} says and leaves the sink as it was.
     */
    static void write(Case c, IdentifierFormat format, boolean told, String text, Answer refused, Judging j) {
        StringBuilder sink = new StringBuilder(SINK);
        Given g = new Given(text, 0, text.length(), text, "String", false);
        String question = "write(StringBuilder, " + (text.equals(c.input()) ? "the text" : "the value read again")
                + ")" + (told ? ", told" : "");
        Answer answer = answered(c, g, format, told, () -> {
            Entries.write(format, sink, text);
            return sink.toString();
        }, j.differences);
        if (refused == null) {
            compare(question, Answer.of(SINK + text), answer, j);
        } else {
            compare(question, refused, answer, j);
            if (!sink.toString().equals(SINK)) {
                j.differences.add(question + " refused, and its sink holds " + HubSuite.show(sink.toString())
                        + ", not " + HubSuite.show(SINK) + " as before");
            }
        }
    }

    // ---- A quiet read and a check ----

    /** Every quiet read and check of {@code format}, whole and of a range of each host, none of which may refuse. */
    private static void quiet(Case c, IdentifierFormat format, Judging j) {
        String input = c.input();
        boolean reads = c.accepted() != null;
        for (String host : HOSTS) {
            for (boolean ranged : new boolean[] {false, true}) {
                Given g = Given.of(input, host, ranged, BEFORE, AFTER);
                tried(g.label("tryReadIdentifier"), reads ? Optional.of((String) c.accepted()) : Optional.empty(),
                        () -> g.ranged() ? Entries.tryReadIdentifier(format, g.text(), g.from(), g.to())
                                : Entries.tryReadIdentifier(format, g.text()), j.differences);
                g.judge(g.label("tryReadIdentifier"), unread(c), j.differences);
                Given s = Given.of(input, host, ranged, BEFORE, AFTER);
                tried(s.label("tryReadString"), reads ? Optional.of(input) : Optional.empty(),
                        () -> s.ranged() ? Entries.tryReadString(format, s.text(), s.from(), s.to())
                                : Entries.tryReadString(format, s.text()), j.differences);
                s.judge(s.label("tryReadString"), unread(c), j.differences);
                Given v = Given.of(input, host, ranged, BEFORE, AFTER);
                IdentifierValue<Handed> collect = Handed::new;
                tried(v.label("tryReadValue"), reads ? Optional.of((String) c.accepted()) : Optional.empty(), () -> {
                    Optional<Handed> handed = v.ranged()
                            ? Entries.tryReadValue(format, v.text(), v.from(), v.to(), collect)
                            : Entries.tryReadValue(format, v.text(), collect);
                    handed.ifPresent(h -> handed(v.label("tryReadValue"), v, h, j.differences));
                    return handed.map(Handed::value);
                }, j.differences);
                v.judge(v.label("tryReadValue"), unread(c), j.differences);
                Given i = Given.of(input, host, ranged, BEFORE, AFTER);
                checked(i.label("isValid"), reads, () -> i.ranged() ? Entries.isValid(format, i.text(), i.from(),
                        i.to()) : Entries.isValid(format, i.text()), j.differences);
                i.judge(i.label("isValid"), unread(c), j.differences);
                Given w = Given.of(input, host, ranged, BEFORE, AFTER);
                checked(w.label("isWritable"), reads, () -> w.ranged() ? Entries.isWritable(format, w.text(),
                        w.from(), w.to()) : Entries.isWritable(format, w.text()), j.differences);
                w.judge(w.label("isWritable"), unread(c), j.differences);
            }
        }
    }

    /** A try read, held to {@code expected}; one that calls the format's refusal differs. */
    static void tried(String question, Optional<String> expected, Supplier<Optional<String>> call,
                      List<String> differences) {
        Optional<String> answer;
        try {
            answer = call.get();
        } catch (Called e) {
            differences.add(question + " called the format's refusal");
            return;
        }
        if (!expected.equals(answer)) {
            differences.add(question + " answered " + answer.map(HubSuite::show).orElse("nothing") + ", expected "
                    + expected.map(HubSuite::show).orElse("nothing"));
        }
    }

    /** A check, held to {@code expected}; one that calls the format's refusal differs. */
    static void checked(String question, boolean expected, Supplier<Boolean> call, List<String> differences) {
        boolean answer;
        try {
            answer = call.get();
        } catch (Called e) {
            differences.add(question + " called the format's refusal");
            return;
        }
        if (answer != expected) {
            differences.add(question + " answered " + answer + ", expected " + expected);
        }
    }

    // ---- The forms, of an identifier read ----

    /**
     * Each form of the case's normalization, of its text: the identifier read is the form's value of the text, whole
     * and of a range about texts that would change it were they read, and a whole {@code String} in the form is that
     * string itself; the text is in the form exactly where it is its identifier, and the identifier always is.
     */
    private static void forms(Case c, Normalization form, Judging j) {
        String input = c.input();
        String identifier = (String) c.accepted();
        boolean inForm = identifier.equals(input);
        String applied = Entries.apply(form, input);
        same(form + ".apply(String)", identifier, applied, j.differences);
        if (inForm && applied != input) {
            j.differences.add(form + ".apply(String) answered another instance of a text already in the form");
        }
        checked(form + ".isNormalized(the identifier)", true, () -> Entries.isNormalized(form, identifier),
                j.differences);
        for (String host : HOSTS) {
            Given whole = Given.of(input, host, false, "", "");
            String wholly = Entries.apply(form, whole.text(), 0, input.length());
            same(form + ".apply(" + host + ", 0, length)", identifier, wholly, j.differences);
            if (inForm && whole.text() instanceof String && wholly != input) {
                j.differences.add(form + ".apply(String, 0, length) answered another instance of a whole String"
                        + " already in the form");
            }
            whole.judge(form + ".apply(" + host + ", 0, length)", false, j.differences);
            Given ranged = Given.of(input, host, true, BEFORE_FORM, AFTER_FORM);
            same(form + ".apply(" + host + ", from, to)", identifier, Entries.apply(form, ranged.text(),
                    ranged.from(), ranged.to()), j.differences);
            ranged.judge(form + ".apply(" + host + ", from, to)", false, j.differences);
            Given checkedWhole = Given.of(input, host, false, "", "");
            checked(form + ".isNormalized(" + host + ")", inForm, () -> Entries.isNormalized(form,
                    checkedWhole.text()), j.differences);
            Given checkedRange = Given.of(input, host, true, BEFORE_FORM, AFTER_FORM);
            checked(form + ".isNormalized(" + host + ", from, to)", inForm, () -> Entries.isNormalized(form,
                    checkedRange.text(), checkedRange.from(), checkedRange.to()), j.differences);
            // NONE holds every text in its form, and answers so without reading one.
            checkedRange.judge(form + ".isNormalized(" + host + ", from, to)", form == Normalization.NONE,
                    j.differences);
        }
    }

    static void same(String question, Object expected, Object answer, List<String> differences) {
        if (!Objects.equals(expected, answer)) {
            differences.add(HubSuite.differs(question, expected, answer));
        }
    }

    // ---- A value refused for a length, written again ----

    /**
     * The value of a text refused for a length, read again under the case's options but the two lengths and with a
     * {@code max_length} of 2,048, as the hub's README says; where that read gives one, it is written by every write of
     * the parser of all the case's options, and each refuses it for the case's constraint with the case's count, its
     * sink as it was; and every check of a write answers false.
     */
    private static void again(Case c, IdentifierFormat built, IdentifierFormat told, IdentifierFormat quiet,
                              Judging j) {
        IdentifierFormat relaxed = Entries.at("again", IdentifierFormat.builder().profile(built.profile())
                .maxLength(GREATEST).build());
        Optional<String> value;
        try {
            value = Entries.tryReadIdentifier(relaxed, c.input());
        } catch (Called e) {
            j.differences.add("the read again called a refusal");
            return;
        }
        if (value.isEmpty()) {
            return;
        }
        j.again = true;
        String v = value.get();
        write(c, built, false, v, expected(c, false), j);
        write(c, told, true, v, expected(c, true), j);
        checked("isWritable(the value read again)", false, () -> Entries.isWritable(quiet, v), j.differences);
        if (c.options() == null) {
            write(c, IdentifierFormat.STANDARD, false, v, expected(c, false), j);
            checked("isWritable(the value read again), of the constant", false,
                    () -> Entries.isWritable(IdentifierFormat.STANDARD, v), j.differences);
        }
    }
}
