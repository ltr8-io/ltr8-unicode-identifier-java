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
import io.ltr8.unicode.units.CodePoints;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.CharBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A refusal holds nothing of the text, and is safe to log: a name is often a user's own. Its message states the rule and
 * the index, and no character of the text or of the text its form made, quoted, named by its code point or otherwise,
 * by every path: a format's read's exception and its write's, whole and ranged, of each kind of sequence, a violation
 * and a version.
 */
class RefusalHoldsNothingOfTheTextTest {

    private static final IdentifierProfile PROFILE = Unicode.identifierProfile().medial("-").build();

    /**
     * Texts refused by each rule, in the text and in its form, and for a lone surrogate. Each is made of letters no
     * message holds three of in a row, so that a message holding a piece of one is told from its own words.
     */
    private static final List<String> REFUSED = List.of("", "9QZXW", "QZX!W", "QZ--XW", "QZXW-", "QZ\u200CXW",
            "QZXe\u0301!W", "9e\u0301QZX", "QZXW\uD800", "\u00AD\u00AD\u00AD", "QZXW".repeat(70),
            "QZXW".repeat(2_100), "QZX" + "\u0301".repeat(31));

    @Test
    void noRefusalOfAReadOrAWriteHoldsAPieceOfTheTextOrACause() {
        Set<Rule> rules = EnumSet.noneOf(Rule.class);
        Set<Constraint> constraints = EnumSet.noneOf(Constraint.class);
        Set<Limit> limits = EnumSet.noneOf(Limit.class);
        int refusals = 0;
        IdentifierFormat format = IdentifierFormat.builder().profile(PROFILE).build();
        IdentifierFormat folding = IdentifierFormat.builder().profile(Unicode.identifierProfile().medial("-")
                .normalization(Normalization.NFKC_CASEFOLD).build()).build();
        IdentifierFormat fewest = IdentifierFormat.builder().profile(PROFILE).minLength(30).maxLength(60).build();
        for (String text : REFUSED) {
            // The folding form removes U+200C, and with it the only refusal of a text.
            for (IdentifierFormat each : List.of(format, folding, fewest).stream().filter(p -> !p.isValid(text))
                    .toList()) {
                for (RuntimeException refused : refusals(each, text)) {
                    holdsNothing(text, Formats.profile(each).normalization().apply(text), refused.getMessage());
                    assertNull(refused.getCause(), refused::getMessage);
                    assertEquals(0, refused.getSuppressed().length, refused::getMessage);
                    if (refused instanceof IdentifierSyntaxException syntax) {
                        holdsNothing(text, Formats.profile(each).normalization().apply(text), syntax.detail());
                        rules.add(syntax.rule());
                    } else if (refused instanceof IdentifierLimitException limit) {
                        limits.add(limit.limit());
                    } else {
                        constraints.add(((IdentifierConstraintException) refused).constraint());
                    }
                    refusals++;
                }
            }
        }
        assertEquals(EnumSet.of(Rule.EMPTY, Rule.NOT_START_CHARACTER, Rule.JOINER_OUT_OF_CONTEXT, Rule.MEDIAL_AFTER_MEDIAL,
                Rule.NOT_IDENTIFIER_CHARACTER, Rule.MEDIAL_AT_END), rules);
        assertEquals(EnumSet.allOf(Constraint.class), constraints);
        assertEquals(EnumSet.allOf(Limit.class), limits);
        assertEquals(418, refusals);
    }

    @Test
    void noViolationOrVersionHoldsAPieceOfTheText() {
        List<String> refused = List.of("9QZXW", "QZX!W", "QZ--XW", "QZXW-", "QZ\u200CXW", "QZXe\u0301W", "QZX\u0007W");
        Set<Rule> rules = EnumSet.noneOf(Rule.class);
        for (String text : refused) {
            String larger = "xy" + text + "z";
            int to = 2 + text.length();
            for (Violation violation : Stream.of(PROFILE.violation(text), PROFILE.violation(new StringBuilder(text)),
                    PROFILE.violation(larger, 2, to), PROFILE.violation(new StringBuilder(larger), 2, to),
                    Unicode.runtime().restrictedCharacter(text, PROFILE),
                    Unicode.runtime().restrictedCharacter(larger, 2, to, PROFILE)).flatMap(Optional::stream).toList()) {
                holdsNothing(text, text, violation.message());
                rules.add(violation.rule());
            }
            holdsNothing(text, text, assertThrows(IllegalArgumentException.class, () -> UnicodeVersion.of(text))
                    .getMessage());
        }
        assertEquals(EnumSet.of(Rule.NOT_NORMALIZED, Rule.NOT_START_CHARACTER, Rule.JOINER_OUT_OF_CONTEXT,
                Rule.MEDIAL_AFTER_MEDIAL, Rule.NOT_IDENTIFIER_CHARACTER, Rule.MEDIAL_AT_END, Rule.RESTRICTED_CHARACTER),
                rules);
    }

