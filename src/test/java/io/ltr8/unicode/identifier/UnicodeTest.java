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

import io.ltr8.unicode.identifier.Violation.Rule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.Character.UnicodeScript;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class UnicodeTest {

    @ParameterizedTest
    @EnumSource(UnicodeVersion.class)
    void aVersionHasOneInstance(UnicodeVersion version) {
        assertSame(Unicode.ofVersion(version), Unicode.ofVersion(version));
        assertEquals(version, Unicode.ofVersion(version).version());
    }

    /**
     * Each Java release's character data is one Unicode version, which its {@link Character} documents. A Java
     * newer than these fails here until its version is stated.
     */
    @Test
    void theRuntimeIsTheJdksVersion() {
        int java = Runtime.version().feature();
        UnicodeVersion shipped = switch (java) {
            case 21 -> UnicodeVersion.V15_0;
            case 22, 23 -> UnicodeVersion.V15_1;
            case 24, 25 -> UnicodeVersion.V16_0;
            case 26, 27 -> UnicodeVersion.V17_0;
            case 28 -> UnicodeVersion.V18_0;
            default -> fail("state the Unicode version of Java " + java + "'s character data");
        };
        assertSame(Unicode.ofVersion(shipped), Unicode.runtime());
    }

    /** The newest version carried is 18.0 on every Java, whatever the JDK's own. */
    @Test
    void theLatestIsTheNewestVersionCarried() {
        UnicodeVersion[] carried = UnicodeVersion.values();
        assertSame(Unicode.ofVersion(carried[carried.length - 1]), Unicode.latest());
        assertEquals(UnicodeVersion.V18_0, Unicode.latest().version());
    }

    /** U+0114 LATIN CAPITAL LETTER E WITH BREVE: Allowed in 16.0's {@code IdentifierStatus.txt}, not in 17.0's. */
    @Test
    void aForcedVersionAnswersFromItsOwnIdentifierStatus() {
        assertTrue(Unicode.ofVersion(UnicodeVersion.V16_0).isIdentifierAllowed(0x0114));
        assertFalse(Unicode.ofVersion(UnicodeVersion.V17_0).isIdentifierAllowed(0x0114));
    }

    /** U+0CE6 KANNADA DIGIT ZERO maps to {@code o} in 16.0's {@code confusables.txt} and to {@code O} in 17.0's. */
    @Test
    void aForcedVersionAnswersFromItsOwnConfusables() {
        assertEquals("o", Unicode.ofVersion(UnicodeVersion.V16_0).skeleton("೦"));
        assertEquals("O", Unicode.ofVersion(UnicodeVersion.V17_0).skeleton("೦"));
    }

    /** U+0114 is Allowed in 16.0 and Restricted in 17.0; {@code $} is Restricted in both. */
    @Test
    void aRestrictedCharacterIsOneItsVersionRestrictsAndTheProfileDidNotAdd() {
        IdentifierProfile plain = Unicode.identifierProfile().build();
        IdentifierProfile dollar = Unicode.identifierProfile().startAdd("$").continueAdd("$").build();
        Unicode sixteen = Unicode.ofVersion(UnicodeVersion.V16_0);
        Unicode seventeen = Unicode.ofVersion(UnicodeVersion.V17_0);
        assertTrue(sixteen.restrictedCharacter("a\u0114", plain).isEmpty());
        Violation ligature = seventeen.restrictedCharacter("a\u0114", plain).orElseThrow();
        assertEquals("the character at index 1 is Identifier_Status=Restricted (UTS #39)", ligature.message());
        assertEquals(Rule.RESTRICTED_CHARACTER, ligature.rule());
        assertEquals(1, ligature.index());
        assertEquals(0x0114, ligature.codePoint());
        assertEquals(0x24, sixteen.restrictedCharacter("a$", plain).orElseThrow().codePoint());
        assertTrue(sixteen.restrictedCharacter("a$", dollar).isEmpty());
        assertTrue(sixteen.restrictedCharacter("a\u200Db", plain).isEmpty());
    }

    /**
     * A joiner is permitted where it shapes text: ZWNJ between two dual-joining Arabic letters breaks their cursive
     * connection, and between two Latin letters it renders as nothing.
     */
    @Test
    void aJoinerIsPermittedWhereItShapesText() {
        assertTrue(Unicode.joinerPermitted("\u0628\u200C\u0628", 1));
        assertFalse(Unicode.joinerPermitted("ad\u200Cmin", 2));
        assertEquals(0x200C, Unicode.ZWNJ);
        assertEquals(0x200D, Unicode.ZWJ);
    }

    /**
     * U+02CD MODIFIER LETTER LOW MACRON is not in 15.1's {@code ScriptExtensions.txt}, so its set there is its
     * Script, Common, and is Latn Lisu in 16.0's: scripts every supported Java names.
     */
    @Test
    void aForcedVersionAnswersFromItsOwnScriptExtensions() {
        assertEquals(Set.of(UnicodeScript.COMMON), Unicode.ofVersion(UnicodeVersion.V15_1).scriptExtensions(0x02CD));
        assertEquals(Set.of(UnicodeScript.LATIN, UnicodeScript.LISU),
                Unicode.ofVersion(UnicodeVersion.V16_0).scriptExtensions(0x02CD));
    }

    /** An unlisted code point's set is its Script value, Common, Inherited and Unknown included, built once. */
    @ParameterizedTest
    @EnumSource(UnicodeVersion.class)
    void anUnlistedCodePointHasItsScript(UnicodeVersion version) {
        Unicode unicode = Unicode.ofVersion(version);
        assertEquals(Set.of(UnicodeScript.LATIN), unicode.scriptExtensions('a'));
        assertEquals(Set.of(UnicodeScript.COMMON), unicode.scriptExtensions(' '));
        assertEquals(Set.of(UnicodeScript.INHERITED), unicode.scriptExtensions(0x20D0));
        assertEquals(Set.of(UnicodeScript.UNKNOWN), unicode.scriptExtensions(0x0378));
        assertSame(unicode.scriptExtensions('a'), unicode.scriptExtensions('b'));
    }

    @Test
    void aSetOfScriptsCannotBeChanged() {
        Unicode unicode = Unicode.ofVersion(UnicodeVersion.V16_0);
        for (int cp : new int[] {0x0CE6, 'a', -1}) {
            Set<UnicodeScript> scripts = unicode.scriptExtensions(cp);
            assertThrows(UnsupportedOperationException.class, () -> scripts.add(UnicodeScript.HAN));
            assertThrows(UnsupportedOperationException.class, () -> scripts.clear());
        }
    }

    /**
     * U+12550 is Pcun Xsux in 18.0's {@code ScriptExtensions.txt}. A JDK older than 18.0 has no constant for
     * Proto-Cuneiform, new in that version, so a forced 18.0 answers Cuneiform alone. A JDK of the newest version
     * carried names every script that version does, and has nothing to drop.
     */
    @Test
    void aScriptTheJdkCannotNameIsDropped() {
        assumeFalse(names("Pcun"), "this JDK names every script of the newest version carried");
        assertEquals(Set.of(UnicodeScript.CUNEIFORM),
                Unicode.ofVersion(UnicodeVersion.V18_0).scriptExtensions(0x12550));
    }

    @Test
    void anInstanceNamesItsVersion() {
        assertEquals("Unicode 16.0", Unicode.ofVersion(UnicodeVersion.V16_0).toString());
    }

    /** Whether this JDK's {@link UnicodeScript} has a constant for the script of the four-letter code. */
    private static boolean names(String scriptCode) {
        try {
            UnicodeScript.forName(scriptCode);
            return true;
        } catch (IllegalArgumentException absent) {
            return false;
        }
    }
}
