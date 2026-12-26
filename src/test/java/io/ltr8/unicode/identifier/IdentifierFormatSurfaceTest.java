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

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link IdentifierFormat}'s members, by the family's rule: {@code readIdentifier} for the identifier, the one type the
 * library answers, which is a {@code String} as {@code readString}, the text as given, is too; {@code readValue} for a
 * caller's value function, given at the read; {@code tryRead} of each, {@code isValid}, and {@code write} of a
 * {@code String}, the one write, since an identifier has no parts. No read of octets: the library reads none. A builder
 * states the options and the two refusals, and nothing else; a refusal answers the exception to throw, and has no
 * default and no factory of functions.
 */
class IdentifierFormatSurfaceTest {

    static Set<String> publicMembers(Class<?> type) {
        Set<String> members = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && !method.isSynthetic() && !method.isBridge()) {
                StringJoiner parameters = new StringJoiner(",", method.getName() + "(", ")");
                for (Class<?> parameter : method.getParameterTypes()) {
                    parameters.add(parameter.getSimpleName());
                }
                members.add(parameters.toString());
            }
        }
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                members.add("new " + constructor);
            }
        }
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers())) {
                members.add("field " + field.getName());
            }
        }
        return members;
    }

    @Test
    void theFormatHasExactlyTheMembersTheRuleNames() {
        Set<String> expected = new TreeSet<>();
        for (String read : List.of("readIdentifier", "readString", "tryReadIdentifier", "tryReadString", "isValid")) {
            expected.add(read + "(CharSequence)");
            expected.add(read + "(CharSequence,int,int)");
        }
        for (String read : List.of("readValue", "tryReadValue")) {
            expected.add(read + "(CharSequence,IdentifierValue)");
            expected.add(read + "(CharSequence,int,int,IdentifierValue)");
        }
        expected.addAll(Set.of("field STANDARD", "builder()", "profile()", "minLength()", "maxLength()",
                "write(StringBuilder,String)"));
        assertEquals(expected, publicMembers(IdentifierFormat.class));
        assertEquals(Set.of("profile(IdentifierProfile)", "minLength(int)", "maxLength(int)", "readRefusal(ReadRefusal)",
                "writeRefusal(WriteRefusal)", "build()"), publicMembers(IdentifierFormat.Builder.class));
        assertEquals(Set.of("syntax(CharSequence,int,int,Rule,int,Optional,int)",
                "constraint(CharSequence,int,int,Constraint,int)", "limit(CharSequence,int,int,Limit,int,int)",
                "throwing()", "detail(Rule,int)"), publicMembers(ReadRefusal.class));
        assertEquals(Set.of("syntax(CharSequence,Rule,int,Optional,int)", "constraint(CharSequence,Constraint,int)",
                "limit(CharSequence,Limit,int,int)", "throwing()"), publicMembers(WriteRefusal.class));
        assertEquals(Set.of("of(CharSequence,int,int,String)"), publicMembers(IdentifierValue.class));
    }

    /**
     * A format is final, made by its builder alone, and holds no host type in its own; each refusal answers an
     * exception, has no default method, and is no functional interface, so that a caller answers each kind itself.
     */
    @Test
    void theFormatIsFinalAndItsRefusalsAnswerAnException() {
        assertTrue(Modifier.isFinal(IdentifierFormat.class.getModifiers()));
        assertEquals(0, IdentifierFormat.class.getTypeParameters().length);
        assertEquals(0, IdentifierFormat.Builder.class.getTypeParameters().length);
        assertTrue(Modifier.isFinal(IdentifierFormat.Builder.class.getModifiers())
                && Modifier.isStatic(IdentifierFormat.Builder.class.getModifiers()));
        for (Class<?> type : List.of(IdentifierFormat.class, IdentifierFormat.Builder.class)) {
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                assertTrue(Modifier.isPrivate(constructor.getModifiers()), constructor::toString);
            }
        }
        for (Class<?> refusal : List.of(ReadRefusal.class, WriteRefusal.class)) {
            assertTrue(refusal.isInterface() && !refusal.isAnnotationPresent(FunctionalInterface.class));
            assertEquals(0, refusal.getTypeParameters().length, refusal::getName);
            assertEquals(0, refusal.getDeclaredClasses().length, refusal::getName);
            for (Method method : refusal.getDeclaredMethods()) {
                assertFalse(method.isDefault(), method::toString);
                if (!Modifier.isStatic(method.getModifiers())) {
                    assertEquals(RuntimeException.class, method.getReturnType(), method::toString);
                }
            }
        }
    }
}
