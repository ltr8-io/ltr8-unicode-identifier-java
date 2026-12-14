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

import io.ltr8.unicode.identifier.data.CoreProperties;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Unicode's {@code toNFKC_Casefold} over the text in NFD (The Unicode Standard §3.13, D147; UAX #31 §5's form for
 * identifiers compared without case): the text decomposed, each character mapped to its {@code NFKC_Casefold} value,
 * then the whole put into NFC.
 *
 * <p><b>The decomposition comes first, or two spellings of one text fold apart.</b> U+0345 COMBINING GREEK
 * YPOGEGRAMMENI is a mark that folds to a letter, so where it stands among the marks decides what composes with
 * what, and text not in a normalization form may hold it out of canonical order: alpha, ypogegrammeni, acute
 * folds to alpha and iota-with-acute where the same text in NFC folds to alpha-with-acute and iota.
 *
 * <p><b>The per-character value is derived from the JDK's own data</b> rather than carried as a table: NFKD,
 * then a full case fold, then the default ignorable code points removed, then NFKC, repeated until the text
 * stops changing. A fold that settles takes at most two changing passes -- {@code ẞ} lowercases to {@code ß},
 * which only the second pass folds to {@code ss}. The full case fold is {@code toUpperCase} then
 * {@code toLowerCase} under {@link Locale#ROOT}, which differs from {@code CaseFolding.txt}'s C and F mappings
 * in exactly three places, each handled here: dotless {@code ı} folds to itself, the Cherokee letters fold to
 * their uppercase forms, and U+13F8..13FD fold onto U+13F0..13F5.
 *
 * <p>{@code UcdTablesTest} holds it to {@code DerivedNormalizationProps.txt}'s {@code NFKC_CF} property over every
 * code point, and {@link #isDefaultIgnorable} to {@code DerivedCoreProperties.txt}'s
 * {@code Default_Ignorable_Code_Point}.
 */
final class NfkcCasefold {

    private NfkcCasefold() {
    }

    /**
     * {@code toNFKC_Casefold(NFD(text))}, which is {@code text} itself when it is folded already. ASCII text is
     * lowercased in place of the general path.
     */
    static String apply(String text) {
        int n = text.length();
        boolean ascii = true;
        boolean upper = false;
        for (int i = 0; i < n; i++) {
            char c = TextRange.charAt(text, i);
            if (c >= 0x80) {
                ascii = false;
                break;
            }
            upper |= c >= 'A' && c <= 'Z';
        }
        if (ascii) {
            return upper ? text.toLowerCase(Locale.ROOT) : text;
        }
        StringBuilder mapped = new StringBuilder(n);
        Normalizer.normalize(text, Normalizer.Form.NFD).codePoints().forEach(cp -> mapped.append(map(cp)));
        String folded = Normalizer.normalize(mapped, Normalizer.Form.NFC);
        // Every form answers text already in it with that text, so a caller can tell by identity that nothing changed.
        return folded.equals(text) ? text : folded;
    }

    /** Whether {@code text[from, to)} is already its own {@code toNFKC_Casefold}, in which no {@code A..Z} is left. */
    static boolean isFolded(CharSequence text, int from, int to) {
        for (int i = from; i < to; i++) {
            char c = TextRange.charAt(text, i);
            if (c >= 0x80) {
                String range = TextRange.string(text, from, to);
                return apply(range).equals(range);
            }
            if (c >= 'A' && c <= 'Z') {
                return false;
            }
        }
        return true;
    }

    /** One code point's {@code NFKC_Casefold} value. */
    private static String map(int cp) {
        String s = Character.toString(cp);
        while (true) {
            String next = Normalizer.normalize(
                    withoutIgnorables(fold(Normalizer.normalize(s, Normalizer.Form.NFKD))), Normalizer.Form.NFKC);
            if (next.equals(s)) {
                return s;
            }
            s = next;
        }
    }

    /** {@code CaseFolding.txt}'s full fold (statuses C and F) of {@code s}; see the class comment. */
    private static String fold(String s) {
        StringBuilder out = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> {
            if (cp == 0x0131 || (cp >= 0x13A0 && cp <= 0x13F5)) {
                out.appendCodePoint(cp);
            } else if (cp >= 0x13F8 && cp <= 0x13FD) {
                out.appendCodePoint(cp - 8);
            } else if (cp >= 0xAB70 && cp <= 0xABBF) {
                out.appendCodePoint(cp - 0xAB70 + 0x13A0);
            } else {
                out.append(Character.toString(cp).toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT));
            }
        });
        return out.toString();
    }

    private static String withoutIgnorables(String s) {
        StringBuilder out = new StringBuilder(s.length());
        s.codePoints().filter(cp -> !isDefaultIgnorable(cp)).forEach(out::appendCodePoint);
        return out.toString();
    }

    /** {@code Default_Ignorable_Code_Point}, which {@code NFKC_Casefold} removes. */
    static boolean isDefaultIgnorable(int cp) {
        return CoreProperties.DEFAULT_IGNORABLE.contains(cp);
    }
}
