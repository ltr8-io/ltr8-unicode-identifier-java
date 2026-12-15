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

import io.ltr8.unicode.units.CodePoints;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link TextRange}'s steps, written again for speed, answer as ltr8-unicode-units' own. */
class TextRangeTest {

    /** Halves that pair, halves that do not, and characters beside them, over every range and index of each text. */
    @Test
    void aStepAnswersAsTheUnitsLibrarysStep() {
        String units = "aé\uD800􏰀\uDFFF𝐀";
        Random random = new Random(55);
        for (int t = 0; t < 20_000; t++) {
            StringBuilder built = new StringBuilder();
            for (int length = random.nextInt(8); length > 0; length--) {
                built.append(units.charAt(random.nextInt(units.length())));
            }
            String text = built.toString();
            for (CharSequence sequence : new CharSequence[] {text, built}) {
                for (int from = 0; from <= text.length(); from++) {
                    for (int to = from; to <= text.length(); to++) {
                        for (int i = from; i < to; i++) {
                            assertEquals(CodePoints.at(sequence, i, to), TextRange.codePointAt(sequence, i, to), text);
                            assertEquals(CodePoints.before(sequence, from, i + 1),
                                    TextRange.codePointBefore(sequence, from, i + 1), text);
                        }
                    }
                }
            }
        }
    }
}
