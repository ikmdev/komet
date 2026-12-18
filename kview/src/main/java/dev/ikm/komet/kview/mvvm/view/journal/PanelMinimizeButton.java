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
package dev.ikm.komet.kview.mvvm.view.journal;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;

/**
 * The minimize button of a panel of the journal's sidebar: a short line in the panel's top right
 * corner, as on a window's title bar, that closes the panel.
 * <p>
 * It is there only while it is {@link #shownProperty() shown}, which whoever places it ties to the
 * pointer being over the panel, so a panel nobody is pointing at carries no button. It keeps its
 * room while it is not shown: nothing beside it moves as it comes and goes. The button knows nothing
 * of the panel, and what a press does is its {@link #setOnAction action}.
 */
public class PanelMinimizeButton extends Button {

    private static final PseudoClass SHOWN = PseudoClass.getPseudoClass("shown");

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    /** Creates the button, not shown. */
    public PanelMinimizeButton() {
        getStyleClass().add("panel-minimize-button");
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        setGraphic(icon);
        setFocusTraversable(false);
        setAccessibleText("Minimize panel");
        setTooltip(new Tooltip("Minimize panel"));

        shown.subscribe(() -> pseudoClassStateChanged(SHOWN, isShown()));
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- shown
    /**
     * Whether the button can be seen. It fades in and out as this changes.
     */
    private final BooleanProperty shown = new SimpleBooleanProperty(this, "shown", false);
    public BooleanProperty shownProperty() { return shown; }
    public boolean isShown() { return shown.get(); }
    public void setShown(boolean value) { shown.set(value); }
}
