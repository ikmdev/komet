/*
 * Copyright © 2015 Integrated Knowledge Management (support@ikm.dev)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
/**
 * How a window on a journal tells the person something, or asks something, without stopping the
 * rest of the journal (KEC, 2026-12-31).
 *
 * <p>There are four kinds of message, and this package has two of them:</p>
 * <ol>
 *   <li><b>Something to know.</b> {@link dev.ikm.komet.layout.alert.KlCardAlerts#note A note} at the
 *       window, which goes away by itself. It blocks nothing.</li>
 *   <li><b>A mistake in one field or block.</b> Shown beside the field, with its fixes, by whatever
 *       draws the field. It blocks nothing. Not here.</li>
 *   <li><b>A question or an error about one window.</b> {@link dev.ikm.komet.layout.alert.KlCardAlerts#show
 *       A panel over that window}, which moves with it and blocks that window only.</li>
 *   <li><b>Something about the whole knowledge base,</b> such as quitting Komet. A dialog. Not here.</li>
 * </ol>
 *
 * <p>The panel is not a dialog with another look. A dialog's {@code showAndWait} runs a second event
 * loop inside the first, and such loops end only in the reverse order of their start, so two of them
 * cannot be answered in either order. Here nothing waits: the question has an action for each
 * answer, and the caller returns at once.</p>
 *
 * <p>Other work goes on while a question is open, so what was asked about can change before the answer
 * comes. Each question therefore has a {@link dev.ikm.komet.layout.alert.StillFits check} that is made
 * when the answer comes.</p>
 */
package dev.ikm.komet.layout.alert;
