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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link IdentifierFormat}'s members, by the family's rule: {@code readIdentifier} for the identifier, the one type the
 * library answers, which is a {@code String} as {@code readString}, the text as given, is too; {@code readValue} for a
 * caller's value function, given at the read; {@code tryRead} of each, {@code isValid}, {@code isWritable}, the check
 * of a write that every format of the family has, and {@code write} of a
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
        for (String read : List.of("readIdentifier", "readString", "tryReadIdentifier", "tryReadString", "isValid",
                "isWritable")) {
            expected.add(read + "(CharSequence)");
            expected.add(read + "(CharSequence,int,int)");
        }
        for (String read : List.of("readValue", "tryReadValue")) {
            expected.add(read + "(CharSequence,IdentifierValue)");
            expected.add(read + "(CharSequence,int,int,IdentifierValue)");
        }
        expected.addAll(Set.of("field STANDARD", "builder()", "profile()", "minLength()", "maxLength()",
                "maxLengthCeiling()", "write(StringBuilder,String)"));
        assertEquals(expected, publicMembers(IdentifierFormat.class));
        assertEquals(Set.of("profile(IdentifierProfile)", "minLength(long)", "maxLength(long)", "readRefusal(ReadRefusal)",
                "writeRefusal(WriteRefusal)", "build()"), publicMembers(IdentifierFormat.Builder.class));
        assertEquals(Set.of("syntax(CharSequence,int,int,IdentifierFormat,Rule,int,Optional,int)",
                "length(CharSequence,int,int,IdentifierFormat,Constraint,long,long)",
                "limit(CharSequence,int,int,IdentifierFormat,Limit,long,int)", "throwing()", "detail(Rule,int)"),
                publicMembers(IdentifierFormat.ReadRefusal.class));
        assertEquals(Set.of("syntax(CharSequence,IdentifierFormat,Rule,int,Optional,int)",
                "length(IdentifierFormat,Constraint,long,long)", "limit(CharSequence,IdentifierFormat,Limit,long,int)",
                "throwing()"), publicMembers(IdentifierFormat.WriteRefusal.class));
        assertEquals(Set.of("of(CharSequence,int,int,String)"), publicMembers(IdentifierValue.class));
    }

    /**
     * The accessors answer what holds in the format, the defaults included, and every option has a default, so none is
     * an {@code Optional}; a length and every figure a refusal is handed is a {@code long}, and every index an
     * {@code int}.
     */
    @Test
    void anAccessorAnswersWhatHoldsAndAFigureIsALong() throws NoSuchMethodException {
        assertEquals(IdentifierProfile.class, IdentifierFormat.class.getMethod("profile").getReturnType());
        assertEquals(long.class, IdentifierFormat.class.getMethod("minLength").getReturnType());
        assertEquals(long.class, IdentifierFormat.class.getMethod("maxLength").getReturnType());
        assertEquals(long.class, IdentifierConstraintException.class.getMethod("bound").getReturnType());
        assertEquals(long.class, IdentifierLimitException.class.getMethod("bound").getReturnType());
        assertEquals(int.class, IdentifierLimitException.class.getMethod("index").getReturnType());
    }

    /**
     * One read and one write of each type in the plain shapes, {@code (CharSequence)T}, {@code (CharSequence,int,int)T}
     * and {@code (StringBuilder,T)void}, which a tie finds by signature: but for a {@code String}, of which there are two
     * reads of each shape, {@code readIdentifier}, the value a {@code String} field binds to, and {@code readString}, the
     * text as given, which a caller names. The rule is of the reads and the writes: a check, {@code isValid} or
     * {@code isWritable}, and a {@code tryRead}, are told apart by name, and are no shape a tie binds.
     */
    @Test
    void eachTypeHasOneReadAndOneWriteOfEachPlainShape() {
        Map<String, List<String>> shapes = new TreeMap<>();
        for (Method method : IdentifierFormat.class.getMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            boolean read = Arrays.equals(parameters, new Class<?>[] {CharSequence.class})
                    || Arrays.equals(parameters, new Class<?>[] {CharSequence.class, int.class, int.class});
            boolean write = parameters.length == 2 && parameters[0] == StringBuilder.class
                    && method.getReturnType() == void.class;
            boolean bound = method.getName().startsWith("read") || method.getName().equals("write");
            if (!Modifier.isStatic(method.getModifiers()) && bound && (read || write)) {
                String shape = write ? "(StringBuilder," + parameters[1].getSimpleName() + ")void"
                        : "(" + parameters.length + ")" + method.getReturnType().getSimpleName();
                shapes.computeIfAbsent(shape, k -> new ArrayList<>()).add(method.getName());
            }
        }
        shapes.values().forEach(names -> names.sort(null));
        assertEquals(Map.of("(1)String", List.of("readIdentifier", "readString"),
                "(3)String", List.of("readIdentifier", "readString"),
                "(StringBuilder,String)void", List.of("write")), shapes);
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
        for (Class<?> refusal : List.of(IdentifierFormat.ReadRefusal.class, IdentifierFormat.WriteRefusal.class)) {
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

    /**
     * The refusals are the format's own, nested in it as {@code IdentifierFormat.ReadRefusal} and
     * {@code IdentifierFormat.WriteRefusal}, as in every format of the family, and the package has no top-level type of
     * either name.
     */
    @Test
    void theRefusalsAreNestedInTheFormat() {
        assertEquals(Set.of("Builder", "ReadRefusal", "WriteRefusal"), Arrays.stream(IdentifierFormat.class.getClasses())
                .map(Class::getSimpleName).collect(Collectors.toSet()));
        for (Class<?> refusal : List.of(IdentifierFormat.ReadRefusal.class, IdentifierFormat.WriteRefusal.class)) {
            assertEquals(IdentifierFormat.class, refusal.getEnclosingClass(), refusal::getName);
            assertTrue(Modifier.isPublic(refusal.getModifiers()) && Modifier.isStatic(refusal.getModifiers()));
        }
        for (String name : List.of("ReadRefusal", "WriteRefusal")) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName("io.ltr8.unicode.identifier." + name));
        }
    }
}
