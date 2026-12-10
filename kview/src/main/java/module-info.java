import dev.ikm.komet.kview.klwindows.EntityKlWindowFactory;
import dev.ikm.komet.layout.area.KlAreaForComponent;
import dev.ikm.komet.layout.area.KlAreaForComponentChronology;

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
module dev.ikm.komet.kview {
    requires dev.ikm.tinkar.importer;
    requires transitive dev.ikm.komet.framework;
    requires dev.ikm.komet.search;
    requires dev.ikm.tinkar.provider.search;
    requires dev.ikm.komet.navigator;
    requires dev.ikm.komet.classification;
    requires dev.ikm.komet.progress;
    requires org.carlfx.cognitive;
    requires org.carlfx.axonic;

    // JPro related modules
    requires jpro.webapi;
    requires one.jpro.platform.auth.core;
    requires one.jpro.platform.file;

    requires transitive dev.ikm.komet.layout;
    requires jdk.jfr;
    requires dev.ikm.jpms.jgit;
    requires org.eclipse.collections.api;
    requires org.eclipse.collections.impl;
    requires javafx.graphics;
    requires javafx.fxml;
    requires javafx.controls;
    requires java.desktop;
    requires org.slf4j;
    requires javafx.base;
    requires dev.ikm.tinkar.common;
    requires dev.ikm.tinkar.component;
    requires dev.ikm.tinkar.entity;
    requires dev.ikm.tinkar.terms;
    requires dev.ikm.tinkar.events;
    requires dev.ikm.komet.preferences;
    requires dev.ikm.komet.rules;
    requires dev.ikm.tinkar.schema;

    exports dev.ikm.komet.kview.state;
    exports dev.ikm.komet.kview.state.pattern;

    opens dev.ikm.komet.kview.mvvm.view.concept to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.concept;

    opens dev.ikm.komet.kview.mvvm.view.properties to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.properties;

    opens dev.ikm.komet.kview.mvvm.view.timeline to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.timeline;

    opens dev.ikm.komet.kview.mvvm.view.journal to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.journal;

    opens dev.ikm.komet.kview.mvvm.view.landingpage to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.landingpage;

    opens dev.ikm.komet.kview.mvvm.view.search to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.search;

    opens dev.ikm.komet.kview.mvvm.view.reasoner to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.reasoner;

    opens dev.ikm.komet.kview.mvvm.view.changes to javafx.fxml;
    exports dev.ikm.komet.kview.mvvm.view.changes;
    exports dev.ikm.komet.kview.mvvm.view.trash;

    opens dev.ikm.komet.kview.mvvm.view.common to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.common;

    exports dev.ikm.komet.kview.mvvm.model;
    exports dev.ikm.komet.kview.fxutils;

    opens dev.ikm.komet.kview.mvvm.model to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.events;

    exports dev.ikm.komet.kview.mvvm.view.stamp;
    opens dev.ikm.komet.kview.mvvm.view.stamp to javafx.fxml, org.carlfx.cognitive;

    exports dev.ikm.komet.kview.mvvm.viewmodel;

    opens dev.ikm.komet.kview.lidr.mvvm.viewmodel to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.viewmodel;

    opens dev.ikm.komet.kview.lidr.mvvm.model;
    exports dev.ikm.komet.kview.lidr.mvvm.model;
    opens dev.ikm.komet.kview.data.schema;
    exports dev.ikm.komet.kview.data.schema;
    opens dev.ikm.komet.kview.data.persistence;
    exports dev.ikm.komet.kview.data.persistence;

    opens dev.ikm.komet.kview.lidr.mvvm.view.details to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.view.details;
    opens dev.ikm.komet.kview.lidr.mvvm.view.properties to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.view.properties;
    opens dev.ikm.komet.kview.lidr.mvvm.view.device to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.view.device;
    opens dev.ikm.komet.kview.lidr.mvvm.view.analyte to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.view.analyte;
    opens dev.ikm.komet.kview.lidr.mvvm.view.results to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.lidr.mvvm.view.results;
    opens dev.ikm.komet.kview.mvvm.view.progress to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.progress;

    // General editing
    opens dev.ikm.komet.kview.mvvm.view.genediting to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.genediting;
    exports dev.ikm.komet.kview.events.genediting;

    // TODO a temporary export screen for next gen ui.
    opens dev.ikm.komet.kview.mvvm.view;
    exports dev.ikm.komet.kview.mvvm.view;

    opens dev.ikm.komet.kview.mvvm.view.changeset;
    exports dev.ikm.komet.kview.mvvm.view.changeset;

    // App-wide Settings dialog
    opens dev.ikm.komet.kview.mvvm.view.settings to javafx.fxml;
    exports dev.ikm.komet.kview.mvvm.view.settings;

    // Git changeset exchange
    opens dev.ikm.komet.kview.mvvm.view.changeset.exchange;
    exports dev.ikm.komet.kview.mvvm.view.changeset.exchange;
    opens dev.ikm.komet.kview.mvvm.view.changeset.exchange.credentials;
    exports dev.ikm.komet.kview.mvvm.view.changeset.exchange.credentials;

    opens dev.ikm.komet.kview.mvvm.view.login;
    exports dev.ikm.komet.kview.mvvm.view.login;

    exports dev.ikm.komet.kview.mvvm.view.descriptionname;
    opens dev.ikm.komet.kview.mvvm.view.descriptionname to javafx.fxml, org.carlfx.cognitive;

    exports dev.ikm.komet.kview.mvvm.view.pattern;
    opens dev.ikm.komet.kview.mvvm.view.pattern to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.events.pattern;

    exports dev.ikm.komet.kview.mvvm.view.genpurpose;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose to javafx.fxml, org.carlfx.cognitive;

