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
import io.ltr8.unicode.identifier.IdentifierLimitException.Limit;

import java.util.Optional;

/**
 * What a write of an {@link IdentifierFormat} throws in place of a text it refuses: the format is built with one, by
 * {@link IdentifierFormat.Builder#writeRefusal}, and throws what it answers. A write refuses where the format's read
 * would refuse the text, for the same reason at the same index, and each method is given the text that was refused,
 * whose every index is into it from its start, and the format that refused it. Each answers the exception to throw,
 * which must not be null; it is called only where a write refuses, and the sink is then as it was. No method has a
 * default.
 *
 * <p>A write of an identifier is of text already, so each method is handed the caller's own {@code String}, the same
 * reference, and nothing is spelled or copied to hand it over: a refused write allocates what judging the text does,
 * as a refused read of it does. A text a write is asked for is at most 8,192 code points where it reaches
 * {@link #syntax} or {@link #length}, since a longer one is refused as {@link #limit} before anything else. The three
 * methods are the read's three kinds, for the same uses: a write refuses what a read refuses, for the same reason at
 * the same index, so that one caller's words serve both.
 */
public interface WriteRefusal {

    /**
     * The exception for {@code text}, which is no identifier of the format's profile: as
     * {@link ReadRefusal#syntax}, of the whole of {@code text}.
     */
    RuntimeException syntax(CharSequence text, IdentifierFormat format, Violation.Rule rule, int index,
                            Optional<String> value, int valueIndex);

    /** The exception for {@code text}, whose value has a length the format declines: as {@link ReadRefusal#length}. */
    RuntimeException length(CharSequence text, IdentifierFormat format, Constraint constraint, long count,
                            long bound);

    /** The exception for {@code text}, which passes a limit no option moves: as {@link ReadRefusal#limit}. */
    RuntimeException limit(CharSequence text, IdentifierFormat format, Limit limit, long bound, int index);

    /**
     * The refusal a format writes with where it is given none: what {@link ReadRefusal#throwing()} throws for the same
     * text, holding nothing of it.
     */
    static WriteRefusal throwing() {
        return ThrowingRefusals.INSTANCE;
    }
}
