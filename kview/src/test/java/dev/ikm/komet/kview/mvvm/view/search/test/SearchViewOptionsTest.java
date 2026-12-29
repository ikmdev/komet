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
package dev.ikm.komet.kview.mvvm.view.search.test;

import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.GraphFilterOptionsNavigator;
import dev.ikm.komet.layout.controls.FilterOptions;
import dev.ikm.komet.layout.controls.FilterOptionsPopup;
import dev.ikm.komet.layout.controls.FilterTitledPane;
import dev.ikm.komet.navigator.graph.ViewNavigator;
import dev.ikm.tinkar.common.service.CachingService;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.common.service.ServiceKeys;
import dev.ikm.tinkar.common.service.ServiceProperties;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.coordinate.stamp.StateSet;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.terms.State;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The search tray's View Options, wired to a view as the search tray wires them, on the starter set.
 *
 * <p>Two faults are held off here. A status that was chosen and never applied was shown as if it were in
 * force when the popup was opened again, with Apply disabled, while the search went on reading the view
 * as it was. And Apply stopped with an exception at the navigation patterns, after the status had been
 * written, so the rest of the choices were not.
 */
class SearchViewOptionsTest {

    private static final File STARTER_DATA = new File("target/data", "ike-starter-set-reasoned-pb.zip");

    private static boolean fxReady;

    @BeforeAll
    static void start() throws Exception {
        CachingService.clearAll();
        ServiceProperties.set(ServiceKeys.DATA_STORE_ROOT,
                Files.createTempDirectory("search-view-options-test").toFile());
        PrimitiveData.selectControllerByName("Load Memory-Only 64-bit Store");
        PrimitiveData.start();
        // A view resolves its language, path and navigation concepts, so the store needs the starter set.
        assertTrue(STARTER_DATA.exists(), "Starter data must be at " + STARTER_DATA.getAbsolutePath());
        assertTrue(new LoadEntitiesFromProtobufFile(STARTER_DATA).compute().getTotalCount() > 0);
        selectHeadlessFx();
        try {
            CountDownLatch latch = new CountDownLatch(1);
            Platform.startup(latch::countDown);
            fxReady = latch.await(10, TimeUnit.SECONDS);
            // Each test closes its own window; JavaFX must not stop when the last one closes.
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyStarted) {
            fxReady = true;
            Platform.setImplicitExit(false);
        } catch (Throwable cannotStart) {
            fxReady = false;
        }
    }

    @AfterAll
    static void stopStore() {
        PrimitiveData.stop();
    }

    /** A status chosen and not applied is gone when the popup is opened again, and the view is as it was. */
    @Test
    void aChoiceThatWasNotAppliedIsNotShownWhenThePopupOpensAgain() throws Exception {
        Tray tray = onFx(Tray::new);
        try {
            StateSet statesBefore = tray.allowedStates();
            boolean inactiveBefore = onFx(() -> tray.inactiveToggle().isSelected());
            assertEquals(statesBefore.contains(State.INACTIVE), inactiveBefore,
                    "the popup does not open showing the view's allowed states");
            assertTrue(onFx(() -> tray.applyButton().isDisabled()), "Apply is enabled with nothing chosen");

            onFx(() -> {
                tray.clickInactive();
                return null;
            });
            assertEquals(!inactiveBefore, onFx(() -> tray.inactiveToggle().isSelected()),
                    "the click did not change the choice");
            assertFalse(onFx(() -> tray.applyButton().isDisabled()), "a choice was made and Apply is disabled");

            onFx(() -> {
                tray.popup.hide();
                tray.show();
                return null;
            });

            assertEquals(statesBefore, tray.allowedStates(), "closing the popup changed the view");
            assertEquals(inactiveBefore, onFx(() -> tray.inactiveToggle().isSelected()),
                    "the popup shows a status the view does not have");
            assertTrue(onFx(() -> tray.applyButton().isDisabled()),
                    "Apply is enabled though the popup shows the view as it is");
            assertTrue(onFx(tray.popup::isDefaultOptionsSet),
                    "the owner is told the options differ from the inherited ones, and they do not");
        } finally {
            onFx(() -> {
                tray.close();
                return null;
            });
        }
    }

