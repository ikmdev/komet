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

import dev.ikm.komet.kview.mvvm.view.journal.JournalAccountButton;
import dev.ikm.komet.kview.mvvm.view.journal.JournalController;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.api.FxService;
import org.testfx.api.FxToolkit;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.util.WaitForAsyncUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The journal's header, on the real journal layout with a controller that sets up nothing but the
 * header: its order, the name's width and the account's card.
 */
@ExtendWith(ApplicationExtension.class)
class JournalHeaderUTestFX {

    private static final double TOLERANCE = 1;
    private static final double WIDE = 1200;
    private static final double NARROW = 760;
    private static final List<String> MENUS = List.of("File", "Edit", "View", "Tools", "Exchange", "Window", "Help");

    private Stage stage;
    private JournalController controller;
    private Map<String, Object> nodes;
    private BorderPane root;
    private MenuBar menuBar;

    @BeforeEach
    void showJournal() throws Exception {
        FxToolkit.registerPrimaryStage();
        FxToolkit.setupStage(primaryStage -> {
            stage = primaryStage;
            controller = new HeaderOnlyController();
            FXMLLoader loader = new FXMLLoader(JournalController.class.getResource("journal.fxml"));
            loader.setControllerFactory(_ -> controller);
            try {
                root = loader.load();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            nodes = loader.getNamespace();
            this.<TextField>get("journalNameField").setText("Journal 1");
            this.<JournalAccountButton>get("accountButton").setAuthorName("KOMET user");

            Scene scene = new Scene(root, WIDE, 620);
            scene.getStylesheets().add(JournalController.class
                    .getResource("/dev/ikm/komet/kview/mvvm/view/kview.css").toExternalForm());
            stage.setScene(scene);
            stage.setWidth(WIDE);        // the stage is the last test's, and keeps the width that one gave it
            stage.show();
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxToolkit.cleanupStages();
    }

    @Test
    void theHeaderHasTheMenusTheNameAndNewThenCoordinatesSettingsAndTheAccount(FxRobot robot) {
        addMenuBar(robot);
        capture(robot, "journal-header.png");

        assertTrue(menuBar.localToScene(menuBar.getLayoutBounds()).getMaxX() <= minX("headerMenusDivider"), "the menus come first");
        assertTrue(this.<Node>get("headerMenusDivider").isVisible());
        assertInOrder("headerMenusDivider", "journalNameField", "headerNameDivider", "addButton",
                "coordinatesMenuButton", "settingsButton", "accountButton");
        assertTrue(maxX("addButton") < root.getWidth() / 2 + 20, "New is on the left");
        assertTrue(root.getWidth() - maxX("accountButton") < 20, "the account ends the header");
    }

    @Test
    void withTheMenusOutsideTheWindowTheHeaderStartsWithTheName(FxRobot robot) {
        robot.interact(() -> controller.setMenuBar(menuBar = new MenuBar()));     // as the Mac's: nothing in the window
        WaitForAsyncUtils.waitForFxEvents();
        capture(robot, "journal-header-mac.png");

        assertFalse(this.<Node>get("headerMenusDivider").isVisible(), "no rule with no menus before it");
        assertInOrder("journalNameField", "headerNameDivider", "addButton",
                "coordinatesMenuButton", "settingsButton", "accountButton");
    }

    @Test
    void theWindowDoesNotOpenWithTheNameBeingEdited() {
        assertFalse(this.<TextField>get("journalNameField").isFocused());
    }

    @Test
    void newFollowsTheWidthOfTheName(FxRobot robot) {
        double shortName = minX("addButton");

        setName(robot, "Cardiology review, spring");
        assertTrue(minX("addButton") > shortName + 50, "New makes room for a longer name");

        setName(robot, "A name far too long for the header ".repeat(5));
        assertEquals(320, this.<TextField>get("journalNameField").getWidth(), TOLERANCE, "up to a limit");
    }

    @Test
    void inANarrowWindowTheNameGivesWay(FxRobot robot) {
        addMenuBar(robot);
        setName(robot, "Cardiology review, spring and summer");
        double menusWidth = menuBar.getWidth();
        double newWidth = this.<Region>get("addButton").getWidth();

        robot.interact(() -> stage.setWidth(NARROW));
        WaitForAsyncUtils.waitForFxEvents();
        capture(robot, "journal-header-narrow.png");

        assertTrue(root.getWidth() <= root.getScene().getWidth(), "the journal is no wider than its window");
        assertTrue(maxX("accountButton") <= root.getScene().getWidth());
        assertEquals(menusWidth, menuBar.getWidth(), TOLERANCE, "the menus keep their width");
        assertEquals(newWidth, this.<Region>get("addButton").getWidth(), TOLERANCE, "New keeps its width");
        assertInOrder("headerMenusDivider", "journalNameField", "addButton", "coordinatesMenuButton", "settingsButton", "accountButton");
    }

    @Test
    void theHeaderCastsAShadowOntoEverythingUnderIt(FxRobot robot) {
        Region header = get("journalHeaderBar");
        Region shadow = (Region) root.lookup(".journal-header-shadow");
        Region workspaceShadow = (Region) root.lookup(".workspace-header-shadow");
        Region workspace = get("workspace");
        capture(robot, "journal-header-shadow.png");

        assertEquals(header.getHeight(), shadow.getLayoutY(), TOLERANCE, "right under the header");
        assertEquals(root.getWidth(), shadow.getWidth(), TOLERANCE, "across the whole window");
        assertEquals(8, shadow.getHeight(), TOLERANCE);
        assertTrue(shadow.getViewOrder() < -1000, "over the maximized assistant");
        assertTrue(shadow.isMouseTransparent());

        assertEquals(workspace.localToScene(0, 0), workspaceShadow.localToScene(0, 0), "from the workspace's top");
        assertEquals(workspace.getWidth(), workspaceShadow.getWidth(), TOLERANCE);
        assertEquals(13, workspaceShadow.getHeight(), TOLERANCE, "deeper onto the workspace");
        assertTrue(workspaceShadow.isMouseTransparent());

        robot.interact(() -> stage.setWidth(NARROW));
        WaitForAsyncUtils.waitForFxEvents();
        assertEquals(root.getWidth(), shadow.getWidth(), TOLERANCE, "the shadow follows the window's width");
    }

    @Test
    void theAccountButtonOpensAndClosesTheAuthorsCard(FxRobot robot) {
        JournalAccountButton account = get("accountButton");
        assertEquals("KU", account.getText());

        robot.clickOn(account);
        WaitForAsyncUtils.waitForFxEvents();
        assertTrue(account.getCard().isShowing());
        Label name = (Label) account.getCard().getScene().getRoot().lookup(".journal-account-name");
        assertEquals("KOMET user", name.getText());

        robot.clickOn(account);
        WaitForAsyncUtils.waitForFxEvents();
        assertFalse(account.getCard().isShowing(), "a second press closes the card");
    }

    @Test
    void theInitialsAreThoseOfTheFirstAndLastWords(FxRobot robot) {
        JournalAccountButton account = get("accountButton");
        robot.interact(() -> account.setAuthorName("IKE"));
        assertEquals("I", account.getText());
        robot.interact(() -> account.setAuthorName("Ada King Lovelace (author)"));
        assertEquals("AL", account.getText());
        robot.interact(() -> account.setAuthorName(""));
        assertEquals("", account.getText());
    }

    private void addMenuBar(FxRobot robot) {
        robot.interact(() -> {
            menuBar = new MenuBar();
            for (String name : MENUS) {
                menuBar.getMenus().add(new Menu(name, null, new MenuItem(name + " command")));
            }
            controller.setMenuBar(menuBar);
        });
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void setName(FxRobot robot, String name) {
        robot.interact(() -> this.<TextField>get("journalNameField").setText(name));
        WaitForAsyncUtils.waitForFxEvents();
    }

    private void capture(FxRobot robot, String fileName) {
        FxService.serviceContext().getCaptureSupport().saveImage(robot.capture(root).getImage(), Path.of("target", fileName));
    }

    private void assertInOrder(String... ids) {
        for (int i = 1; i < ids.length; i++) {
            assertTrue(maxX(ids[i - 1]) <= minX(ids[i]), ids[i - 1] + " is before " + ids[i]);
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends Node> T get(String id) {
        return (T) nodes.get(id);
    }

    private double minX(String id) {
        Node node = get(id);
        return node.localToScene(node.getLayoutBounds()).getMinX();
    }

    private double maxX(String id) {
        Node node = get(id);
        return node.localToScene(node.getLayoutBounds()).getMaxX();
    }

    /** A journal controller that sets up its header and nothing else: no knowledge base, no panels. */
    private static class HeaderOnlyController extends JournalController {

        @Override
        public void initialize() {
            try {
                Method setup = JournalController.class.getDeclaredMethod("setupJournalHeader");
                setup.setAccessible(true);
                setup.invoke(this);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }
    }
}
