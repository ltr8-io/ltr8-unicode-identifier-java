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

/** A builder of a format's options, and its figures as an {@code int}. */
final class Formats {

    private Formats() {
    }

    /** The profile {@code format} reads. */
    static IdentifierProfile profile(IdentifierFormat format) {
        return format.profile();
    }

    /** The fewest code points {@code format}'s value may hold. */
    static int minLength(IdentifierFormat format) {
        return Math.toIntExact(format.minLength());
    }

    /** The most code points {@code format}'s value may hold. */
    static int maxLength(IdentifierFormat format) {
        return Math.toIntExact(format.maxLength());
    }

    /** A builder of {@code format}'s options, and of the library's refusals. */
    static IdentifierFormat.Builder like(IdentifierFormat format) {
        return IdentifierFormat.builder().profile(format.profile()).minLength(format.minLength())
                .maxLength(format.maxLength());
    }
}
