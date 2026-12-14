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

import java.text.Normalizer;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * A text form a string is put into before it is judged or compared: the four normalization forms of UAX #15, the
 * {@code NFKC_Casefold} mapping, ASCII case folding, or none. {@link #apply} puts text into the form and
 * {@link #isNormalized} tests whether it already is. Every form's {@code apply} returns the input itself when it
 * is, so a caller that normalises before each comparison keeps the one string, and can tell by identity that
 * nothing changed. A form is a function over text and stands wherever one is wanted, as in
 * {@code names.map(Normalization.NFKC_CASEFOLD)}. That function is over a {@code String}, so text in another sequence
 * is put into a form by its {@code toString()}, or by {@link Unicode#nfc}, {@link Unicode#nfkc} or
 * {@link Unicode#nfkcCasefold}.
 */
public enum Normalization implements UnaryOperator<String> {
    /** No form: text is left as written, and every text is in it. */
    NONE,
    /** NFC: canonical composition, so a precomposed and a decomposed spelling are one text. */
    NFC,
    /** NFD: canonical decomposition, each precomposed character as its base and combining marks. */
    NFD,
    /** NFKC: compatibility variants fold to their ordinary forms -- {@code ﬁ} to {@code fi}, full-width to ASCII. */
    NFKC,
    /** NFKD: compatibility decomposition, NFKC's folds with every character left decomposed. */
    NFKD,
    /**
     * {@code toNFKC_Casefold} of the text in NFD, UAX #31 §5's form for names compared without case: NFKC, a full
     * case fold, and the default ignorables removed. Two spellings of one text fold to one string, whatever form
     * each is in. Over ASCII it is lowercasing.
     */
    NFKC_CASEFOLD,
    /**
     * The text as written with U+0041..005A mapped to U+0061..007A and nothing else: the comparison the
     * case-insensitive ASCII naming systems state -- RFC 9110 field names, RFC 3986 §3.1 schemes, RFC 4343 DNS
     * names. A compatibility character is left as it is, so a profile of ASCII letters still refuses a full-width
     * or Kelvin-sign spelling that {@link #NFKC_CASEFOLD} would fold into it. No Unicode normalization runs: text
     * in this form need not be in NFC.
     */
    ASCII_CASEFOLD;

    /** {@code text} in this form: {@code text} itself, the same instance, when it already is. */
    @Override
    public String apply(String text) {
        Objects.requireNonNull(text, "text");
        return switch (this) {
            case NONE -> text;
            case NFC -> Unicode.nfc(text);
            case NFD -> jdk(text, Normalizer.Form.NFD);
            case NFKC -> jdk(text, Normalizer.Form.NFKC);
            case NFKD -> jdk(text, Normalizer.Form.NFKD);
            case NFKC_CASEFOLD -> Unicode.nfkcCasefold(text);
            case ASCII_CASEFOLD -> asciiLowercase(text);
        };
    }

    /**
     * Whether the whole of {@code text} is already in this form, as {@link #isNormalized(CharSequence, int, int)} judges
     * a range. A {@code String} is never copied.
     */
    public boolean isNormalized(CharSequence text) {
        return isNormalized(text, 0, text.length());
    }

    /**
     * Whether {@code text[from, to)} is already in this form. The text must not change during the call. It is read in
     * place and nothing is allocated where the form is told without the JDK's normalizer: always for {@link #NONE} and
     * {@link #ASCII_CASEFOLD}; for {@link #NFC} where no character is at or above U+0300, where the combining marks
     * begin; and for the other forms where every character is ASCII. The normalizer takes a whole {@code String}, so
     * for any other text a range, or a sequence that is not a {@code String}, is copied into one.
     *
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code text}
     */
    public boolean isNormalized(CharSequence text, int from, int to) {
        Objects.checkFromToIndex(from, to, text.length());
        return switch (this) {
            case NONE -> true;
            case NFC -> Nfc.isNormalized(text, from, to);
            case NFD -> jdkIsNormalized(text, from, to, Normalizer.Form.NFD);
            case NFKC -> jdkIsNormalized(text, from, to, Normalizer.Form.NFKC);
            case NFKD -> jdkIsNormalized(text, from, to, Normalizer.Form.NFKD);
            case NFKC_CASEFOLD -> NfkcCasefold.isFolded(text, from, to);
            case ASCII_CASEFOLD -> firstAsciiUppercase(text, from, to) == to;
        };
    }

    /** ASCII is in every form of UAX #15, so only other text is worth a copy. */
    private static boolean jdkIsNormalized(CharSequence text, int from, int to, Normalizer.Form form) {
        for (int i = from; i < to; i++) {
            if (TextRange.charAt(text, i) >= 0x80) {
                return Normalizer.isNormalized(TextRange.string(text, from, to), form);
            }
        }
        return true;
    }

    private static String jdk(String text, Normalizer.Form form) {
        return Normalizer.isNormalized(text, form) ? text : Normalizer.normalize(text, form);
    }

    /** {@code text} with A..Z lowercased, the same instance when it has none. */
    private static String asciiLowercase(String text) {
        int n = text.length();
        int i = firstAsciiUppercase(text, 0, n);
        if (i == n) {
            return text;
        }
        char[] chars = text.toCharArray();
        for (; i < n; i++) {
            if (chars[i] >= 'A' && chars[i] <= 'Z') {
                chars[i] += 'a' - 'A';
            }
        }
        return new String(chars);
    }

    /** The index of the first A..Z of {@code text[from, to)}, or {@code to}. */
    private static int firstAsciiUppercase(CharSequence text, int from, int to) {
        int i = from;
        while (i < to && (TextRange.charAt(text, i) < 'A' || TextRange.charAt(text, i) > 'Z')) {
            i++;
        }
        return i;
    }
}