    /** Apply writes the chosen status to the view, finishes, and leaves the popup with nothing to apply. */
    @Test
    void applyWritesTheChosenStatusAndFinishes() throws Exception {
        Tray tray = onFx(Tray::new);
        try {
            boolean inactiveBefore = tray.allowedStates().contains(State.INACTIVE);
            Object navigationBefore =
                    tray.viewProperties.nodeView().navigationCoordinate().navigationPatternsProperty().get();

            onFx(() -> {
                tray.clickInactive();
                // An exception in Apply's handler comes out of fire(), and so fails this body.
                tray.applyButton().fire();
                return null;
            });

            assertEquals(!inactiveBefore, tray.allowedStates().contains(State.INACTIVE),
                    "Apply did not write the chosen status to the view");
            assertNotNull(navigationBefore, "the view has no navigation patterns to begin with");
            assertEquals(navigationBefore,
                    tray.viewProperties.nodeView().navigationCoordinate().navigationPatternsProperty().get(),
                    "Apply changed the view's navigation, which the search popup has no pane for");
            assertEquals(!inactiveBefore, onFx(() -> tray.inactiveToggle().isSelected()),
                    "the popup does not show the status that was applied");
            assertTrue(onFx(() -> tray.applyButton().isDisabled()), "Apply is enabled after it was pressed");
            assertFalse(onFx(tray.popup::isDefaultOptionsSet),
                    "the owner is not told that the options now differ from the inherited ones");
        } finally {
            onFx(() -> {
                tray.close();
                return null;
            });
        }
    }

    /** The search tray's part: a view of its own under a window's view, and the popup wired to it. */
    private static final class Tray {
        final ObservableViewNoOverride windowView =
                new ObservableViewNoOverride(Coordinates.View.DefaultView(), "window view");
        final ViewProperties viewProperties = windowView.makeOverridableViewProperties("search tray");
        final Stage stage = new Stage();
        final FilterOptionsPopup popup =
                new FilterOptionsPopup(FilterOptionsPopup.FILTER_TYPE.SEARCH, viewProperties.parentView());

        Tray() {
            stage.setScene(new Scene(new StackPane(), 400, 300));
            stage.show();
            // As NextGenSearchController does: a change of the view gives the popup a navigator on it, and
            // the popup's options name the view that Apply writes to.
            viewProperties.nodeView().subscribe((_, view) ->
                    popup.setNavigator(new GraphFilterOptionsNavigator(new ViewNavigator(view))));
            popup.filterOptionsProperty().subscribe((_, filterOptions) -> {
                if (filterOptions != null) {
                    popup.getFilterOptionsUtils().subscribeViewToFilterOptions(filterOptions,
                            viewProperties.nodeView());
                }
            });
            popup.setNavigator(new GraphFilterOptionsNavigator(new ViewNavigator(viewProperties.nodeView())));
            show();
        }

        void show() {
            popup.show(stage, 20, 20);
            statusPane().setExpanded(true);
        }

        void close() {
            popup.hide();
            stage.close();
            viewProperties.dispose();
        }

        StateSet allowedStates() {
            return viewProperties.nodeView().stampCoordinate().allowedStates();
        }

        FilterTitledPane statusPane() {
            for (Node node : popup.getScene().getRoot().lookupAll(".filter-titled-pane")) {
                if (node instanceof FilterTitledPane pane && pane.getOption() != null
                        && pane.getOption().item() == FilterOptions.OPTION_ITEM.STATUS) {
                    return pane;
                }
            }
            throw new AssertionError("the popup has no STATUS pane");
        }

        ToggleButton inactiveToggle() {
            for (Node node : statusPane().lookupAll(".option-toggle")) {
                if (node instanceof ToggleButton toggle && "Inactive".equals(toggle.getText())) {
                    return toggle;
                }
            }
            throw new AssertionError("the STATUS pane has no Inactive choice");
        }

        /** A click on the Inactive choice, where a person clicks it: on the box around the toggle. */
        void clickInactive() {
            Node box = inactiveToggle().getParent();
            Event.fireEvent(box, new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                    false, false, false, false, false, false, false, false, false, true, null));
        }

        Button applyButton() {
            return (Button) popup.getScene().getRoot().lookup(".apply");
        }
    }

    private static <T> T onFx(Supplier<T> body) throws InterruptedException {
        assumeTrue(fxReady, "JavaFX toolkit unavailable");
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                result.set(body.get());
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        assertTrue(latch.await(30, TimeUnit.SECONDS), "FX task did not complete");
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
        return result.get();
    }

    private static void selectHeadlessFx() {
        try {
            Class.forName("com.sun.glass.ui.monocle.MonoclePlatformFactory");
        } catch (ClassNotFoundException noMonocle) {
            return;
        }
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        // Monocle's own headless screen is 1280 by 800, and the popup is about 980 high. A window
        // with rows below its screen leaves the limit of its pixel buffer at the last row shown,
        // and when the popup next changes size the render thread takes that buffer again and
        // throws "Too small int buffer size": on stderr only, so no test fails, but the nightly's
        // build report does. The screen is the one komet's POM gives the TestFX suites
        // (commonTestFXArgs).
        System.setProperty("headless.geometry", "1600x1600-32");
        System.setProperty("prism.order", "sw");
        System.setProperty("prism.text", "t2k");
        System.setProperty("java.awt.headless", "true");
    }
}