    exports dev.ikm.komet.kview.mvvm.view.navigation;
    opens dev.ikm.komet.kview.mvvm.view.navigation to javafx.fxml, org.carlfx.cognitive;

    exports dev.ikm.komet.kview.controls;
    opens dev.ikm.komet.kview.controls;
    // Exported so a skin for another adaptor layer over the DiTree control (the ANF statement and
    // complex concept skins in komet-claude-plugin) can extend KLReadOnlyDiTreeControlSkin and
    // KLDiTreeControlSkin (IKE-Network/ike-issues#1312).
    exports dev.ikm.komet.kview.controls.skin;
    opens dev.ikm.komet.kview.controls.skin to javafx.controls;
    exports dev.ikm.komet.kview.klfields;

    exports dev.ikm.komet.kview;
    opens dev.ikm.komet.kview;
    exports dev.ikm.komet.kview.klwindows.genediting;
    opens dev.ikm.komet.kview.klwindows.genediting to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.klwindows;
    opens dev.ikm.komet.kview.klwindows to javafx.fxml, org.carlfx.cognitive;
    opens dev.ikm.komet.kview.mvvm.viewmodel to javafx.fxml, org.carlfx.cognitive;

    exports dev.ikm.komet.kview.mvvm.view.confirmation;
    opens dev.ikm.komet.kview.mvvm.view.confirmation;

    exports dev.ikm.komet.kview.common;
    opens dev.ikm.komet.kview.common;

    exports dev.ikm.komet.kview.mvvm.view.loginauthor;
    opens dev.ikm.komet.kview.mvvm.view.loginauthor;
    exports dev.ikm.komet.kview.mvvm.viewmodel.stamp;
    opens dev.ikm.komet.kview.mvvm.viewmodel.stamp to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.genpurpose.control;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose.control to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.genpurpose.control.table;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose.control.table to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.genpurpose.control.standard;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose.control.standard to javafx.fxml, org.carlfx.cognitive;
    exports dev.ikm.komet.kview.mvvm.view.genpurpose.control.table.cell;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose.control.table.cell to javafx.fxml, org.carlfx.cognitive;

    provides dev.ikm.komet.framework.KometNodeFactory with dev.ikm.komet.kview.mvvm.view.concept.ConceptNodeFactory;

    // Exporting a group of local data to a file, and importing one (IKE-Network/ike-issues#1313).
    exports dev.ikm.komet.kview.storage;
    provides dev.ikm.komet.actions.KometAction
            with dev.ikm.komet.kview.storage.ExportToFile,
                 dev.ikm.komet.kview.storage.ImportFromFile;

    provides EntityKlWindowFactory with
            dev.ikm.komet.kview.klwindows.concept.ConceptKlWindowFactory,
            dev.ikm.komet.kview.klwindows.pattern.PatternKlWindowFactory,
            dev.ikm.komet.kview.klwindows.lidr.LidrKlWindowFactory,
            dev.ikm.komet.kview.klwindows.genediting.GenEditingKlWindowFactory,
            dev.ikm.komet.kview.klwindows.genpurpose.GenPurposeKLWindowFactory;

    uses dev.ikm.tinkar.events.EvtBus;
    uses EntityKlWindowFactory;
    uses dev.ikm.komet.layout.area.KlToolArea.Factory;
    uses dev.ikm.komet.layout_engine.host.KlCardProvider;
    // The editors of tree fields that plugins provide, each for a pattern of its own
    // (KlDiTreeEditorFields; IKE-Network/ike-issues#1445).
    uses dev.ikm.komet.kview.klfields.KlDiTreeEditorFieldFactory;

    // Primary service interface for discovering ALL area factories (built-in and plugins)
    provides dev.ikm.komet.layout.KlArea.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.booleanfield.ReadOnlyBooleanFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.booleanfield.EditableBooleanFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.componentfield.ReadOnlyObservableChronologyFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.componentfield.EditableComponentFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.componentlistfield.ReadOnlyComponentListFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.componentlistfield.EditableComponentListFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.componentsetfield.ReadOnlyComponentSetFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.componentsetfield.EditableComponentSetFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.floatfield.ReadOnlyFloatFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.floatfield.EditableFloatFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.imagefield.ReadOnlyImageFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.imagefield.EditableImageFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.integerfield.ReadOnlyIntegerFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.integerfield.EditableIntegerFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.readonly.stringfield.ReadOnlyStringFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.stringfield.EditableStringFieldArea.Factory;

    // Primary service interface for discovering ALL feature area factories (built-in and plugins)
    provides dev.ikm.komet.layout.area.KlAreaForBoolean.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.booleanfield.ReadOnlyBooleanFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.booleanfield.EditableBooleanFieldArea.Factory;

    provides KlAreaForComponentChronology.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.componentfield.ReadOnlyObservableChronologyFieldArea.Factory;

    provides KlAreaForComponent.Factory with
            dev.ikm.komet.kview.klauthoring.editable.componentfield.EditableComponentFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForIntIdList.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.componentlistfield.ReadOnlyComponentListFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.componentlistfield.EditableComponentListFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForIntIdSet.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.componentsetfield.ReadOnlyComponentSetFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.componentsetfield.EditableComponentSetFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForFloat.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.floatfield.ReadOnlyFloatFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.floatfield.EditableFloatFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForImage.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.imagefield.ReadOnlyImageFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.imagefield.EditableImageFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForInteger.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.integerfield.ReadOnlyIntegerFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.integerfield.EditableIntegerFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForString.Factory with
            dev.ikm.komet.kview.klauthoring.readonly.stringfield.ReadOnlyStringFieldArea.Factory,
            dev.ikm.komet.kview.klauthoring.editable.stringfield.EditableStringFieldArea.Factory;

}
