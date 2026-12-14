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

/**
 * Makes the value of a text a parse reads, so that the caller decides what is built: given to
 * {@link IdentifierParser#parse(CharSequence, IdentifierValue, IdentifierRefusal)}, or bound once by
 * {@link IdentifierParser#reader}. A rule of the caller's own, a pattern or a list of names, is judged here, over the
 * normalized value, and broken by throwing or by answering what the caller takes for a refusal.
 *
 * <p>A parse calls it once for a text it reads, after everything else is judged, and never for a text it refuses.
 * Whatever it returns or throws is the parse's. A function that captures nothing and builds nothing adds nothing to what
 * {@link IdentifierParser#parse(CharSequence)} allocates.
 *
 * @param <T> the value the parse returns
 */
@FunctionalInterface
public interface IdentifierValue<T> {

    /**
     * The value of the identifier that {@code text[from, to)} is. What it returns, null included, is the parse's result.
     *
     * @param text  the sequence the parse was given, which must not be retained past the call
     * @param value the identifier in the profile's form, as {@link IdentifierParser#parse(CharSequence)} answers it
     */
    T of(CharSequence text, int from, int to, String value);
}
