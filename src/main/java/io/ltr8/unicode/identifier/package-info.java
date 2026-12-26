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
/**
 * Unicode Character Database properties and the algorithms over them, each to its Unicode standard: identifier
 * properties and profiles (UAX #31), normalization forms (UAX #15, NFKC_Casefold), and the security mechanisms of
 * UTS #39 -- identifier status, confusables, the limited contexts for joining controls and restriction levels.
 *
 * <ul>
 *   <li>{@link io.ltr8.unicode.identifier.Unicode} -- the properties and mappings of a code point or a string: UAX #31's
 *       {@code XID_Start} and {@code XID_Continue}, exactly, and {@code ID_Start} and {@code ID_Continue};
 *       {@code Default_Ignorable_Code_Point}, {@code White_Space}, {@code Pattern_White_Space}, Joining_Type and
 *       the viramas, which {@link java.lang.Character} lacks; UTS #39's limited contexts for ZWNJ and ZWJ;
 *       Normalization Form C, allocation-free on text below the combining marks; the {@code NFKC_Casefold}
 *       mapping; and, from the Unicode version it is configured with, the JDK's or one forced, UTS #39's
 *       {@code Identifier_Status=Allowed} and {@code skeleton()}, which decides whether two strings are
 *       confusable, Script_Extensions (UAX #24), and which restriction levels' script conditions text meets.</li>
 *   <li>{@link io.ltr8.unicode.identifier.UnicodeVersion} -- the versions UTS #39's tables and Script_Extensions are carried
 *       for.</li>
 *   <li>{@link io.ltr8.unicode.identifier.JoiningType} -- the values of Joining_Type.</li>
 *   <li>{@link io.ltr8.unicode.identifier.Normalization} -- the text forms a string is judged and compared in.</li>
 *   <li>{@link io.ltr8.unicode.identifier.IdentifierProfile} -- a UAX #31 R1 identifier profile: its sets, its form, and
 *       which strings it admits.</li>
 *   <li>{@link io.ltr8.unicode.identifier.IdentifierParser} -- reads a text as an identifier of one profile: puts it in
 *       the profile's form, judges the length of what that makes, and answers it with the two functions it was built
 *       with: an {@link io.ltr8.unicode.identifier.IdentifierValue}, which makes the value, and an {@link
 *       io.ltr8.unicode.identifier.IdentifierRefusal}, which answers a refusal.</li>
 *   <li>{@link io.ltr8.unicode.identifier.IdentifierFormat} -- reads a text as an identifier of one profile, and writes
 *       one: answers the identifier, the text as given, or what an {@link io.ltr8.unicode.identifier.IdentifierValue}
 *       given at the read makes, and refuses through a {@link io.ltr8.unicode.identifier.ReadRefusal} and a {@link
 *       io.ltr8.unicode.identifier.WriteRefusal}, each of which answers the exception to throw.</li>
 *   <li>{@link io.ltr8.unicode.identifier.ConfusableScope} -- skeleton distinctness over a set of names.</li>
 *   <li>{@link io.ltr8.unicode.identifier.RestrictionLevel} -- UTS #39's restriction levels, which a {@code Unicode} applies
 *       to one run of text.</li>
 *   <li>{@link io.ltr8.unicode.identifier.Violation} -- why a check refused a text: the rule broken, and the index and code
 *       point it broke at.</li>
 * </ul>
 *
 * <p><b>One Unicode version for every answer.</b> The JDK's own {@link java.lang.Character} data is read where it has
 * the property, a table carried at a newer version is read only at the code points the JDK assigns, where the two
 * versions agree, and UTS #39's two tables and Script_Extensions are carried for each version and answer from the
 * JDK's ({@link io.ltr8.unicode.identifier.Unicode#runtime()}), so a caller combining them never mixes two versions'
 * answers unless it forces one ({@link io.ltr8.unicode.identifier.Unicode#ofVersion}). The rules a skeleton and a
 * restriction level apply are their version's, as the tables are.
 *
 * <p><b>Data never throws, but at {@code parse}; a caller's error does, at once.</b> An {@link
 * io.ltr8.unicode.identifier.IdentifierParser} throws for a text it refuses, and has ways in that do not. Other input
 * that is data has an answer, and where a rule cannot hold on it the answer is the refusing one: an {@code int} that is
 * no code point has no property, and empty text that a rule cannot judge is a {@link
 * io.ltr8.unicode.identifier.Violation}. An index in bounds that is not at the character a rule is about answers false.
 * {@code null}, or a collection holding {@code null}, is a {@link NullPointerException}, and an index outside the text
 * an {@link IndexOutOfBoundsException}, each before any other effect. Text not in the form a method requires is a stated
 * precondition: the answer is unspecified, and never an exception.
 *
 * <p><b>Text that is judged is read in place.</b> It is any {@link CharSequence}, whole or as a range of a larger one,
 * and must not change during a call ({@link io.ltr8.unicode.identifier.Unicode}). What is kept is a {@code String}: a
 * name in a {@link io.ltr8.unicode.identifier.ConfusableScope}, the characters a profile adds.
 *
 * <p><b>Nothing here is a policy.</b> Which profile names follow, which form text is compared in, and how strictly
 * look-alikes are refused are the caller's decisions; this package states what the Unicode standards say a code
 * point or a string is, and decides what a caller's chosen profile or level admits.
 */
package io.ltr8.unicode.identifier;
