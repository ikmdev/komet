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
package dev.ikm.komet.layout.alert;

import javafx.geometry.Orientation;
import javafx.scene.AccessibleRole;
import javafx.scene.Cursor;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.List;

/**
 * The words of an alert: they read as a label, wrap at the width they are given, and can be selected and
 * copied, which a label's cannot (KEC, 2026-11-08: text is copyable by default). Drag to select,
 * double-click for a word, triple-click for all; the shortcut or the context menu copies.
 */
final class AlertText extends Region {

    private static final KeyCombination COPY = new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination SELECT_ALL = new KeyCodeCombination(KeyCode.A, KeyCombination.SHORTCUT_DOWN);

    private final String text;
    private final TextFlow flow;
    private final Path highlight = new Path();
    private int anchor;
    private int start;
    private int end;

    AlertText(String text, String styleClass) {
        this.text = text;
        getStyleClass().addAll("card-alert-text", styleClass);
        Text run = new Text(text);
        run.getStyleClass().add("card-alert-words");
        flow = new TextFlow(run);
        flow.setMouseTransparent(true);
        highlight.getStyleClass().add("card-alert-selection");
        highlight.setMouseTransparent(true);
        getChildren().addAll(highlight, flow);
        setCursor(Cursor.TEXT);
        setAccessibleRole(AccessibleRole.TEXT);
        setAccessibleText(text);
        setOnMousePressed(this::pressed);
        setOnMouseDragged(this::dragged);
        setOnKeyPressed(this::keyPressed);
        setOnContextMenuRequested(event -> {
            MenuItem copy = new MenuItem("Copy");
            copy.setOnAction(action -> copy());
            MenuItem all = new MenuItem("Select All");
            all.setOnAction(action -> select(0, text.length()));
            new ContextMenu(copy, all).show(this, event.getScreenX(), event.getScreenY());
            event.consume();
        });
    }

    private void pressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        requestFocus();
        int at = indexAt(event);
        switch (event.getClickCount()) {
            case 1 -> {
                anchor = at;
                select(at, at);
            }
            case 2 -> selectWordAt(at);
            default -> select(0, text.length());
        }
        event.consume();
    }

    private void dragged(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() < 2) {
            int at = indexAt(event);
            select(Math.min(anchor, at), Math.max(anchor, at));
        }
        event.consume();
    }

    private void keyPressed(KeyEvent event) {
        if (COPY.match(event)) {
            copy();
            event.consume();
        } else if (SELECT_ALL.match(event)) {
            select(0, text.length());
            event.consume();
        }
    }

    private int indexAt(MouseEvent event) {
        return Math.clamp(flow.getHitInfo(flow.parentToLocal(event.getX(), event.getY())).getInsertionIndex(),
                0, text.length());
    }

    private void selectWordAt(int at) {
        int from = at;
        int to = at;
        while (from > 0 && !Character.isWhitespace(text.charAt(from - 1))) {
            from--;
        }
        while (to < text.length() && !Character.isWhitespace(text.charAt(to))) {
            to++;
        }
        select(from, to);
    }

    /** Selects from one character up to another. */
    void select(int from, int to) {
        start = from;
        end = to;
        drawSelection();
    }

    /** @return whether some of the words are selected */
    boolean hasSelection() {
        return start != end;
    }

    /** @return the selected characters, or all of them when none is selected: what Copy copies */
    String toCopy() {
        return start == end ? text : text.substring(start, end);
    }

    private void copy() {
        ClipboardContent content = new ClipboardContent();
        content.putString(toCopy());
        Clipboard.getSystemClipboard().setContent(content);
    }

    private void drawSelection() {
        highlight.getElements().setAll(start == end ? List.of() : List.of(flow.getRangeShape(start, end, false)));
    }

    /** @return the whole text */
    String text() {
        return text;
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + Math.ceil(flow.prefWidth(-1)) + 1 + snappedRightInset();
    }

    @Override
    protected double computeMinWidth(double height) {
        return 40;
    }

    @Override
    protected double computePrefHeight(double width) {
        double inside = width < 0 ? -1 : Math.max(1, width - snappedLeftInset() - snappedRightInset());
        return snappedTopInset() + Math.ceil(flow.prefHeight(inside)) + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        double left = snappedLeftInset();
        double top = snappedTopInset();
        flow.resizeRelocate(left, top, Math.max(1, getWidth() - left - snappedRightInset()),
                getHeight() - top - snappedBottomInset());
        highlight.setLayoutX(left);
        highlight.setLayoutY(top);
        drawSelection();
    }
}