    /** What a caller reads of a refusal is its rule, its index, and words that hold none of the text. */
    @Test
    void noAccessorOfARefusalAnswersTheText() {
        assertEquals(Set.of("rule", "index", "detail"), accessors(IdentifierSyntaxException.class));
        assertEquals(Set.of("constraint", "bound", "count"), accessors(IdentifierConstraintException.class));
        assertEquals(Set.of(), accessors(IdentifierParserException.class));
        assertEquals(Set.of("limit", "bound", "index"), accessors(IdentifierLimitException.class));
    }

    @Test
    void aMessageStatesTheRuleAndTheIndexAlone() {
        IdentifierFormat format = IdentifierFormat.builder().profile(PROFILE).build();
        assertEquals("the text has a character at index 0 that cannot start an identifier",
                message(() -> format.readIdentifier("9QZXW")));
        assertEquals("the text has a character at index 5 that cannot appear in an identifier",
                message(() -> format.readIdentifier("xyQZX!Wz", 2, 7)));
        assertEquals("the text has a character at index 5 that cannot appear in an identifier",
                message(() -> format.readIdentifier("QZXe\u0301!W")));
        assertEquals("the text, in the profile's form, is longer than the format's maxLength, 256 code points",
                message(() -> format.readIdentifier("QZXW".repeat(70))));
        assertEquals("the text is longer than 8192 code points, the most a format reads, from index 8192",
                message(() -> format.readIdentifier("QZXW".repeat(2_100))));
        assertEquals("the text has more than 30 marks in a row, the most a format puts in a form, from index 1",
                message(() -> format.readIdentifier("Q" + "\u0301".repeat(31))));
        assertEquals("the character at index 2 cannot appear in an identifier",
                PROFILE.violation("QZ!XW").orElseThrow().message());
        assertEquals("the text is not in NFC form", PROFILE.violation("QZXe\u0301W").orElseThrow().message());
    }

    private static String message(Executable read) {
        return assertThrows(RuntimeException.class, read).getMessage();
    }

    /** No three characters of {@code text} or of {@code form} in a row, and no code point of either by its name. */
    private static void holdsNothing(String text, String form, String message) {
        for (String of : List.of(text, form)) {
            for (int i = 0; i + 3 <= of.length(); i++) {
                String piece = of.substring(i, i + 3);
                assertFalse(message.contains(piece), () -> "\"" + message + "\" holds a piece of " + of.codePoints()
                        .mapToObj(CodePoints::name).toList());
            }
            of.codePoints().forEach(cp -> assertFalse(message.contains(CodePoints.name(cp)),
                    () -> "\"" + message + "\" names " + CodePoints.name(cp)));
        }
    }

    private static Set<String> accessors(Class<?> type) {
        return Stream.of(type.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers()))
                .map(Method::getName).collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * {@code text} refused by every way in: whole and ranged, of three kinds of sequence, each read and the write, the
     * library's refusals given and by default.
     */
    private static List<RuntimeException> refusals(IdentifierFormat format, String text) {
        String larger = "xy" + text + "z";
        int to = 2 + text.length();
        IdentifierValue<String> asItIs = (t, from, end, value) -> value;
        IdentifierFormat given = Formats.like(format).readRefusal(ReadRefusal.throwing())
                .writeRefusal(WriteRefusal.throwing()).build();
        List<RuntimeException> refused = new ArrayList<>();
        for (Executable read : List.<Executable>of(
                () -> format.readIdentifier(text),
                () -> format.readIdentifier(new StringBuilder(text)),
                () -> format.readIdentifier(CharBuffer.wrap(text)),
                () -> format.readIdentifier(larger, 2, to),
                () -> format.readIdentifier(new StringBuilder(larger), 2, to),
                () -> format.readString(new StringBuilder(text)),
                () -> format.readString(larger, 2, to),
                () -> format.readValue(new StringBuilder(larger), 2, to, asItIs),
                () -> format.write(new StringBuilder(), text),
                () -> given.readValue(text, asItIs),
                () -> given.write(new StringBuilder(), text))) {
            refused.add(assertThrows(RuntimeException.class, read, () -> text + " was not refused"));
        }
        return refused;
    }
}
