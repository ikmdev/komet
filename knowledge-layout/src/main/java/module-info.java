import dev.ikm.komet.layout.orchestration.WindowMenuProvider;
import dev.ikm.komet.layout.orchestration.WindowMenuService;

module dev.ikm.komet.layout {

    requires dev.ikm.komet.framework;
    requires dev.ikm.jpms.recordbuilder.core;
    requires java.compiler;
    requires javafx.base;
    requires javafx.controls;
    requires dev.ikm.tinkar.entity;
    requires dev.ikm.tinkar.terms;
    requires javafx.graphics;
    requires dev.ikm.komet.preferences;
    // MakeCardWindowEvent extends Evt in an exported package, so readers need the
    // events module readable through this one.
    requires transitive dev.ikm.tinkar.events;

    exports dev.ikm.komet.layout;
    exports dev.ikm.komet.layout.action;
    exports dev.ikm.komet.layout.alert;
    exports dev.ikm.komet.layout.area;
    exports dev.ikm.komet.layout.check;
    exports dev.ikm.komet.layout.component;
    exports dev.ikm.komet.layout.context;
    exports dev.ikm.komet.layout.event;
    exports dev.ikm.komet.layout.orchestration;
    exports dev.ikm.komet.layout.orchestration.process;
    exports dev.ikm.komet.layout.preferences;
    exports dev.ikm.komet.layout.settings;
    exports dev.ikm.komet.layout.expand;
    exports dev.ikm.komet.layout.selection;
    exports dev.ikm.komet.layout.selection.element;
    exports dev.ikm.komet.layout.version.field;
    exports dev.ikm.komet.layout.window;
    exports dev.ikm.komet.layout.editor.model;
    exports dev.ikm.komet.layout.editor;
    exports dev.ikm.komet.layout.editor.property;
    exports dev.ikm.komet.layout_engine.blueprint;
    exports dev.ikm.komet.layout_engine.host;
    exports dev.ikm.komet.layout_engine.window;
    exports dev.ikm.komet.layout.controls;
    exports dev.ikm.komet.layout.help;
    exports dev.ikm.komet.layout.storage;
    exports dev.ikm.komet.layout.trash;
    exports dev.ikm.komet.layout.tray;
    exports dev.ikm.komet.layout.sidebar;
    exports dev.ikm.komet.layout.body;

    opens dev.ikm.komet.layout to javafx.fxml;
    opens dev.ikm.layout.app to javafx.fxml;
    opens dev.ikm.komet.layout.controls;
    opens dev.ikm.komet.layout.controls.skin to javafx.controls;

    // Pattern semantics factories are provided downstream (knowledge-layout-editor) but discovered
    // and shared here via KlPatternSemanticsFactories, so the lookup lives in one place.
    uses dev.ikm.komet.layout.KlPatternSemanticsFactory;

    // A card's help: plugins provide the books and the renderer; the card's help drawer finds both.
    uses dev.ikm.komet.layout.help.KlHelpProvider;
    uses dev.ikm.komet.layout.help.KlHelpViewer.Factory;

    // Komet's Trash: plugins provide what their cards moved there; the journal lists it, and the
    // lifecycle service empties it as Komet quits when the person keeps that preference on.
    uses dev.ikm.komet.layout.trash.KlTrashProvider;
    uses dev.ikm.komet.layout.tray.KlSidebarTrayProvider;
    // What the Storage window lists: plugins provide the groups of data they wrote.
    uses dev.ikm.komet.layout.storage.KlStorageProvider;
    // The kinds of file that Import Dataset… takes in beside a data set: a plugin reads the kind it knows.
    uses dev.ikm.komet.layout.storage.KlFileImportProvider;
    // The assistant a window's sidebar shows: a plugin provides it; without one a window has no sidebar.
    uses dev.ikm.komet.layout.sidebar.KlAssistantPaneProvider;
    // What a journal shows in place of its canvas of windows: a plugin provides it, and a journal names it.
    uses dev.ikm.komet.layout.body.KlJournalBodyProvider;
    provides dev.ikm.tinkar.common.service.ServiceLifecycle with dev.ikm.komet.layout.trash.KlTrashLifecycle;

    // Primary service interface for discovering ALL area factories (built-in and plugins)
    provides dev.ikm.komet.layout.KlArea.Factory
            with dev.ikm.komet.layout_engine.component.area.BooleanFieldArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.StringFieldArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.GenericArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.GenericArea.BlueFactory,
                 dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory32,
                 dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory64,
                 dev.ikm.komet.layout_engine.component.area.SimpleVersionArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.SimpleVersionList.Factory,
                 dev.ikm.komet.layout_engine.component.area.MultiVersionArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.SupplementalTestArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.EvreteCheckArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.ChronologyDetailsArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.StatedAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.InferredAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.StatedKonceptAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.InferredKonceptAxiomArea.Factory;

    // Type-specific service interfaces for targeted discovery
    provides dev.ikm.komet.layout.area.KlAreaForBoolean.Factory
            with dev.ikm.komet.layout_engine.component.area.BooleanFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForString.Factory
            with dev.ikm.komet.layout_engine.component.area.StringFieldArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForObject.Factory
            with dev.ikm.komet.layout_engine.component.area.GenericArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.GenericArea.BlueFactory;

    provides dev.ikm.komet.layout.area.KlAreaForPublicId.Factory
            with dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory,
                    dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory32,
                    dev.ikm.komet.layout_engine.component.area.PublicIdArea.Factory64;

    provides dev.ikm.komet.layout.area.KlAreaForGenericVersion.Factory
            with dev.ikm.komet.layout_engine.component.area.SimpleVersionArea.Factory;

    provides dev.ikm.komet.layout.area.KlAreaForListOfVersions.Factory
            with dev.ikm.komet.layout_engine.component.area.SimpleVersionList.Factory;

    provides dev.ikm.komet.layout.area.KlMultiVersionArea.Factory
            with dev.ikm.komet.layout_engine.component.area.MultiVersionArea.Factory;

    provides dev.ikm.komet.layout.area.KlSupplementalArea.Factory
            with dev.ikm.komet.layout_engine.component.area.SupplementalTestArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.EvreteCheckArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.StatedAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.InferredAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.StatedKonceptAxiomArea.Factory,
                 dev.ikm.komet.layout_engine.component.area.InferredKonceptAxiomArea.Factory;

    provides dev.ikm.komet.layout.component.KlGenericChronologyArea.Factory
            with dev.ikm.komet.layout_engine.component.area.ChronologyDetailsArea.Factory;

    provides dev.ikm.komet.layout.orchestration.WindowRestoreProvider
        with dev.ikm.komet.layout.orchestration.WindowRestoreMenuProvider;

    provides WindowMenuService
            with WindowMenuProvider;

    provides dev.ikm.komet.layout.orchestration.WindowCreateProvider
            with dev.ikm.komet.layout.orchestration.NewWindowMenuProvider;
}