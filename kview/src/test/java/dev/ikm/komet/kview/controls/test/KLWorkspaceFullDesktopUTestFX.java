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
package dev.ikm.komet.kview.controls.test;

import dev.ikm.komet.kview.controls.KLWorkspace;
import dev.ikm.komet.kview.klwindows.AbstractChapterKlWindow;
import dev.ikm.komet.kview.klwindows.EntityKlWindowState;
import dev.ikm.komet.kview.klwindows.EntityKlWindowType;
import dev.ikm.komet.kview.klwindows.EntityKlWindowTypes;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testfx.api.FxToolkit;
import org.testfx.util.WaitForAsyncUtils;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A window opened on a journal that has no free place for it. The three rows of the desktop are each
 * taken by one wide window, so the placement search finds nowhere for a new one. The new window is
 * still put on the desktop, in front of the others, at the top-left of the part of the desktop on
 * screen. A window that was left off the desktop stayed in the journal's list unseen, and the Windows
 * panel's Bring here failed on it with a NullPointerException.
 */
class KLWorkspaceFullDesktopUTestFX {

    private static final double DESKTOP_WIDTH = KLWorkspace.STANDARD_WIDTH * KLWorkspace.COLUMNS;
    private static final double ROW_HEIGHT = KLWorkspace.STANDARD_HEIGHT;

    private KLWorkspace workspace;

    /** A journal window over a bare pane, with no view, preferences, or entity; saving does nothing. */
    private static final class TestWindow extends AbstractChapterKlWindow<Pane> {
        private final UUID topic = UUID.randomUUID();

        TestWindow() {
            super(null, null);
            paneWindow = new Pane();
        }

        @Override
        public void save() {
        }

        @Override
        public UUID getWindowTopic() {
            return topic;
        }

        @Override
        public EntityKlWindowType getWindowType() {
            return EntityKlWindowTypes.CONCEPT;
        }

        @Override
        public void onShown() {
        }

        @Override
        protected boolean isPropertyPanelOpen() {
            return false;
        }

        @Override
        protected void setPropertyPanelOpen(boolean isOpen) {
        }

        @Override
        protected String selectedPropertyPanel() {
            return null;
        }

        @Override
        protected void setSelectedPropertyPanel(String propertyPanel) {
        }

        @Override
        protected void captureAdditionalState(EntityKlWindowState state) {
        }

        @Override
        protected void applyAdditionalState(EntityKlWindowState state) {
        }
    }

    @BeforeAll
    static void startToolkit() throws Exception {
        FxToolkit.registerPrimaryStage();
    }

    @BeforeEach
    void showWorkspace() throws Exception {
        FxToolkit.setupStage(stage -> {
            workspace = new KLWorkspace();
            stage.setScene(new Scene(workspace, 1200, 800));
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void closeStage() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    void aWindowWithNoFreePlace_isPutInFrontAtTheTopLeftOfTheJournal() throws Exception {
        fillEveryRow();

        Pane opened = open(new TestWindow());

        Parent desktop = opened.getParent();
        assertNotNull(desktop, "the window is on the desktop");
        assertSame(opened, desktop.getChildrenUnmodifiable().getLast(), "the window is in front of the others");
        assertEquals(workspace.getHorizontalGap(), opened.getLayoutX(), 0.5);
        assertEquals(workspace.getVerticalGap(), opened.getLayoutY(), 0.5);
    }

    @Test
    void aWindowWithNoFreePlace_isPutInThePartOfTheJournalOnScreen() throws Exception {
        fillEveryRow();
        WaitForAsyncUtils.asyncFx(() -> {
            workspace.viewportHvalueProperty().set(0.5);
            workspace.viewportVvalueProperty().set(0.5);
        }).get(5, TimeUnit.SECONDS);
        WaitForAsyncUtils.waitForFxEvents();

        Pane opened = open(new TestWindow());

        assertNotNull(opened.getParent(), "the window is on the desktop");
        Point2D corner = WaitForAsyncUtils.asyncFx(() -> opened.localToScene(0, 0)).get(5, TimeUnit.SECONDS);
        Bounds shown = WaitForAsyncUtils.asyncFx(() -> workspace.localToScene(workspace.getLayoutBounds()))
                .get(5, TimeUnit.SECONDS);
        assertTrue(shown.contains(corner),
                "the window's corner " + corner + " is in the part of the journal on screen, " + shown);
    }

    /** One window across each of the desktop's three rows, so no row has room for another. */
    private void fillEveryRow() throws Exception {
        for (int row = 0; row < KLWorkspace.ROWS; row++) {
            TestWindow blocker = new TestWindow();
            Pane pane = blocker.fxObject();
            pane.setLayoutX(1);
            pane.setLayoutY(row * ROW_HEIGHT + 1);
            pane.setPrefWidth(DESKTOP_WIDTH - 2);
            pane.getProperties().put(KLWorkspace.WINDOW_AUTHORED_HEIGHT_KEY, ROW_HEIGHT - 10);
            open(blocker);
            assertNotNull(pane.getParent(), "the window across row " + row + " is on the desktop");
        }
    }

    private Pane open(TestWindow window) throws Exception {
        WaitForAsyncUtils.asyncFx(() -> workspace.getWindows().add(window)).get(5, TimeUnit.SECONDS);
        WaitForAsyncUtils.waitForFxEvents();
        return window.fxObject();
    }
}
