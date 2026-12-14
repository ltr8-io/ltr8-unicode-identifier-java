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

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Utf8LengthTest {

    /** Characters of one byte to four, at the edges between them, and halves that meet as a pair or not. */
    private static final String UNITS = "a\u007F\u0080\u07FF\u0800\u4E00\uD7FF\uD800\uDBFF\uDC00\uDFFF\uE000\uFFFF";

    @Test
    void aRangeIsComparedWithEachLimitByItsBytes() {
        Random random = new Random(5);
        for (int t = 0; t < 200_000; t++) {
            StringBuilder text = new StringBuilder();
            for (int length = random.nextInt(12); length > 0; length--) {
                text.append(UNITS.charAt(random.nextInt(UNITS.length())));
            }
            int from = random.nextInt(text.length() + 1);
            int to = from + random.nextInt(text.length() - from + 1);
            int bytes = text.substring(from, to).codePoints()
                    .map(cp -> cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4).sum();
            int limit = random.nextInt(40);
            assertEquals(bytes > limit, Utf8Length.isLongerThan(text, from, to, limit));
            assertEquals(bytes < limit, Utf8Length.isShorterThan(text, from, to, limit));
        }
    }

    @Test
    void theEdgeOfALimitIsWithinIt() {
        for (String character : new String[] {"a", "\u05D0", "\u4E00", "\uD800\uDC00", "\uD800"}) {
            int each = character.equals("\uD800") ? 3 : character.codePointAt(0) < 0x80 ? 1
                    : character.length() == 2 ? 4 : character.equals("\u05D0") ? 2 : 3;
            String text = character.repeat(100);
            assertFalse(Utf8Length.isLongerThan(text, 0, text.length(), 100 * each));
            assertTrue(Utf8Length.isLongerThan(text, 0, text.length(), 100 * each - 1));
            assertFalse(Utf8Length.isShorterThan(text, 0, text.length(), 100 * each));
            assertTrue(Utf8Length.isShorterThan(text, 0, text.length(), 100 * each + 1));
        }
    }

    /** The unit before the surrogates is not the high half of a pair, nor the one after them the low half. */
    @Test
    void aSurrogateBesideItsNeighboursCountsThree() {
        for (String text : new String[] {"\uD7FF\uDC00", "\uD800\uE000", "\uDC00\uD800"}) {
            assertFalse(Utf8Length.isLongerThan(text, 0, 2, 6));
            assertTrue(Utf8Length.isLongerThan(text, 0, 2, 5));
            assertFalse(Utf8Length.isShorterThan(text, 0, 2, 6));
            assertTrue(Utf8Length.isShorterThan(text, 0, 2, 7));
        }
    }
}
