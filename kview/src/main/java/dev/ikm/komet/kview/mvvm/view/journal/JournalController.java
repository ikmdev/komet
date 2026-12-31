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

import static dev.ikm.komet.framework.dnd.KometClipboard.COMPONENT_DRAG_FORMAT;
import static dev.ikm.komet.framework.dnd.KometClipboard.decodeUuids;
import static dev.ikm.komet.framework.dnd.KometClipboard.MULTI_PARENT_GRAPH_DRAG_FORMAT;
import static dev.ikm.komet.framework.events.appevents.ProgressEvent.SUMMON;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowFactory.Registry.createFacadeForEntity;
import static dev.ikm.komet.kview.controls.KLConceptNavigatorTreeCell.CONCEPT_NAVIGATOR_DRAG_FORMAT;
import static dev.ikm.komet.kview.controls.KometIcon.IconValue.KL_EDITABLE_VIEW;
import static dev.ikm.komet.kview.events.EventTopics.JOURNAL_TOPIC;
import static dev.ikm.komet.kview.events.JournalTileEvent.UPDATE_JOURNAL_TILE;
import static dev.ikm.komet.kview.fxutils.FXUtils.runOnFxThread;
import static dev.ikm.komet.kview.fxutils.SlideOutTrayHelper.setupSlideOutTrayPane;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowFactory.Registry.createWindow;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowFactory.Registry.extractEntityFromDragInfo;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowFactory.Registry.getFactory;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowFactory.Registry.restoreWindow;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowState.ENTITY_READ_TYPE;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowTypes.GEN_EDITING;
import static dev.ikm.komet.kview.klwindows.EntityKlWindowTypes.PATTERN;
import static dev.ikm.komet.kview.klwindows.KlWindowPreferencesUtils.getJournalPreferences;
import static dev.ikm.komet.kview.klwindows.KlWindowPreferencesUtils.shortenUUID;
import static dev.ikm.komet.kview.mvvm.view.landingpage.LandingPageController.DEMO_AUTHOR;
import static dev.ikm.komet.kview.mvvm.viewmodel.FormViewModel.CREATE;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.CURRENT_JOURNAL_WINDOW_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.MODE;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import static dev.ikm.komet.kview.mvvm.viewmodel.JournalViewModel.WINDOW_SETTINGS;
import static dev.ikm.komet.kview.mvvm.viewmodel.ProgressViewModel.CANCEL_BUTTON_TEXT_PROP;
import static dev.ikm.komet.kview.mvvm.viewmodel.ProgressViewModel.TASK_PROPERTY;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_AUTHOR;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_DIR_NAME;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_HEIGHT;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_LAST_EDIT;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_WIDTH;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_SCROLL_H;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_SCROLL_V;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_VIEW_BASELINE;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_VIEW_OVERRIDE;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_XPOS;
import static dev.ikm.komet.preferences.JournalWindowSettings.JOURNAL_YPOS;
import static dev.ikm.komet.preferences.JournalWindowSettings.WINDOW_COUNT;
import static dev.ikm.komet.preferences.JournalWindowSettings.WINDOW_NAMES;
import static dev.ikm.komet.preferences.KLEditorPreferences.KL_EDITOR_APP;
import static dev.ikm.komet.preferences.KLEditorPreferences.KL_EDITOR_WINDOWS;
import static dev.ikm.komet.preferences.KLEditorPreferences.KL_STANDARD_WINDOWS_DIR;
import static dev.ikm.komet.preferences.KLEditorPreferences.KL_USER_WINDOWS_DIR;
import static dev.ikm.komet.preferences.NidTextEnum.NID_TEXT;
import static dev.ikm.tinkar.events.FrameworkTopics.CALCULATOR_CACHE_TOPIC;
import static dev.ikm.tinkar.events.FrameworkTopics.PROGRESS_TOPIC;
import static javafx.stage.PopupWindow.AnchorLocation.WINDOW_BOTTOM_LEFT;
import dev.ikm.komet.framework.KometNode;
import dev.ikm.komet.framework.KometNodeFactory;
import dev.ikm.komet.framework.activity.ActivityStream;
import dev.ikm.komet.framework.activity.ActivityStreamOption;
import dev.ikm.komet.framework.activity.ActivityStreams;
import dev.ikm.komet.framework.concurrent.TaskWrapper;
import dev.ikm.komet.framework.events.appevents.ProgressEvent;
import dev.ikm.komet.framework.events.appevents.RefreshCalculatorCacheEvent;
import dev.ikm.komet.framework.preferences.PrefX;
import dev.ikm.komet.framework.progress.ProgressHelper;
import dev.ikm.komet.framework.search.SearchPanelController;
import dev.ikm.komet.framework.search.SearchResultCell;
import dev.ikm.komet.framework.settings.KometSettings;
import dev.ikm.komet.framework.settings.KometShortcuts;
import dev.ikm.komet.framework.tabs.DetachableTab;
import dev.ikm.komet.framework.tabs.TabGroup;
import dev.ikm.komet.framework.view.ObservableViewNoOverride;
import dev.ikm.komet.framework.view.ObservableViewWithOverride;
import dev.ikm.komet.framework.view.ViewMenuTask;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.framework.window.WindowSettings;
import dev.ikm.komet.layout.alert.KlCardAlerts;
import dev.ikm.komet.layout.alert.KlQuestionMark;
import dev.ikm.komet.layout.expand.KlExpansionHost;
import dev.ikm.komet.layout.KlMenuIcons;
import dev.ikm.komet.layout.KlPeerable;
import dev.ikm.komet.layout.KlSidebarIcons;
import dev.ikm.komet.layout.body.KlJournalBodies;
import dev.ikm.komet.layout.body.KlJournalBody;
import dev.ikm.komet.layout.body.KlJournalBodyProvider;
import dev.ikm.komet.layout.body.OpenJournalBodyEvent;
import dev.ikm.komet.layout.area.KlToolArea;
import dev.ikm.komet.layout.editor.StandardEditorWindows;
import dev.ikm.komet.layout_engine.host.AbstractHostCard;
import dev.ikm.komet.layout_engine.host.KlCardProvider;
import dev.ikm.komet.layout_engine.window.RevealWindowEvent;
import dev.ikm.komet.layout.controls.FilterOptionsPopup;
import dev.ikm.komet.layout.controls.ViewOptionsPopupHelper;
import dev.ikm.komet.kview.controls.CountBadge;
import dev.ikm.komet.kview.controls.GraphFilterOptionsNavigator;
import dev.ikm.komet.kview.controls.KLWorkspace;
import dev.ikm.komet.framework.alerts.InPlaceAlerts;
import dev.ikm.komet.kview.controls.CommitWarnings;
import dev.ikm.komet.kview.controls.KometIcon;
import dev.ikm.komet.kview.controls.NotificationPopup;
import dev.ikm.komet.kview.controls.Toast;
import dev.ikm.komet.kview.controls.UnsentChanges;
import dev.ikm.komet.kview.events.CreateJournalEvent;
import dev.ikm.komet.kview.events.JournalTileEvent;
import dev.ikm.komet.kview.events.MakeConceptWindowEvent;
import dev.ikm.komet.kview.events.MakeKLWindowEvent;
import dev.ikm.komet.kview.events.ShowNavigationalPanelEvent;
import dev.ikm.komet.kview.events.StampEvent;
import dev.ikm.komet.kview.events.genediting.MakeGenEditingWindowEvent;
import dev.ikm.komet.kview.events.pattern.MakePatternWindowEvent;
import dev.ikm.komet.kview.events.reasoner.CloseReasonerPanelEvent;
import dev.ikm.komet.kview.fxutils.MenuHelper;
import dev.ikm.komet.kview.fxutils.SlideOutTrayHelper;
import dev.ikm.komet.kview.fxutils.TextFitUtils;
import dev.ikm.komet.kview.klwindows.AbstractEntityChapterKlWindow;
import dev.ikm.komet.kview.klwindows.ChapterKlWindow;
import dev.ikm.komet.kview.klwindows.AbstractChapterKlWindow;
import dev.ikm.komet.kview.klwindows.CardKlWindow;
import dev.ikm.komet.kview.klwindows.ToolCardKlWindow;
import dev.ikm.komet.kview.klwindows.EntityKlWindowTypes;
import dev.ikm.komet.kview.klwindows.KlWindowPreferencesUtils;
import dev.ikm.komet.kview.klwindows.concept.ConceptKlWindow;
import dev.ikm.komet.kview.klwindows.DynamicCardKlWindow;
import dev.ikm.komet.layout_engine.host.DynamicComponentCard;
import dev.ikm.komet.framework.controls.KonceptBadge;
import dev.ikm.komet.framework.controls.PeekPopover;
import dev.ikm.komet.kview.klwindows.genpurpose.GenPurposeKLWindow;
import dev.ikm.komet.kview.klwindows.genpurpose.GenPurposeKLWindowFactory;
import dev.ikm.komet.kview.lidr.mvvm.model.DataModelHelper;
import dev.ikm.komet.kview.mvvm.model.DragAndDropInfo;
import dev.ikm.komet.kview.mvvm.model.JournalNames;
import dev.ikm.komet.kview.mvvm.view.concept.ConceptNode;
import dev.ikm.komet.kview.mvvm.view.changes.ChangeReviewKlWindow;
import dev.ikm.komet.kview.mvvm.view.changes.UnpublishedChangesController;
import dev.ikm.komet.kview.mvvm.view.genpurpose.GenPurposeWindowView;
import dev.ikm.komet.kview.mvvm.view.trash.TrashTray;
import dev.ikm.komet.kview.mvvm.view.navigation.ConceptPatternNavController;
import dev.ikm.komet.kview.mvvm.view.progress.ProgressController;
import dev.ikm.komet.kview.mvvm.view.reasoner.NextGenReasonerController;
import dev.ikm.komet.kview.mvvm.view.search.NextGenSearchController;
import dev.ikm.komet.kview.mvvm.view.settings.SettingsDialog;
import dev.ikm.komet.kview.mvvm.viewmodel.JournalViewModel;
import dev.ikm.komet.kview.mvvm.viewmodel.NextGenSearchViewModel;
import dev.ikm.komet.framework.dnd.KometClipboard;
import dev.ikm.komet.navigator.graph.GraphNavigatorNode;
import dev.ikm.komet.navigator.graph.ViewNavigator;
import dev.ikm.komet.preferences.KometPreferences;
import dev.ikm.komet.preferences.KometPreferencesImpl;
import dev.ikm.komet.preferences.NidTextEnum;
import dev.ikm.komet.progress.CompletionNodeFactory;
import dev.ikm.komet.progress.ProgressNodeFactory;
import dev.ikm.komet.reasoner.ReasonerResultsController;
import dev.ikm.komet.reasoner.ReasonerResultsNode;
import dev.ikm.komet.reasoner.ReasonerResultsNodeFactory;
import dev.ikm.komet.reasoner.StringWithOptionalConceptFacade;
import dev.ikm.komet.search.SearchNode;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.id.LongIds;
import dev.ikm.tinkar.common.id.PublicIdStringKey;
import dev.ikm.tinkar.common.id.PublicIds;
import dev.ikm.tinkar.common.service.PluggableService;
import dev.ikm.tinkar.common.service.TinkExecutor;
import dev.ikm.tinkar.common.util.uuid.UuidT5Generator;
import dev.ikm.tinkar.coordinate.stamp.calculator.LatestVersionSearchResult;
import dev.ikm.tinkar.coordinate.view.ViewCoordinateRecord;
import dev.ikm.tinkar.coordinate.view.calculator.ViewCalculatorWithCache;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import dev.ikm.tinkar.entity.ConceptEntity;
import dev.ikm.tinkar.entity.PatternEntity;
import dev.ikm.tinkar.terms.EntityProxy;
import dev.ikm.tinkar.terms.ProxyFactory;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import dev.ikm.tinkar.events.EvtBus;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.Subscriber;
import dev.ikm.tinkar.terms.ConceptFacade;
import dev.ikm.tinkar.terms.EntityFacade;
import dev.ikm.tinkar.terms.PatternFacade;
import dev.ikm.tinkar.terms.SemanticFacade;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.util.Duration;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuButton;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.DataFormat;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Subscription;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.HeaderDragType;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import org.carlfx.cognitive.loader.Config;
import org.carlfx.cognitive.loader.FXMLMvvmLoader;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.carlfx.cognitive.loader.JFXNode;
import org.eclipse.collections.api.factory.Lists;
import org.eclipse.collections.api.list.ImmutableList;
import org.eclipse.collections.api.list.MutableList;
import org.eclipse.collections.impl.utility.ArrayIterate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.prefs.*;

/**
 * This view is responsible for updating the kView journal window by loading a navigation panel
 * and a concept details panel. Activity streams are dynamically created to be used in context to a journal instance.
 * This makes the navigator (published data) able to update windows downstream such as the Concept Details Panel
 * This is associated with the FXML file journal.fxml.
 *
 * @see ConceptNode
 */
public class JournalController {
    private static final Logger LOG = LoggerFactory.getLogger(JournalController.class);

    /** The height of the journal header, and of the window buttons at its end when it is the title bar. */
    private static final double JOURNAL_HEADER_HEIGHT = 40;

    /** The room the caret takes past the end of the journal's name in its field. */
    private static final double NAME_CARET_ROOM = 4;

    @FXML
    private SeparatorMenuItem addContextMenuSeparator;

    /** Opens the faded legacy-window group at the end of the "+" menu. */
    @FXML
    private SeparatorMenuItem legacySeparator;

    /** The "+" menu's New Concept. */
    @FXML
    private MenuItem newMenuConceptItem;

    /** The "+" menu's New Pattern. */
    @FXML
    private MenuItem newMenuPatternItem;

    /** The "+" menu's New Concept (legacy). */
    @FXML
    private MenuItem newMenuLegacyConceptItem;

    /** The "+" menu's New Pattern (legacy). */
    @FXML
    private MenuItem newMenuLegacyPatternItem;

    /** The "+" menu's New LIDR Record (legacy). */
    @FXML
    private MenuItem newMenuLegacyLidrItem;

    @FXML
    private StackPane trayPaneContainer;

    /**
     * Top level journal root pane for Scene.
     */
    @FXML
    private BorderPane journalRootPane;

    @FXML
    private KLWorkspace workspace;

    /** Contains the canvas and, over it, this journal's {@linkplain #journalBody body} when it has one. */
    @FXML
    private StackPane journalBodyStack;

    @FXML
    private MenuItem newConceptMenuItem;

    /** The journal's header: the window's title bar where the stage is of the extended style. */
    @FXML
    private HeaderBar journalHeaderBar;

    /** The header's leading group: the application icon, the menus, the journal's name, then New. */
    @FXML
    private HBox headerLeftBox;

    /** The application icon at the start of the header; shown only when the header is the title bar. */
    @FXML
    private ImageView appIconView;

    /** The rule between the menu bar and the journal's name; there only while a menu bar is drawn in the header. */
    @FXML
    private Region headerMenusDivider;

    /** The rule between the journal's name and New. */
    @FXML
    private Region headerNameDivider;

    /** The journal's name in the header, then the partner control of a journal with a body. */
    @FXML
    private HBox journalNameBox;

    /** The header's trailing group: the coordinate button, Settings, the account, then the rule before the window's buttons. */
    @FXML
    private HBox headerRightBox;

    /** The header's account button: the author who is signed in. */
    @FXML
    private JournalAccountButton accountButton;

    /** Keeps the account button on the author of this journal's changes; released at shutdown. */
    private Subscription accountSubscription;

    /** The rule that sets the header's controls apart from the window's own buttons after them. */
    @FXML
    private Region headerWindowButtonsDivider;

    @FXML
    private VBox sidebarVBox;

    @FXML
    private TextField journalNameField;

    /** Keeps the header's name in step with the journal's live name; released at shutdown. */
    private Subscription journalNameSubscription;

    @FXML
    private ToggleGroup sidebarToggleGroup;

    private Pane navSlideoutTrayPane;

    private Pane searchSlideoutTrayPane;

    private Pane reasonerSlideoutTrayPane;

    private Pane conceptNavigatorSlideoutTrayPane;

    private Pane nexGenSearchSlideoutTrayPane;

    private Pane nextGenReasonerSlideoutTrayPane;

    private Pane unpublishedChangesSlideoutTrayPane;

    private NotificationPopup progressNotificationPopup;

    @FXML
    private MenuButton coordinatesMenuButton;

    private FilterOptionsPopup filterOptionsPopup;

    @FXML
    private Menu windowCoordinates;

    /** The sidebar's More button: stands for the legacy Search, Navigator and Reasoner trays, and is selected while one is open. */
    @FXML
    private SidebarMoreButton moreToggleButton;

    /** The legacy tray the More button stands for now: the one last chosen from its context menu. */
    private Pane legacyTrayPane;

    @FXML
    private ToggleButton navigatorToggleButton;

    @FXML
    private ToggleButton progressToggleButton;

    @FXML
    private ToggleButton nextGenSearchToggleButton;

    @FXML
    private ToggleButton nextGenReasonerToggleButton;

    @FXML
    private ToggleButton unpublishedChangesToggleButton;

    /** The change count on the unpublished-changes toggle; shown once there is a change. */
    @FXML
    private CountBadge unpublishedChangesBadge;

    /** The Trash toggle (KEC 2026-10-23): opens the tray of what cards moved to Komet's Trash. */
    @FXML
    private ToggleButton trashToggleButton;

    /** The count on the Trash toggle; shown once something is in the Trash. */
    @FXML
    private CountBadge trashBadge;

    private Pane trashSlideoutTrayPane;
    private TrashTray trashTray;

    /**
     * The Windows panel's toggle. It is in no toggle group: its panel opens under whichever tray the
     * sidebar's upper buttons have open, and stays as they change.
     */
    @FXML
    private ToggleButton windowsToggleButton;

    /** The count of this journal's windows on the Windows toggle; shown once there is a window. */
    @FXML
    private CountBadge windowsBadge;

    /** On the Windows button while a window waits for an answer. */
    private KlQuestionMark windowsQuestionMark;

    /** The column the trays are in: the upper buttons' tray in its top slot, the Windows panel in its bottom slot. */
    private JournalTrayColumn trayColumn;
    private JournalWindowsPanel windowsPanel;
    /** The journal's map as a card over the journal's bottom-right corner, there while {@link #mapOnJournal} is true. */
    private JournalMapCard mapCard;
    /**
     * Whether the journal's map is shown over the journal itself rather than in the Windows panel: it is
     * in one place at a time. True until the person takes the map off the journal; kept with the journal.
     */
    private final BooleanProperty mapOnJournal = new SimpleBooleanProperty(this, "mapOnJournal", true);
    /** Ends the flash of the Windows toggle, a moment after the map left the journal for its panel. */
    private final PauseTransition windowsToggleFlash = new PauseTransition(Duration.seconds(2));
    /** The window the person last worked in, which the Windows panel marks; null once it is closed. */
    private ChapterKlWindow<Pane> lastFocusedWindow;
    /** True from the moment a fresh read of the Windows panel's list and the journal's maps is queued until it has run. */
    private boolean windowsPanelAndJournalMapsRefreshQueued;
    /** For each window of the journal, what follows it being moved or resized, for the Windows panel's map. */
    private final Map<ChapterKlWindow<Pane>, Subscription> windowPlaceSubscriptions = new HashMap<>();
    /** Follows the width of the tray open in the top slot, which the Windows panel under it takes. */
    private Subscription topTrayWidthSubscription = Subscription.EMPTY;

    /** Where a journal keeps whether its map is shown over the journal itself; absent, it is. */
    private static final String MAP_ON_JOURNAL_KEY = "map-on-journal";
    /** How far the map's card stands from the journal's right and bottom edges, clear of its scroll bars. */
    private static final double MAP_CARD_MARGIN = 20;
    /** Marks the Windows toggle as where the journal's map has just gone. */
    private static final PseudoClass MAP_MOVED = PseudoClass.getPseudoClass("map-moved");

    /** The narrowest a tray can be dragged to. */
    private static final double MIN_TRAY_WIDTH = 240;
    /** The width a tray being dragged wider always leaves to the workspace. */
    private static final double MIN_WORKSPACE_WIDTH = 200;
    /** The width of the strip on the open tray's right edge that drags it wider or narrower. */
    private static final double TRAY_RESIZE_GRIP_WIDTH = 8;
    /** Where a tray's panel keeps the preferred width it had before the user first resized it. */
    private static final String TRAY_DESIGNED_WIDTH_KEY = "journal.tray.designedWidth";

    /** The strip on the open tray's right edge; dragging it resizes that tray. */
    private Region trayResizeGrip;
    private double trayResizeStartX;
    private double trayResizeStartWidth;
    private double trayResizeMaxWidth;

    /** The trays plugins add to the sidebar, by their toggles, with the panes they slide in. */
    private final java.util.Map<Toggle, dev.ikm.komet.layout.tray.KlSidebarTray> pluginTrays = new java.util.HashMap<>();
    private final java.util.Map<Toggle, Pane> pluginTrayPanes = new java.util.HashMap<>();
    /** The entries plugins add to the sidebar that have no tray and open a window instead. */
    private final java.util.List<dev.ikm.komet.layout.tray.KlSidebarTray> pluginButtons = new java.util.ArrayList<>();

    @FXML
    private Button addButton;

    @FXML
    private ContextMenu addContextMenu;

    /** This journal's toast; {@link #toast()} answers an open journal's. */
    private Toast toast;

    /** Where this journal warns that a commit was not saved. */
    private Toast commitWarningToast;

    /**
     * The open journals, oldest first, for {@link #toast()}. A journal joins when its toast exists and
     * leaves at {@link #shutdown()}; a static field holding the last journal made instead kept that journal,
     * with every card on it, reachable after it closed.
     */
    private static final java.util.List<JournalController> OPEN_JOURNALS =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    static {
        InPlaceAlerts.setPresenter(alert -> {
            JournalController journal = openJournal();
            return CommitWarnings.show(alert, journal == null ? null : journal.commitWarningToast);
        });
        UnsentChanges.setOnReconnected(message -> Platform.runLater(() -> {
            JournalController journal = openJournal();
            CommitWarnings.showReconnected(message, journal == null ? null : journal.commitWarningToast);
        }));
    }

    /////////////////////////////////////////////////////////////////
    // Private Data
    /// //////////////////////////////////////////////////////////////

    private WindowSettings windowSettings;
    private KometPreferences nodePreferences;

    private final VBox progressPopupPane = new VBox();
    private Pane navigatorNodePanel;
    private Pane searchNodePanel;
    private Pane nextGenSearchPanel;

    private StackPane patternConceptNavigationPanel;

    private Pane nextGenReasonerPanel;

    private Pane unpublishedChangesPanel;

    private BorderPane reasonerNodePanel;

    private ActivityStream navigatorActivityStream;
    private ActivityStream searchActivityStream;
    private ActivityStream reasonerActivityStream;
    private UUID journalTopic;
    private final EvtBus journalEventBus = EvtBusFactory.getDefaultEvtBus();

    /**
     * What this journal shows in place of its canvas of windows, when it is a journal of one thing (a
     * document); {@code null} for a journal with a canvas. A journal with a body places no windows: what
     * would open one opens it in the {@linkplain #partner() partner journal}.
     */
    private KlJournalBody journalBody;
    /** In the header of a journal with a body: names the partner journal, shows it, and chooses another. */
    private MenuButton partnerMenuButton;
    private Subscriber<OpenJournalBodyEvent> openJournalBodyEventSubscriber;

    /** On a journal's preferences node: the class name of the {@link KlJournalBodyProvider} whose body it shows. */
    private static final String BODY_PROVIDER_KEY = "journal-body-provider";
    /** What the body is to show when it is first made; taken off the node once the body has it. */
    private static final String BODY_ARGUMENT_KEY = "journal-body-argument";
    /** The child node the body keeps its own state under. */
    private static final String BODY_NODE = "journal-body";
    /** The topic of the journal where the windows opened from this journal's body are placed. */
    private static final String PARTNER_JOURNAL_KEY = "partner-journal";
    private volatile boolean isSlideOutOpen = false;

    private final Executor VIRTUAL_TASK_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();
    private final List<PublicIdStringKey<ActivityStream>> activityStreams = new ArrayList<>();

    private Consumer<ToggleButton> reasonerToggleConsumer;

    private GraphNavigatorNode navigatorNode;
    private ObservableList<ChapterKlWindow<Pane>> journalWindows;

    private static final String NEXT_GEN_SEARCH_FXML_URL = "next-gen-search.fxml";

    private static final String CONCEPT_PATTERN_NAV_FXML_URL = "navigation-concept-pattern.fxml";

    private static final String NEXT_GEN_REASONER_FXML_URL = "reasoner.fxml";

    private static final String UNPUBLISHED_CHANGES_FXML_URL = "unpublished-changes.fxml";

    private NextGenReasonerController nextGenReasonserController;

    private UnpublishedChangesController unpublishedChangesController;

    private ConceptPatternNavController conceptPatternNavController;

    //////////////////// Subscribers /////////////////////////////////////////////////
    private Subscriber<MakeConceptWindowEvent> makeComponentWindowEventSubscriber;

    private Subscriber<MakePatternWindowEvent> makePatternWindowEventSubscriber;

    private Subscriber<MakeGenEditingWindowEvent> makeGenEditWindowEventSubscriber;

    private Subscriber<ShowNavigationalPanelEvent> showNavigationalPanelEventSubscriber;

    private Subscriber<CloseReasonerPanelEvent> closeReasonerPanelEventSubscriber;

    private Subscriber<RefreshCalculatorCacheEvent> refreshCalculatorEventSubscriber;

    private Subscriber<MakeKLWindowEvent> makeKLWindowEventSubscriber;
    /** The progress topic is application-wide; unsubscribed at {@link #shutdown()}, or it holds this journal. */
    private Subscriber<ProgressEvent> progressPopupSubscriber;

    private Subscriber<dev.ikm.komet.layout_engine.host.MakeCardWindowEvent> makeCardWindowEventSubscriber;
    /** Removes this journal's listing of its open windows; run at {@link #shutdown()}. */
    private Runnable journalWindowsRegistration = () -> { };
    //////////////////////////////////////////////////////////////////////////////////

    @InjectViewModel
    private NextGenSearchViewModel nextGenSearchViewModel;

    @InjectViewModel
    private JournalViewModel journalViewModel;

    private ObservableViewNoOverride windowView;
    private ObservableViewNoOverride journalViewCoordAsParent;
    private ViewProperties journalViewProperties;
    private final HashMap<String, MenuItem> windowTitleToMenuItem = new HashMap<>();

    /** The journal's child preferences node the assistant sidebar keeps its state under. */
    private static final String ASSISTANT_SIDEBAR_NODE = "assistant-sidebar";
    /** The assistant sidebar; empty when no plugin provides the assistant. */
    private Optional<dev.ikm.komet.layout.sidebar.KlAssistantSidebar> assistantSidebar = Optional.empty();

    /**
     * Called after JavaFX FXML DI has occurred. Any annotated items above should be valid.
     */
    @FXML
    public void initialize() {
        // Initialize journal topic (UUID) value
        journalTopic = journalViewModel.getPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC);

        journalRootPane.getProperties().put(CURRENT_JOURNAL_WINDOW_TOPIC, journalTopic);

        // The journal window is the top rung of every figure's expansion ladder. Stamping it here — the
        // same properties-map idiom the topic above uses — is what lets knowledge-layout offer the window
        // as an expansion target without depending on kview. Only a window has OS full screen beyond it;
        // whether a given figure may step out there is that figure's own choice.
        KlExpansionHost.mark(journalRootPane, () -> "Journal window", true);

        // Initialize the journal window view, which is provided in the WindowSettings
        windowView = journalViewModel.getPropertyValue(JournalViewModel.PARENT_VIEW_COORDINATES);
        journalViewProperties = journalOwnedView("JournalController.filterOptionsPopup");
        journalViewCoordAsParent = new ObservableViewNoOverride(journalViewProperties.nodeView());

        // Expose the journal's live coordinate as the journal-stratum KlContext on the workspace pane, so a
        // chapter window resolves it as its coordinate parent by walking the scene graph and establishes its
        // own coordinate childOf it (ike-issues#698, KB -> journal -> window).
        workspace.getProperties().put(KlPeerable.PropertyKeys.KL_CONTEXT,
                new JournalKlContext(journalViewProperties.nodeView()));

        // Every concept or pattern chip in the journal offers a peek at its card, its card as a window
        // beside the one it is in, and (a concept) its place in the navigator, on right-click.
        KonceptBadge.contributeMenuItems(workspace, this::componentMenuItems);

        // One shared View Options control everywhere: the journal differs only in its navigator (graph) and where
        // the popup is anchored (beneath the toolbar button); commit-on-Apply and the rest come from the shared
        // ViewOptionsPopupHelper (ike-issues#681).
        filterOptionsPopup = ViewOptionsPopupHelper.setupViewCoordinateOptionsPopup(
                journalViewProperties,
                FilterOptionsPopup.FILTER_TYPE.JOURNAL_VIEW,
                coordinatesMenuButton,
                vp -> new GraphFilterOptionsNavigator(new ViewNavigator(vp.nodeView())),
                popup -> {
                    // Under the button's plate. The button is at the header's end, so the popup opens
                    // from there and is moved to end where the plate does once its width is known.
                    Node plate = coordinatesMenuButton.getParent();
                    Bounds plateBounds = plate.localToScreen(plate.getLayoutBounds());
                    popup.show(coordinatesMenuButton, plateBounds.getMinX(), plateBounds.getMaxY() + 2);
                    if (popup.getWidth() > 0) {
                        popup.setX(Math.max(journalRootPane.localToScreen(0, 0).getX(),
                                plateBounds.getMaxX() - popup.getWidth()));
                    }
                },
                () -> { /* journal windows re-render reactively on the nodeView change */ });
        // FIXME remove the menu option for parent view coordinate
        coordinatesMenuButton.getItems().remove(windowCoordinates);

        // Initialize the journal windows list
        journalWindows = FXCollections.unmodifiableObservableList(workspace.getWindows());
        // The component of the window that holds keyboard focus, which the concept navigator marks.
        workspace.sceneProperty().flatMap(Scene::focusOwnerProperty).subscribe(this::updateFocusedWindowComponent);
        workspace.getWindows().subscribe(this::clearFocusedWindowComponentIfClosed);

        // The side panel's identicons come and go on a shortcut, from anywhere in this journal window.
        journalRootPane.sceneProperty().subscribe(scene -> {
            if (scene != null) {
                scene.getAccelerators().put(KometShortcuts.TOGGLE_SIDE_PANEL_IDENTICONS,
                        JournalController::toggleSidePanelIdenticons);
            }
        });

        reasonerNodePanel = new BorderPane();
        progressPopupPane.getStyleClass().add("progress-popup-pane");

        createTrayPanes();
        setupSidebarIcons();
        setupMoreButton();
        loadWindowsPanel();

        // The assistant sidebar: collapsed, a button over the workspace's top-right corner; expanded, a
        // pane in the window's right slot. Its state lives under this journal's own preferences node.
        assistantSidebar = dev.ikm.komet.layout.sidebar.KlAssistantSidebar.install(journalRootPane,
                () -> journalBody == null ? workspace : journalBody.workingArea(),
                getJournalPreferences(journalTopic).node(ASSISTANT_SIDEBAR_NODE),
                journalOwnedView("JournalController.assistantSidebar"), journalTopic);
        assistantSidebar.ifPresent(sidebar ->
                sidebar.hostNameProperty().bind(JournalNames.get().nameProperty(journalTopic)));

        // When user clicks on sidebar tray's toggle buttons.
        sidebarToggleGroup.selectedToggleProperty().addListener((observableValue, oldValue, newValue) -> {

            // slide in previous panel
            slideIn(oldValue);

            // slide out new panel selected
            slideOut(newValue);

            // the resize grip is there only while a tray is open
            trayResizeGrip.setVisible(newValue != null && getCurrentSideBarSelection(newValue) != null);

            // the Windows panel under the tray is as wide as the tray
            followTopTrayWidth(newValue);

            // the tray has a minimize button in its corner while the pointer is over it
            trayColumn.setTopMinimizable(takesMinimizeButton(newValue));
        });

        setupJournalHeader();
        setupAccountButton();
        setupJournalNameEditor();
        journalWindows.addListener((ListChangeListener<ChapterKlWindow<Pane>>) change -> {
            while (change.next()) {
                PrefX journalWindowPref = PrefX.create();
                journalWindowPref.setValue(WINDOW_COUNT, journalWindows.size());
                journalWindowPref.setValue(JOURNAL_TOPIC, getJournalTopic());
                journalWindowPref.setValue(JOURNAL_DIR_NAME, getJournalDirName());

                journalEventBus.publish(JOURNAL_TOPIC,
                        new JournalTileEvent(this, UPDATE_JOURNAL_TILE, journalWindowPref));
            }
        });
        reasonerToggleConsumer = createReasonerToggleConsumer();

        makeComponentWindowEventSubscriber = evt -> {
            if (sentToPartner(evt)) {
                return;
            }
            EntityFacade entityFacade = evt.getEntityFacade();
            if (entityFacade instanceof ConceptFacade conceptFacade) {
                createConceptWindow(conceptFacade, NID_TEXT, null);
            } else if (entityFacade instanceof PatternFacade patternFacade) {
                // TODO is this used??  The makePatternWindowEventSubscriber below is handling the event to create the Pattern Window
                createPatternWindow(patternFacade, journalViewProperties);
            } else if (entityFacade instanceof SemanticFacade semanticFacade) {
                // TODO is this used??  The makeGenEditWindowEventSubscriber below is handling the event to create the Semantic (GenEdit) Window
                createGenEditWindow(semanticFacade, journalViewProperties, false);
            }
        };
        journalEventBus.subscribe(journalTopic, MakeConceptWindowEvent.class, makeComponentWindowEventSubscriber);

        makeKLWindowEventSubscriber = evt -> {
            // A peek is shown where the person is; every other window of a journal with a body is its partner's.
            if (evt.getEventType() != MakeKLWindowEvent.PEEK_STANDARD_WINDOW && sentToPartner(evt)) {
                return;
            }
            if (evt.getEventType() == MakeKLWindowEvent.OPEN_STANDARD_WINDOW) {
                newCreateStandardKLWindow(evt.getEntityFacade(), evt.getWindowTitle(), evt.getNear());
            } else if (evt.getEventType() == MakeKLWindowEvent.PEEK_STANDARD_WINDOW) {
                peekStandardKLWindow(evt.getEntityFacade(), evt.getWindowTitle(), evt.getNear());
            } else if (evt.getEventType() == MakeKLWindowEvent.VIEW_STANDARD_WINDOW) {
                viewStandardKLWindow(evt.getEntityFacade(), evt.getWindowTitle(), evt.getViewProperties());
            } else {
                newCreateGenPurposeKLWindow(evt.getEntityFacade(), evt.getWindowTitle());
            }
        };
        journalEventBus.subscribe(journalTopic, MakeKLWindowEvent.class, makeKLWindowEventSubscriber);

        // Focus-or-create for provider-contributed cards (ike-issues#1044): one editing
        // surface per card kind — front the open window, else create it.
        makeCardWindowEventSubscriber = evt -> {
            if (sentToPartner(evt)) {
                return;
            }
            if (evt.getEventType() == dev.ikm.komet.layout_engine.host.MakeCardWindowEvent.CREATE_NEW) {
                createCardWindow(evt);
            } else if (evt.getEventType() == dev.ikm.komet.layout_engine.host.MakeCardWindowEvent.FOCUS_OR_REOPEN) {
                focusOrReopenTile(evt.getTile(), evt.getOnCreated());
            } else {
                focusOrCreateCardWindow(evt.getProviderClassName());
            }
        };
        journalEventBus.subscribe(journalTopic,
                dev.ikm.komet.layout_engine.host.MakeCardWindowEvent.class,
                makeCardWindowEventSubscriber);
        // What is open on this journal, for what asks from outside it (the Komet Assistant).
        journalWindowsRegistration = dev.ikm.komet.layout_engine.host.JournalWindows.register(journalTopic,
                this::openWindows);

        makePatternWindowEventSubscriber = evt -> {
            if (!sentToPartner(evt)) {
                createPatternWindow(evt.getPatternFacade(), evt.getViewProperties());
            }
        };
        journalEventBus.subscribe(journalTopic, MakePatternWindowEvent.class, makePatternWindowEventSubscriber);

        // Listening for when a General authoring Window needs to be summoned.
        makeGenEditWindowEventSubscriber = evt -> {
            if (sentToPartner(evt)) {
                return;
            }
            // A semantic opens in the standard KL Semantic window; a pattern passed as the component
            // is a right click > new semantic, which opens that window to create a semantic of the
            // pattern. The classic general editing window stays reachable through alt + double
            // click (see makeComponentWindowEventSubscriber) and, to create a semantic, through
            // the classic entry of the right click menu.
            if (evt.getEventType() == MakeGenEditingWindowEvent.OPEN_CLASSIC_GEN_AUTHORING) {
                // The properties panel opens with the window: the semantic is created there.
                createGenEditWindow(evt.getComponent(), evt.getViewProperties(), true);
            } else {
                newCreateSemanticKLWindow(evt.getComponent());
            }
        };

        journalEventBus.subscribe(journalTopic, MakeGenEditingWindowEvent.class, makeGenEditWindowEventSubscriber);

        // A new journal that shows one thing, with this journal as its partner.
        openJournalBodyEventSubscriber = this::openJournalWithBody;
        journalEventBus.subscribe(journalTopic, OpenJournalBodyEvent.class, openJournalBodyEventSubscriber);

        showNavigationalPanelEventSubscriber = evt -> {
            navigatorToggleButton.setSelected(true);
            // expand and select concept in conceptNavigator
            conceptPatternNavController.showConcept(evt.getConceptFacade().nid());

            // toggle CONCEPTS inside conceptPatternNavController
            conceptPatternNavController.toggleConcepts();
        };
        journalEventBus.subscribe(journalTopic, ShowNavigationalPanelEvent.class, showNavigationalPanelEventSubscriber);

        // listening to the event fired when the user clicks the 'X' on the reasoner slide out
        // and wire into the toggle group because we already have a listener on this property
        closeReasonerPanelEventSubscriber = evt -> sidebarToggleGroup.selectToggle(null);
        journalEventBus.subscribe(JOURNAL_TOPIC, CloseReasonerPanelEvent.class, closeReasonerPanelEventSubscriber);

        // initialize drag and drop for search results of next gen search
        setupDragNDrop(workspace);

        // Drop a concept on the Navigator launcher icon to open the navigator and navigate to that concept.
        setupNavigatorIconDropTarget();

        // Hide the progress toggle button by default
        progressToggleButton.setVisible(false);

        // Listen for progress tasks
        setupProgressListener();

        workspace.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onMouseClickedOnDesktopSurfacePane);

        // Refresh Concept navigator
        refreshCalculatorEventSubscriber = _ -> {
            // TODO Must refresh the cache or invalidate after a gitsync or import.
            getNavigatorNode().getController().refresh();
        };

        journalEventBus.subscribe(CALCULATOR_CACHE_TOPIC, RefreshCalculatorCacheEvent.class, refreshCalculatorEventSubscriber);

        // Over the pane the canvas is in, not the canvas: a journal of one thing hides its canvas, and the
        // toast must still have somewhere to show.
        toast = new Toast(journalBodyStack);
        commitWarningToast = CommitWarnings.toastOver(journalBodyStack);
        OPEN_JOURNALS.add(this);

        // New Concept, Pattern... Context Menu
        initContextMenuWithKLWindows();
    }

    private void initContextMenuWithKLWindows() {
        // The fixed entries' icons; a legacy entry shows the icon of the entry that supersedes it.
        newMenuConceptItem.setGraphic(createNewMenuIcon(KlMenuIcons.CONCEPT));
        newMenuPatternItem.setGraphic(createNewMenuIcon(KlMenuIcons.PATTERN));
        newMenuLegacyConceptItem.setGraphic(createNewMenuIcon(KlMenuIcons.CONCEPT));
        newMenuLegacyPatternItem.setGraphic(createNewMenuIcon(KlMenuIcons.PATTERN));
        newMenuLegacyLidrItem.setGraphic(createNewMenuIcon(KlMenuIcons.FLASK));

        final KometPreferences appPreferences = KometPreferencesImpl.getConfigurationRootPreferences();
        final KometPreferences klEditorAppPreferences = appPreferences.node(KL_EDITOR_APP);

        // Seed the standard windows (e.g. "Concept") so their definitions exist on disk before
        // any of their static "+"-menu entries is used.
        StandardEditorWindows.ensureStandardWindows(klEditorAppPreferences.node(KL_STANDARD_WINDOWS_DIR),
                journalViewProperties.calculator());

        List<String> editorWindows = klEditorAppPreferences.node(KL_USER_WINDOWS_DIR).getList(KL_EDITOR_WINDOWS);

        // Dynamic entries go between the static "New Concept"/"New Pattern" items and the
        // faded legacy group that closes the menu, so the deprecated windows always sit last.
        List<MenuItem> dynamicItems = new ArrayList<>();

        addContextMenuSeparator.setVisible(!editorWindows.isEmpty());
        for (String windowTitle : editorWindows) {
            KometIcon icon = KometIcon.create(KL_EDITABLE_VIEW, "icon-klcontext-menu");
            MenuItem windowMenuItem = new MenuItem(windowTitle, icon);
            windowTitleToMenuItem.put(windowTitle, windowMenuItem);
            dynamicItems.add(windowMenuItem);

            windowMenuItem.setOnAction(actionEvent -> newCreateGenPurposeKLWindow(null, windowTitle));

            windowTitleToMenuItem.put(windowTitle, windowMenuItem);

            // Parallel entry: realize the same designed layout as a kview-free DynamicCard.
            MenuItem dynamicCardMenuItem = new MenuItem(windowTitle + " — Dynamic Card",
                    KometIcon.create(KL_EDITABLE_VIEW, "icon-klcontext-menu"));
            // Open as a component-focusable card so an empty card shows the identicon + name drop target —
            // drag a concept onto it to focus the card (and populate its component areas).
            dynamicCardMenuItem.setOnAction(actionEvent -> newCreateDynamicComponentCardWindow(null, windowTitle));
            dynamicItems.add(dynamicCardMenuItem);
        }

        // Discover summonable tool areas (e.g. the Claude Assistant) contributed via
        // ServiceLoader as KlToolArea.Factory, and add a "+"-menu entry that opens each as
        // a tool window in the workspace. This is the next-gen replacement for legacy
        // KometNodeFactory panels, which are not reachable from the Journal workspace.
        boolean anyToolArea = false;
        for (var toolAreaFactory : PluggableService.load(KlToolArea.Factory.class)) {
            anyToolArea = true;
            MenuItem toolMenuItem = new MenuItem(toolAreaFactory.toolName(),
                    createNewMenuIcon(toolAreaFactory.getMenuIconShape()));
            toolMenuItem.setOnAction(actionEvent -> createToolAreaWindow(toolAreaFactory));
            dynamicItems.add(toolMenuItem);
        }
        // Discover plugin-contributed first-class cards (e.g. the Claude Assistant as a ClaudeCard),
        // ServiceLoader-discovered as KlCardProvider, and add a "+"-menu entry that opens each natively —
        // its own chrome + sandboxed prefs-node storage — via the generic CardKlWindow.
        for (var cardProvider : PluggableService.load(KlCardProvider.class)) {
            anyToolArea = true;
            MenuItem cardMenuItem = new MenuItem(cardProvider.cardName(),
                    createNewMenuIcon(cardProvider.getMenuIconShape()));
            cardMenuItem.setOnAction(actionEvent -> createCardWindow(cardProvider));
            dynamicItems.add(cardMenuItem);
        }
        if (anyToolArea) {
            addContextMenuSeparator.setVisible(true);
        }
        addContextMenu.getItems().addAll(addContextMenu.getItems().indexOf(legacySeparator), dynamicItems);

        // Journal tile lifecycle (ike-issues#1047): every card tile registered under this
        // journal — open or closed — with front, reopen, and true deletion. Content is
        // rebuilt on every popup so the states are live.
        tilesMenu = new Menu("Tiles", createNewMenuIcon(KlMenuIcons.TILES));
        addContextMenu.getItems().addAll(new SeparatorMenuItem(), tilesMenu);
    }

    private Menu tilesMenu;

    /**
     * The icon of an entry in the "+" menu.
     *
     * @param shape the icon's SVG path on a 16 by 16 grid, one of {@link KlMenuIcons} or a plugin's own,
     *              or an empty string for no icon
     * @return the icon, or {@code null} for an empty shape
     */
    private static Region createNewMenuIcon(String shape) {
        if (shape.isEmpty()) {
            return null;
        }
        SVGPath path = new SVGPath();
        path.setContent(shape);
        Region icon = new Region();
        icon.getStyleClass().add("new-menu-icon");
        icon.setShape(path);
        return icon;
    }

    /** Rebuilds the Tiles menu from the journal's card-window preference nodes. */
    private void rebuildTilesMenu() {
        if (tilesMenu == null) {
            return;
        }
        tilesMenu.getItems().clear();
        List<KometPreferences> tiles = new ArrayList<>();
        try {
            KometPreferences journalPreferences = getJournalPreferences(getJournalTopic());
            for (KometPreferences child : journalPreferences.children()) {
                if (child.name().startsWith(CardKlWindow.CARD_WINDOW_TYPE.getPrefix())) {
                    tiles.add(child);
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not enumerate card tiles for the Tiles menu", e);
        }
        if (tiles.isEmpty()) {
            MenuItem none = new MenuItem("No tiles yet");
            none.setDisable(true);
            tilesMenu.getItems().add(none);
            return;
        }
        Map<String, Long> labelCounts = tiles.stream().collect(
                java.util.stream.Collectors.groupingBy(this::tileLabel,
                        java.util.stream.Collectors.counting()));
        for (KometPreferences tile : tiles) {
            String label = tileLabel(tile);
            boolean open = findOpenCardWindow(tile.name()).isPresent();
            // The window-node tail — each tile is a distinct journal_card_<uuid> node —
            // appears only when labels collide; on unique labels it is clutter
            // (ike-issues#1046, KEC 2026-08-18).
            String identity = "";
            if (labelCounts.getOrDefault(label, 0L) > 1) {
                identity = " · " + (tile.name().length() > 4
                        ? tile.name().substring(tile.name().length() - 4) : tile.name());
            }
            Menu tileEntry = new Menu((open ? "● " : "○ ") + label + identity);
            MenuItem primary = new MenuItem(open ? "Show" : "Reopen");
            primary.setOnAction(e -> {
                if (open) {
                    findOpenCardWindow(tile.name()).ifPresent(window -> RevealWindowEvent.reveal(window.fxObject()));
                } else {
                    reopenCardWindow(tile);
                }
            });
            MenuItem delete = new MenuItem("Delete…");
            delete.setOnAction(e -> deleteCardTile(tile, label));
            tileEntry.getItems().addAll(primary, new SeparatorMenuItem(), delete);
            tilesMenu.getItems().add(tileEntry);
        }
    }

    /**
     * The tile's display label: cards mint it on their own CHILD node under the window
     * ({@code <window>/<CardClass>}), so the window's children are searched — the window
     * node itself never carries it (ike-issues#1046).
     */
    private String tileLabel(KometPreferences windowNode) {
        try {
            for (KometPreferences child : windowNode.children()) {
                String label = child.get(CardKlWindow.TILE_LABEL_KEY, "");
                if (!label.isBlank()) {
                    return label;
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read the tile label for {}", windowNode.name(), e);
        }
        return windowNode.name();
    }

    /** The open card window persisted under the given preferences node name, if any. */
    private Optional<CardKlWindow> findOpenCardWindow(String nodeName) {
        return workspace.getWindows().stream()
                .filter(window -> window instanceof CardKlWindow cardWindow
                        && nodeName.equals(cardWindow.preferencesNodeName()))
                .map(window -> (CardKlWindow) window)
                .findFirst();
    }

    /** Reopens a closed card tile from its surviving preferences node — full state back. */
    private void reopenCardWindow(KometPreferences tile) {
        reopenedCardWindow(tile);
    }

    /** Reopens a closed card tile, as {@link #reopenCardWindow} does, and gives its window. */
    private Optional<CardKlWindow> reopenedCardWindow(KometPreferences tile) {
        try {
            tile.putUuid(JOURNAL_TOPIC, getJournalTopic());
            ViewProperties viewProperties =
                    journalOwnedView("JournalController.reopenCardWindow");
            CardKlWindow window = CardKlWindow.restore(tile, viewProperties);
            setupWorkspaceWindow(window);
            return Optional.of(window);
        } catch (Exception e) {
            LOG.error("Could not reopen card tile {}", tile.name(), e);
            return Optional.empty();
        }
    }

    /**
     * Fronts the open card window of the named tile, or reopens the tile when it is closed
     * ({@code MakeCardWindowEvent.FOCUS_OR_REOPEN}): Show and Reopen of the Tiles menu, asked for
     * from outside the journal.
     *
     * @param tileName the tile's preferences node name, a child of this journal's node
     * @param onShown  receives the tile's card once its window is on the workspace; may be null
     */
    private void focusOrReopenTile(String tileName, Consumer<AbstractHostCard> onShown) {
        if (tileName == null || !tileName.startsWith(CardKlWindow.CARD_WINDOW_TYPE.getPrefix())) {
            LOG.warn("No card tile named {} to focus or reopen", tileName);
            return;
        }
        Optional<CardKlWindow> window = findOpenCardWindow(tileName);
        if (window.isPresent()) {
            RevealWindowEvent.reveal(window.get().fxObject());
        } else {
            try {
                KometPreferences journalPreferences = getJournalPreferences(getJournalTopic());
                if (!journalPreferences.nodeExists(tileName)) {
                    LOG.warn("This journal has no card tile named {} to reopen", tileName);
                    return;
                }
                window = reopenedCardWindow(journalPreferences.node(tileName));
            } catch (Exception e) {
                LOG.error("Could not reopen card tile {}", tileName, e);
                return;
            }
        }
        if (onShown != null) {
            window.ifPresent(shown -> onShown.accept(shown.card()));
        }
    }

    /**
     * The windows open on this journal's workspace, described for {@code JournalWindows}: a card's
     * title and Tiles-menu label, or the component a concept, pattern or semantic window shows. After
     * them comes what fills a journal: this journal's own body, and each journal of one thing that has
     * this journal as its partner.
     *
     * @return the windows, in the workspace's order, then what fills a journal
     */
    private List<dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow> openWindows() {
        List<dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow> open = new ArrayList<>();
        for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
            try {
                open.add(openWindow(window));
            } catch (RuntimeException e) {
                LOG.warn("Could not describe the open window {}", window.getWindowTopic(), e);
            }
        }
        // What fills a journal is not a window on a canvas, yet whoever asks what is open here needs to
        // know where it is: this journal's own body, and the journals this one is partner to, by name.
        if (journalBody != null) {
            open.add(new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow(
                    dev.ikm.komet.layout_engine.host.JournalWindows.FILLS_THIS_JOURNAL, getTitle(), "", List.of(), "", ""));
        }
        for (JournalController partnered : partneredBodies()) {
            open.add(new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow(
                    dev.ikm.komet.layout_engine.host.JournalWindows.FILLS_OWN_JOURNAL, partnered.getTitle(), "", List.of(), "", ""));
        }
        return open;
    }

    private dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow openWindow(ChapterKlWindow<Pane> window) {
        String tile = window instanceof AbstractChapterKlWindow<?> chapter ? chapter.preferencesNodeName() : "";
        return switch (window) {
            case CardKlWindow card -> new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow("card",
                    card.card().title(), tileLabelOrEmpty(card.preferences()), List.of(), card.providerClassName(), tile);
            case ToolCardKlWindow tool -> new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow("card",
                    tool.card().title(), "", List.of(), "", tile);
            case DynamicCardKlWindow dynamic -> new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow("layout",
                    dynamic.card().title(), "", uuids(dynamic.card().getReferenceComponent()), "", tile);
            case AbstractEntityChapterKlWindow entity -> new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow(
                    windowKind(entity.getWindowType()), "", "", uuids(entity.getEntityFacade()), "", tile);
            default -> new dev.ikm.komet.layout_engine.host.JournalWindows.OpenWindow(
                    windowKind(window.getWindowType()), "", "", List.of(), "", tile);
        };
    }

    /** What a window shows, in words: concept, pattern, semantic, or the window type's own name. */
    private static String windowKind(dev.ikm.komet.kview.klwindows.EntityKlWindowType type) {
        if (type == EntityKlWindowTypes.CONCEPT) {
            return "concept";
        } else if (type == EntityKlWindowTypes.PATTERN) {
            return "pattern";
        } else if (type == EntityKlWindowTypes.GEN_EDITING) {
            return "semantic";
        } else if (type == EntityKlWindowTypes.GEN_PURPOSE_KL) {
            return "layout";
        }
        return type == null ? "window" : type.toString().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** A component's UUIDs, none for a window that shows no component yet. */
    private static List<UUID> uuids(EntityFacade component) {
        if (component == null || component.publicId() == null) {
            return List.of();
        }
        return List.of(component.publicId().asUuidArray());
    }

    /** The tile's Tiles-menu label, or empty when its card minted none. */
    private String tileLabelOrEmpty(KometPreferences windowNode) {
        String label = windowNode == null ? "" : tileLabel(windowNode);
        return windowNode != null && label.equals(windowNode.name()) ? "" : label;
    }

    /** True deletion of a card tile — confirmed, closing it first when open. */
    private void deleteCardTile(KometPreferences tile, String label) {
        javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.CONFIRMATION,
                "Delete tile \"" + label + "\" and all of its content? This cannot be undone.",
                javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
        confirm.setHeaderText("Delete " + label);
        if (confirm.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                != javafx.scene.control.ButtonType.OK) {
            return;
        }
        Optional<CardKlWindow> openWindow = findOpenCardWindow(tile.name());
        if (openWindow.isPresent()) {
            workspace.getWindows().remove(openWindow.get());
            openWindow.get().delete();
            return;
        }
        try {
            KometPreferences parent = tile.parent();
            tile.removeNode();
            if (parent != null) {
                parent.flush();
            }
        } catch (Exception e) {
            LOG.error("Could not delete card tile {}", tile.name(), e);
        }
    }

    /**
     * Creates a tool-area window (e.g. the Claude Assistant) and adds it to the workspace. The area is
     * hosted in a kview-free, layout-engine {@link ToolCardKlWindow} (a sandboxed {@code ToolCard}) and is
     * handed the journal view so its in-process tools query the coordinate the user currently sees. Each
     * tool card keeps its own per-instance preferences, so two of the same tool never share state.
     *
     * @param toolAreaFactory the discovered tool-area factory selected from the "+" menu
     */
    private void createToolAreaWindow(KlToolArea.Factory toolAreaFactory) {
        ViewProperties viewProperties =
                journalOwnedView("JournalController.createToolAreaWindow");
        ToolCardKlWindow toolWindow =
                ToolCardKlWindow.create(journalTopic, toolAreaFactory, viewProperties, null);
        setupWorkspaceWindow(toolWindow);
    }

    /**
     * Fronts the open card window contributed by the named provider, or creates one when none
     * is open ({@code MakeCardWindowEvent.FOCUS_OR_CREATE}).
     *
     * @param providerClassName the {@code KlCardProvider} implementation class name naming the card kind
     */
    private void focusOrCreateCardWindow(String providerClassName) {
        for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
            if (window instanceof CardKlWindow cardWindow
                    && providerClassName.equals(cardWindow.providerClassName())) {
                RevealWindowEvent.reveal(cardWindow.fxObject());
                return;
            }
        }
        for (KlCardProvider provider : PluggableService.load(KlCardProvider.class)) {
            if (provider.getClass().getName().equals(providerClassName)) {
                createCardWindow(provider);
                return;
            }
        }
        LOG.warn("No card provider {} to focus or create", providerClassName);
    }

    /**
     * Creates a plugin-contributed first-class card window (e.g. the Claude Assistant as a {@code ClaudeCard})
     * and adds it to the workspace. The provider's card supplies its own chrome and sandboxed per-instance
     * prefs-node storage; the generic {@link CardKlWindow} only bridges it to the workspace.
     *
     * @param cardProvider the discovered card provider selected from the "+" menu
     */
    private void createCardWindow(KlCardProvider cardProvider) {
        setupWorkspaceWindow(newCardWindow(cardProvider));
    }

    private CardKlWindow newCardWindow(KlCardProvider cardProvider) {
        ViewProperties viewProperties =
                journalOwnedView("JournalController.createCardWindow");
        return CardKlWindow.create(journalTopic, cardProvider, viewProperties, null);
    }

    /**
     * Creates a new card window as a {@code MakeCardWindowEvent.CREATE_NEW} asks: beside the node it
     * names, at its authored size, and hands the card to the publisher once it is on the workspace.
     *
     * @param event the gesture
     */
    private void createCardWindow(dev.ikm.komet.layout_engine.host.MakeCardWindowEvent event) {
        for (KlCardProvider provider : PluggableService.load(KlCardProvider.class)) {
            if (provider.getClass().getName().equals(event.getProviderClassName())) {
                CardKlWindow window = newCardWindow(provider);
                placeNear(window, event.getNear());
                if (event.getAuthoredWidth() >= 0) {
                    window.fxObject().getProperties().put(KLWorkspace.WINDOW_AUTHORED_WIDTH_KEY, event.getAuthoredWidth());
                }
                if (event.getAuthoredHeight() >= 0) {
                    window.fxObject().getProperties().put(KLWorkspace.WINDOW_AUTHORED_HEIGHT_KEY, event.getAuthoredHeight());
                }
                setupWorkspaceWindow(window);
                if (event.getOnCreated() != null) {
                    event.getOnCreated().accept(window.card());
                }
                return;
            }
        }
        LOG.warn("No card provider {} to create", event.getProviderClassName());
    }

    /**
     * Makes the name in the journal header editable in place (ike-issues#1128). The header follows
     * the journal's live name, so a rename made from the landing-page card appears here too. Enter,
     * or moving focus away, renames the journal to the edited text; Escape restores the current name.
     * A blank name is rejected and the journal keeps its previous name.
     */
    private void setupJournalNameEditor() {
        final JournalNames journalNames = JournalNames.get();
        journalNameSubscription = journalNames.nameProperty(journalTopic).subscribe(journalNameField::setText);
        // Enter commits by giving the focus up; the name is then stored where focus is lost, once.
        journalNameField.setOnAction(_ -> journalRootPane.requestFocus());
        journalNameField.focusedProperty().subscribe((_, focused) -> {
            if (focused) {
                // Arriving by the keyboard or a click alike, the whole name is ready to be typed over.
                Platform.runLater(journalNameField::selectAll);
            } else {
                commitJournalName();
            }
        });
        journalNameField.addEventFilter(KeyEvent.KEY_PRESSED, keyEvent -> {
            if (keyEvent.getCode() == KeyCode.ESCAPE) {
                keyEvent.consume();
                journalNameField.setText(journalNames.name(journalTopic));
                journalRootPane.requestFocus();
            }
        });
    }

    /** Renames the journal to the header's text; a rejected (blank) name puts the current one back. */
    private void commitJournalName() {
        final JournalNames journalNames = JournalNames.get();
        final String currentName = journalNames.name(journalTopic);
        final String edited = journalNameField.getText();
        if (edited != null && edited.equals(currentName)) {
            return;
        }
        // The name as stored (trimmed) when accepted, the name the journal keeps when not.
        journalNameField.setText(journalNames.rename(journalTopic, edited).orElse(currentName));
        journalNameField.deselect();
    }

    /**
     * Puts the window's menu bar in the journal's header, after the application icon. Where the platform
     * shows the menu bar outside the window (a system menu bar), it takes no room here and the rule
     * after it is left out.
     *
     * @param menuBar the journal window's menu bar
     */
    public void setMenuBar(MenuBar menuBar) {
        Objects.requireNonNull(menuBar, "menuBar cannot be null");
        headerLeftBox.getChildren().removeIf(MenuBar.class::isInstance);
        menuBar.getStyleClass().add("journal-menu-bar");
        menuBar.setMinWidth(Region.USE_PREF_SIZE);       // in a narrow window the journal's name gives way instead
        // A menu bar flush with the window's top edge: its clicks are its own, not the title bar's.
        HeaderBar.setDragType(menuBar, HeaderDragType.NONE);
        headerLeftBox.getChildren().add(headerLeftBox.getChildren().indexOf(headerMenusDivider), menuBar);
        // A menu bar the platform shows outside the window is laid out with no width here.
        headerMenusDivider.visibleProperty().bind(menuBar.widthProperty().greaterThan(0));
        headerMenusDivider.managedProperty().bind(menuBar.widthProperty().greaterThan(0));
    }

    /**
     * Makes the journal's header the title bar of its window. Call it for a stage of the
     * {@link javafx.stage.StageStyle#EXTENDED} style, before the stage is shown: the header then carries
     * the application icon, and the window's own buttons are as tall as the header and set apart from
     * the journal's controls by a rule.
     *
     * @param stage   the journal's stage
     * @param appIcon the application icon to show at the start of the header; may be {@code null}
     */
    public void useHeaderAsTitleBar(Stage stage, Image appIcon) {
        Objects.requireNonNull(stage, "stage cannot be null");
        journalHeaderBar.getStyleClass().add("journal-title-bar");
        HeaderBar.setSystemButtonHeight(stage, JOURNAL_HEADER_HEIGHT);
        // The icon goes where a title bar has it, which is not at an end the window's buttons are on.
        final var leftInset = HeaderBar.leftSystemInsetProperty(stage);
        final var rightInset = HeaderBar.rightSystemInsetProperty(stage);
        if (appIcon != null) {
            appIconView.setImage(appIcon);
            final var iconShown = leftInset.map(inset -> inset.getWidth() <= 0).orElse(true);
            appIconView.visibleProperty().bind(iconShown);
            appIconView.managedProperty().bind(iconShown);
        }
        final var buttonsAtEnd = rightInset.map(inset -> inset.getWidth() > 0).orElse(false);
        headerWindowButtonsDivider.visibleProperty().bind(buttonsAtEnd);
        headerWindowButtonsDivider.managedProperty().bind(buttonsAtEnd);
    }

    /** Makes the name's field as wide as the name in it, so that what is after it in the header follows the name. */
    private void fitJournalNameFieldToName() {
        final Text name = new Text();
        name.fontProperty().bind(journalNameField.fontProperty());
        name.textProperty().bind(Bindings.when(journalNameField.textProperty().isEmpty())
                .then(journalNameField.promptTextProperty())
                .otherwise(journalNameField.textProperty()));
        journalNameField.prefWidthProperty().bind(Bindings.createDoubleBinding(() -> {
            final Insets insets = journalNameField.getInsets();
            return Math.ceil(name.getLayoutBounds().getWidth()) + insets.getLeft() + insets.getRight() + NAME_CARET_ROOM;
        }, name.layoutBoundsProperty(), journalNameField.insetsProperty()));
    }

    /** Shows the author of this journal's changes on the header's account button. */
    private void setupAccountButton() {
        accountSubscription = windowView.editCoordinate().authorForChangesProperty().subscribe(author ->
                accountButton.setAuthorName(
                        windowView.calculator().getPreferredDescriptionTextWithFallbackOrNid(author.nid())));
    }

    /** Sets the header up as a bar under a title bar; {@link #useHeaderAsTitleBar} makes it the title bar. */
    private void setupJournalHeader() {
        // The gaps between the header's controls move the window, as a title bar's blank parts do; the
        // controls themselves do not.
        HeaderBar.setDragType(headerLeftBox, HeaderDragType.DRAGGABLE);
        HeaderBar.setDragType(appIconView, HeaderDragType.DRAGGABLE);
        HeaderBar.setDragType(journalNameBox, HeaderDragType.DRAGGABLE);
        HeaderBar.setDragType(headerRightBox, HeaderDragType.DRAGGABLE);
        appIconView.setVisible(false);
        appIconView.setManaged(false);
        headerWindowButtonsDivider.setVisible(false);
        headerWindowButtonsDivider.setManaged(false);

        fitJournalNameFieldToName();
        // No rule after the name where there is no New after it (a journal with a body has none).
        headerNameDivider.visibleProperty().bind(addButton.visibleProperty());
        headerNameDivider.managedProperty().bind(addButton.visibleProperty());

        addHeaderShadow();

        // A window focuses its first control when it opens, which here is the name: it would open being edited.
        journalRootPane.sceneProperty().subscribe(scene -> {
            if (scene != null) {
                journalRootPane.requestFocus();
            }
        });
    }

    /**
     * Adds the shadow the header casts onto everything under it: the sidebar, the trays, the workspace and
     * the assistant, docked or maximized. One strip across the window, out of the root's layout and over all
     * of them. The workspace lies a level lower, and adds its own part to the shadow, in the FXML.
     */
    private void addHeaderShadow() {
        Region shadow = new Region();
        shadow.getStyleClass().add("journal-header-shadow");
        shadow.setMouseTransparent(true);
        shadow.setManaged(false);
        shadow.layoutYProperty().bind(journalHeaderBar.heightProperty());
        shadow.prefWidthProperty().bind(journalRootPane.widthProperty());
        // With no parent to lay it out, the strip takes its preferred size itself: its width is the
        // window's, its height the stylesheet's.
        shadow.prefWidthProperty().subscribe(shadow::autosize);
        shadow.prefHeightProperty().subscribe(shadow::autosize);
        journalRootPane.getChildren().add(shadow);
    }

    /**
     * Setup the controller to have a filter coordinates menu.  KometPreferences is required to create the
     * WindowSettings object, which is used to get access to the view that the filter coordinates are applied to.
     * @param nodePreferences The preferences for the Journal window
     */
    public void setup(KometPreferences nodePreferences) {
        this.nodePreferences = nodePreferences;
        this.windowSettings = journalViewModel.getPropertyValue(WINDOW_SETTINGS);

        ViewCalculatorWithCache viewCalculator = ViewCalculatorWithCache.getCalculator(windowView.toViewCoordinateRecord());

        TinkExecutor.threadPool().execute(TaskWrapper.make(new ViewMenuTask(viewCalculator, windowView, "JournalController"),
                (List<MenuItem> result) -> {
                    Platform.runLater(() -> windowCoordinates.getItems().addAll(result));
                }));

        windowSettings.getView().addListener((observable, oldValue, newValue) -> {
            ViewCalculatorWithCache listenerViewCalculator = ViewCalculatorWithCache.getCalculator(windowView.toViewCoordinateRecord());
            TinkExecutor.threadPool().execute(TaskWrapper.make(new ViewMenuTask(listenerViewCalculator, windowView, "JournalController"),
                    (List<MenuItem> result) ->
                            Platform.runLater(() -> {
                                var menuItems = windowCoordinates.getItems();
                                menuItems.clear();
                                menuItems.addAll(result);
                            })
            ));
        });
    }

    private void onMouseClickedOnDesktopSurfacePane(MouseEvent mouseEvent) {
        if (KLWorkspace.isEmptyAreaClick(mouseEvent)) {
            collapseTrayPanes();
        }
    }

    private void collapseTrayPanes() {
        Toggle selectedToggle = sidebarToggleGroup.getSelectedToggle();
        if (selectedToggle == null) { // There's no actual toggle button selected so no need to actually collapse anything
            return;
        }

        slideIn(selectedToggle);
        selectedToggle.setSelected(false);
    }

    private void createTrayPanes() {
        navSlideoutTrayPane = newTrayPane();
        searchSlideoutTrayPane = newTrayPane();
        reasonerSlideoutTrayPane = newTrayPane();
        conceptNavigatorSlideoutTrayPane = newTrayPane();

        // nexGenSearchSlideoutTrayPane
        nexGenSearchSlideoutTrayPane = new VerticallyFilledPane();
        nexGenSearchSlideoutTrayPane.setLayoutX(10);
        nexGenSearchSlideoutTrayPane.setLayoutY(10);
        nexGenSearchSlideoutTrayPane.setMaxHeight(Double.MAX_VALUE);

        // nextGenReasonerSlideoutTrayPane
        nextGenReasonerSlideoutTrayPane = new VerticallyFilledPane();
        nextGenReasonerSlideoutTrayPane.setLayoutX(10);
        nextGenReasonerSlideoutTrayPane.setLayoutY(10);
        nextGenReasonerSlideoutTrayPane.setMaxHeight(Double.MAX_VALUE);

        // unpublishedChangesSlideoutTrayPane
        unpublishedChangesSlideoutTrayPane = new VerticallyFilledPane();
        unpublishedChangesSlideoutTrayPane.setLayoutX(10);
        unpublishedChangesSlideoutTrayPane.setLayoutY(10);
        unpublishedChangesSlideoutTrayPane.setMaxHeight(Double.MAX_VALUE);

        // trashSlideoutTrayPane
        trashSlideoutTrayPane = new VerticallyFilledPane();
        trashSlideoutTrayPane.setLayoutX(10);
        trashSlideoutTrayPane.setLayoutY(10);
        trashSlideoutTrayPane.setMaxHeight(Double.MAX_VALUE);

        trayPaneContainer.getChildren().addAll(
                navSlideoutTrayPane,
                searchSlideoutTrayPane,
                reasonerSlideoutTrayPane,
                conceptNavigatorSlideoutTrayPane,
                nexGenSearchSlideoutTrayPane,
                nextGenReasonerSlideoutTrayPane,
                unpublishedChangesSlideoutTrayPane,
                trashSlideoutTrayPane
        );
        loadTrashPanel();
        loadPluginTrays();
        trayPaneContainer.getChildren().add(createTrayResizeGrip());
    }

    /**
     * Creates the strip that sits across the open tray's right edge. Dragging it sets the
     * preferred width of that tray's panel, so each tray keeps the width it was given. It is
     * shown only while a tray is open.
     */
    private Region createTrayResizeGrip() {
        trayResizeGrip = new Region();
        trayResizeGrip.getStyleClass().add("tray-resize-grip");
        trayResizeGrip.setCursor(Cursor.H_RESIZE);
        trayResizeGrip.setPrefWidth(TRAY_RESIZE_GRIP_WIDTH);
        trayResizeGrip.setMaxWidth(Region.USE_PREF_SIZE);
        trayResizeGrip.setMaxHeight(Double.MAX_VALUE);
        // Half over the tray, half over the workspace.
        trayResizeGrip.setTranslateX(TRAY_RESIZE_GRIP_WIDTH / 2);
        StackPane.setAlignment(trayResizeGrip, Pos.CENTER_RIGHT);
        trayResizeGrip.setVisible(false);
        trayResizeGrip.managedProperty().bind(trayResizeGrip.visibleProperty());

        trayResizeGrip.setOnMousePressed(mouseEvent -> {
            // The width the panel was designed with is kept the first time, for a double click to bring back.
            getOpenTrayPanel().getProperties().putIfAbsent(TRAY_DESIGNED_WIDTH_KEY, getOpenTrayPanel().getPrefWidth());
            trayResizeStartX = mouseEvent.getSceneX();
            trayResizeStartWidth = getOpenTrayPanel().getWidth();
            trayResizeMaxWidth = trayResizeStartWidth + Math.max(0, workspace.getWidth() - MIN_WORKSPACE_WIDTH);
            mouseEvent.consume();
        });
        trayResizeGrip.setOnMouseDragged(mouseEvent -> {
            double width = trayResizeStartWidth + mouseEvent.getSceneX() - trayResizeStartX;
            getOpenTrayPanel().setPrefWidth(Math.max(MIN_TRAY_WIDTH, Math.min(trayResizeMaxWidth, width)));
            mouseEvent.consume();
        });
        // A double click fits the tray to its content: the width its panel was designed with, plus
        // what the text that is cut off or wrapped at that width is missing, up to half the journal.
        trayResizeGrip.setOnMouseClicked(mouseEvent -> {
            if (mouseEvent.getButton() == MouseButton.PRIMARY && mouseEvent.getClickCount() == 2) {
                Region panel = getOpenTrayPanel();
                double widest = Math.min(trayResizeMaxWidth, journalRootPane.getWidth() / 2);
                // The panel is laid out at its designed width first, unseen, to find what is cut off there.
                panel.setPrefWidth((double) panel.getProperties().get(TRAY_DESIGNED_WIDTH_KEY));
                panel.getScene().getRoot().layout();
                double shortfall = TextFitUtils.getWidthShortfall(panel);
                if (shortfall > 0) {
                    panel.setPrefWidth(Math.max(panel.getWidth(), Math.min(widest, panel.getWidth() + shortfall)));
                }
            }
            mouseEvent.consume();
        });
        return trayResizeGrip;
    }

    /** The panel inside the tray that is open now. */
    private Region getOpenTrayPanel() {
        Pane trayPane = getCurrentSideBarSelection(sidebarToggleGroup.getSelectedToggle());
        return (Region) trayPane.getChildren().getFirst();
    }

    /**
     * Adds a sidebar toggle and a tray for each {@link dev.ikm.komet.layout.tray.KlSidebarTrayProvider},
     * or a button for one that has no tray, below the journal's own trays and before the More button. An
     * entry that cannot be made is logged and left out.
     */
    private void loadPluginTrays() {
        int at = sidebarVBox.getChildren().indexOf(moreToggleButton);
        for (dev.ikm.komet.layout.tray.KlSidebarTrayProvider provider : dev.ikm.komet.layout.tray.KlSidebarTrays.providers()) {
            try {
                dev.ikm.komet.layout.tray.KlSidebarTray tray = provider.create(journalTopic);
                if (tray.fxObject() == null) {
                    addSidebarButton(provider.toggleId(), provider.tooltip(), provider.iconShape(), tray, at++);
                } else {
                    addSidebarTray(provider.toggleId(), provider.tooltip(), provider.iconShape(), tray, at++);
                }
            } catch (RuntimeException e) {
                LOG.warn("Could not add the sidebar tray {}", provider.toggleId(), e);
            }
        }
        // The journal's own last tray: what the documents it is partner to name. Its toggle stands only
        // while this journal is partner to an open journal of a document.
        PartnerConceptsTray partnerConcepts = new PartnerConceptsTray(this);
        ToggleButton partnerConceptsToggle = addSidebarTray(PartnerConceptsTray.TOGGLE_ID, PartnerConceptsTray.TOOLTIP,
                PartnerConceptsTray.ICON, partnerConcepts, at);
        partnerConceptsToggle.visibleProperty().bind(partnerConcepts.hasDocumentsProperty());
        partnerConceptsToggle.managedProperty().bind(partnerConcepts.hasDocumentsProperty());
        partnerConcepts.hasDocumentsProperty().addListener((obs, had, has) -> {
            if (!has && partnerConceptsToggle.isSelected()) {
                partnerConceptsToggle.setSelected(false);          // its tray goes in with its toggle
            }
        });
        // The tray's chips get the journal's chip menu, as the canvas's do.
        KonceptBadge.contributeMenuItems(partnerConcepts.fxObject(), this::componentMenuItems);
    }

    /**
     * Adds a toggle to the left sidebar and the tray it slides out.
     *
     * @param toggleId  the toggle's node id
     * @param tooltip   the toggle's tooltip
     * @param iconShape the toggle's icon as an SVG path, drawn to fit a 20 by 20 box
     * @param tray      the tray
     * @param at        where among the sidebar's toggles it stands
     * @return the toggle
     */
    private ToggleButton addSidebarTray(String toggleId, String tooltip, String iconShape,
                                        dev.ikm.komet.layout.tray.KlSidebarTray tray, int at) {
        tray.view(windowView);
        Pane trayPane = new VerticallyFilledPane();
        trayPane.setLayoutX(10);
        trayPane.setLayoutY(10);
        trayPane.setMaxHeight(Double.MAX_VALUE);
        trayPaneContainer.getChildren().add(trayPane);
        setupSlideOutTrayPane(tray.fxObject(), trayPane);
        ToggleButton toggle = new ToggleButton("ToggleButton");
        drawSidebarEntry(toggle, toggleId, tooltip, iconShape, tray);
        toggle.setToggleGroup(sidebarToggleGroup);
        sidebarVBox.getChildren().add(at, toggle);
        pluginTrays.put(toggle, tray);
        pluginTrayPanes.put(toggle, trayPane);
        return toggle;
    }

    /**
     * Adds a button to the left sidebar for an entry that has no tray. A tray that is out stays out when
     * it is clicked.
     *
     * @param id        the button's node id
     * @param tooltip   the button's tooltip, which is its name as well
     * @param iconShape the button's icon as an SVG path, drawn to fit a 20 by 20 box
     * @param entry     the entry, which is told of each click
     * @param at        where among the sidebar's toggles it stands
     */
    private void addSidebarButton(String id, String tooltip, String iconShape,
                                  dev.ikm.komet.layout.tray.KlSidebarTray entry, int at) {
        entry.view(windowView);
        Button button = new Button(tooltip);
        drawSidebarEntry(button, id, tooltip, iconShape, entry);
        button.setOnAction(event -> entry.clicked(button));
        sidebarVBox.getChildren().add(at, button);
        pluginButtons.add(entry);
    }

    private static void drawSidebarEntry(javafx.scene.control.ButtonBase button, String id, String tooltip, String iconShape,
                                         dev.ikm.komet.layout.tray.KlSidebarTray entry) {
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        icon.setShape(createSidebarIconShape(iconShape));
        button.setId(id);
        button.setMnemonicParsing(false);
        button.setGraphic(withBadge(icon, entry.badge()));
        button.setTooltip(new javafx.scene.control.Tooltip(tooltip));
    }

    /**
     * A plugin tray's icon with its count riding the top-right corner, as on the Trash.
     *
     * @param icon  the toggle's icon
     * @param badge the tray's count, or null if it has none
     * @return the toggle's graphic: the icon alone for a tray with no count
     */
    private static Node withBadge(Region icon, javafx.beans.value.ObservableIntegerValue badge) {
        if (badge == null) {
            return icon;
        }
        CountBadge count = new CountBadge();
        count.countProperty().bind(badge);
        StackPane graphic = new StackPane(icon, count);
        graphic.getStyleClass().add("tray-graphic");
        return graphic;
    }

    private Pane newTrayPane() {
        Pane pane = new VerticallyFilledPane();
        pane.getStyleClass().add("slideout-tray-pane");
        return pane;
    }

    /**
     * Configures drag and drop event handling for the specified workspace node.
     * Sets up a chain of handlers to process different drag data formats (UUID arrays and entity-based drags)
     * with comprehensive error handling and logging.
     *
     * @param node the JavaFX node to enable drag and drop functionality on
     */
    private void setupDragNDrop(Node node) {
        node.setOnDragDropped(event -> {
            boolean success = false;
            try {
                Optional<Dragboard> dragboardOpt = Optional.of(event.getDragboard());
                success = dragboardOpt
                        .filter(db -> db.hasContent(CONCEPT_NAVIGATOR_DRAG_FORMAT))
                        .map(db -> handleConceptNavigatorDrag(db))
                        .or(() -> dragboardOpt
                                .filter(db -> db.hasContent(MULTI_PARENT_GRAPH_DRAG_FORMAT))
                                .map(db -> handleUuidArrayDrag(db, MULTI_PARENT_GRAPH_DRAG_FORMAT)))
                        .or(() -> dragboardOpt
                                .filter(db -> db.hasContent(COMPONENT_DRAG_FORMAT))
                                .map(db -> handleComponentDrag(db)))
                        .or(() -> dragboardOpt
                                .filter(Dragboard::hasString)
                                .map(db -> handleEntityDrag(event.getGestureSource(), db)))
                        .orElse(false);
            } catch (Exception ex) {
                LOG.error("Error while processing drag and drop: ", ex);
            }
            event.setDropCompleted(success);
            event.consume();
        });
    }

    /**
     * Wires the Navigator launcher toggle as a concept drop target: dropping a concept on it opens the
     * navigator panel (if not already open) and navigates it to that concept, by publishing the same
     * {@link ShowNavigationalPanelEvent} the search results use. The icon tints while a droppable concept
     * is over it.
     */
    private void setupNavigatorIconDropTarget() {
        navigatorToggleButton.setOnDragOver(event -> {
            if (conceptNidFromDragboard(event.getDragboard()) != null) {
                event.acceptTransferModes(TransferMode.COPY);
                setNavigatorIconHighlight(true);
            }
            event.consume();
        });
        navigatorToggleButton.setOnDragExited(event -> {
            setNavigatorIconHighlight(false);
            event.consume();
        });
        navigatorToggleButton.setOnDragDropped(event -> {
            Long nid = conceptNidFromDragboard(event.getDragboard());
            boolean success = false;
            if (nid != null) {
                journalEventBus.publish(journalTopic, new ShowNavigationalPanelEvent(navigatorToggleButton,
                        ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_CONCEPT,
                        EntityProxy.Concept.make(nid)));
                success = true;
            }
            setNavigatorIconHighlight(false);
            event.setDropCompleted(success);
            event.consume();
        });
    }

    /** The dropped concept's nid from a Komet concept dragboard, or null if it carries no concept. */
    private static Long conceptNidFromDragboard(Dragboard dragboard) {
        if (dragboard.hasContent(KometClipboard.KOMET_CONCEPT_PROXY)) {
            try {
                ConceptFacade proxy = ProxyFactory.fromXmlFragment(
                        (String) dragboard.getContent(KometClipboard.KOMET_CONCEPT_PROXY));
                return proxy.nid();
            } catch (RuntimeException ignored) {
                // malformed payload; treat as no concept
            }
        }
        return null;
    }

    /** The Navigator launcher's inline style captured before the drop highlight, restored after. */
    private String navigatorIconOriginalStyle;

    /** Toggles a drop-target tint on the Navigator launcher icon, preserving its existing inline style. */
    private void setNavigatorIconHighlight(boolean on) {
        if (on) {
            if (navigatorIconOriginalStyle == null) {
                navigatorIconOriginalStyle = navigatorToggleButton.getStyle();
            }
            navigatorToggleButton.setStyle((navigatorIconOriginalStyle == null ? "" : navigatorIconOriginalStyle)
                    + "; -fx-background-color: #00b4d8;");
        } else {
            navigatorToggleButton.setStyle(navigatorIconOriginalStyle == null ? "" : navigatorIconOriginalStyle);
            navigatorIconOriginalStyle = null;
        }
    }

    /**
     * Handles a drop when the Data Format is COMPONENT_DRAG_FORMAT,
     * which encodes a PublicId as a comma-separated list of UUID strings.
     *
     * @param dragboard the dragboard containing the encoded UUID string
     * @return true if a window was successfully created
     */
    private boolean handleComponentDrag(Dragboard dragboard) {
        String encoded = (String) dragboard.getContent(COMPONENT_DRAG_FORMAT);
        if (encoded == null || encoded.isBlank()) {
            return false;
        }
        try {
            createWindowFromUuids(decodeUuids(encoded));
            return true;
        } catch (IllegalArgumentException e) {
            LOG.error("Failed to parse UUIDs from ComponentItemNode drag: {}", encoded, e);
            return false;
        }
    }

    /**
     * Handles a drop from the next gen concept navigator: the dragboard carries the public id of each
     * concept dragged, as text, and a window opens for each.
     *
     * @param dragboard the dragboard of the drop
     * @return true if the dragboard carried at least one public id
     */
    private boolean handleConceptNavigatorDrag(Dragboard dragboard) {
        List<UUID[]> uuidArrays = KometClipboard.uuidArraysFrom(dragboard, CONCEPT_NAVIGATOR_DRAG_FORMAT);
        uuidArrays.forEach(this::createWindowFromUuids);
        return !uuidArrays.isEmpty();
    }

    /**
     * Processes drag operations containing UUID arrays from the classic navigator.
     * Extracts nested UUID arrays from the drag board content and creates corresponding windows
     * for each valid UUID array found.
     *
     * @param dragboard the JavaFX drag board containing the drag data
     * @param dataFormat the specific data format to extract
     * @return true if at least one window was successfully created, false otherwise
     */
    private boolean handleUuidArrayDrag(Dragboard dragboard, DataFormat dataFormat) {
        Object content = dragboard.getContent(dataFormat);
        if (!(content instanceof List<?> list) || list.isEmpty()) {
            return false;
        }

        ImmutableList<UUID[]> uuidArrays = extractUuidArrays(list).toImmutable();
        uuidArrays.forEach(this::createWindowFromUuids);
        return uuidArrays.notEmpty();
    }

    /**
     * Recursively extracts UUID arrays from a potentially nested list structure.
     * Handles arbitrary nesting levels commonly found in drag-and-drop data formats,
     * ignoring null values and unexpected item types with debug logging.
     *
     * @param list the list to process, may contain UUID arrays, nested lists, or other objects
     * @return mutable list containing all UUID arrays found at any nesting level
     */
    private MutableList<UUID[]> extractUuidArrays(List<?> list) {
        MutableList<UUID[]> result = Lists.mutable.empty();

        for (Object item : list) {
            switch (item) {
                case UUID[] uuids -> result.add(uuids);
                case List<?> nested -> result.addAll(extractUuidArrays(nested));
                case null -> LOG.debug("Ignoring null item in drag data");
                default -> LOG.debug("Ignoring unrecognized drag item: {}",
                        item.getClass().getSimpleName());
            }
        }

        return result;
    }

    /**
     * Processes entity-based drag operations from UI components like search results or tree cells.
     * The entity is the one the gesture source names; a source that names none (a koncept badge,
     * which drags itself whatever row it sits in) leaves it to the component proxy on the dragboard.
     *
     * @param gestureSource the UI component that initiated the drag operation
     * @param dragboard the dragboard of the drop
     * @return true if a window was successfully created, false if no valid entity was found
     */
    private boolean handleEntityDrag(Object gestureSource, Dragboard dragboard) {
        EntityFacade entity = extractEntityFromSource(gestureSource);
        if (entity == null) {
            entity = componentOnDragboard(dragboard);
        }
        if (entity != null) {
            createWindowFromEntity(entity);
            return true;
        }
        return false;
    }

    /** The component proxy formats a drop on the workspace reads, the dragged component's own kind first. */
    private static final List<DataFormat> DROPPED_COMPONENT_FORMATS = List.of(KometClipboard.KOMET_PATTERN_PROXY,
            KometClipboard.KOMET_SEMANTIC_PROXY, KometClipboard.KOMET_CONCEPT_PROXY);

    /**
     * The component a dragboard carries as a proxy, in the kind it was dragged as: a dragged semantic
     * also carries the concept it describes, so the concept is read last.
     *
     * @param dragboard the dragboard of the drop
     * @return the dragged pattern, semantic or concept, or null if the dragboard carries no proxy
     */
    private static EntityFacade componentOnDragboard(Dragboard dragboard) {
        for (DataFormat format : DROPPED_COMPONENT_FORMATS) {
            if (dragboard.hasContent(format)) {
                return ProxyFactory.fromXmlFragment((String) dragboard.getContent(format));
            }
        }
        return null;
    }

    /**
     * Extracts EntityFacade instances from various UI drag sources using type-specific logic.
     * Handles SearchResultCell components and Node objects with DragAndDropInfo user data,
     * delegating to specialized extraction methods for each source type.
     *
     * @param source the drag gesture source object, typically a UI component
     * @return the extracted EntityFacade, or null if the source type is unsupported or contains no valid entity
     */
    private EntityFacade extractEntityFromSource(Object source) {
        return switch (source) {
            case SearchResultCell cell -> extractFromSearchCell(cell);
            case Node node when node.getUserData() instanceof DragAndDropInfo info -> extractEntityFromDragInfo(info);
            default -> null;
        };
    }

    /**
     * Extracts EntityFacade from SearchResultCell items, handling both direct concept records
     * and semantic search results. For semantic results, attempts to find the associated
     * concept using the semantic's referenced component.
     *
     * @param cell the SearchResultCell containing the dragged search result
     * @return the extracted EntityFacade (typically ConceptFacade), or null if extraction fails
     */
    private EntityFacade extractFromSearchCell(SearchResultCell cell) {
        return switch (cell.getItem()) {
            case SearchPanelController.NidTextRecord record ->
                    ConceptFacade.make(record.nid());
            case LatestVersionSearchResult result when result.latestVersion().isPresent() ->
                    Entity.getConceptForSemantic(result.latestVersion().get().nid()).orElse(null);
            default -> null;
        };
    }

    /**
     * Opens the window for the entity identified by a UUID array dropped on the workspace, resolving
     * the entity and delegating to {@link #createWindowFromEntity(EntityFacade)}.
     *
     * @param uuids the UUID array identifying the entity to display in the new window
     */
    public void createWindowFromUuids(UUID[] uuids) {
        Entity<?> entity = EntityHandle.get(uuids).orNull();
        if (entity == null) {
            LOG.warn("No entity found for dropped UUID array: {}", ArrayIterate.makeString(uuids));
            return;
        }
        createWindowFromEntity(createFacadeForEntity(entity));
    }

    /**
     * Opens the window for an entity dropped on the workspace, mirroring what a double-click on the
     * same entity in the search results and navigators opens (ikmdev/komet-desktop#196): a concept
     * opens the standard KL {@link StandardEditorWindows#CONCEPT_WINDOW}, a pattern the standard KL
     * {@link StandardEditorWindows#PATTERN_WINDOW}, and a semantic the standard KL
     * {@link StandardEditorWindows#SEMANTIC_WINDOW}. The classic windows remain reachable through
     * alt + double-click.
     *
     * @param entityFacade the entity to display in the new window, or null to skip creation
     */
    private void createWindowFromEntity(EntityFacade entityFacade) {
        switch (entityFacade) {
            case ConceptFacade conceptFacade ->
                    newCreateStandardKLWindow(conceptFacade, StandardEditorWindows.CONCEPT_WINDOW);
            case PatternFacade patternFacade ->
                    newCreateStandardKLWindow(patternFacade, StandardEditorWindows.PATTERN_WINDOW);
            case SemanticFacade semanticFacade ->
                    newCreateSemanticKLWindow(semanticFacade);
            case null -> { }
            default -> throw new UnsupportedOperationException(
                    "Unsupported entity facade type: " + entityFacade.getClass().getSimpleName());
        }
    }

    /**
     * Subscribes to progress events (on {@code PROGRESS_TOPIC}) and displays a
     * {@link NotificationPopup} to show progress information.
     * <p>     * When a new {@link ProgressEvent} with the event type {@code SUMMON} is received,
     * this method:
     * <ul>
     *   <li>Creates and configures the {@link NotificationPopup} that displays the
     *       current progress tasks.</li>
     *   <li>Makes the {@code progressToggleButton} visible (so the user can manually
     *       show or hide the popup).</li>
     *   <li>Builds the progress user interface and attaches it to the popup.</li>
     * </ul>
     */
    private void setupProgressListener() {
        // Subscribe to progress events on the event bus
        progressPopupSubscriber = evt -> {
            // if SUMMON event type, load stuff and reference task to progress popup
            if (evt.getEventType() == SUMMON) {
                runOnFxThread(() -> {
                    // Make the toggle button visible so users can open the popover
                    progressToggleButton.setVisible(true);

                    Task<Void> task = evt.getTask();

                    // Build the UI (Pane + Controller) for the progress popup
                    JFXNode<Pane, ProgressController> progressJFXNode = createProgressBox(task, evt.getCancelButtonText());
                    ProgressController progressController = progressJFXNode.controller();
                    Pane progressPane = progressJFXNode.node();

                    // Create a new NotificationPopup to show the progress pane
                    progressNotificationPopup = new NotificationPopup(progressPopupPane);
                    progressNotificationPopup.setAnchorLocation(WINDOW_BOTTOM_LEFT);

                    // Hide popup when clicking on the progressPopupPane background (if autoHide is enabled)
                    progressPopupPane.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> {
                        if (e.getPickResult().getIntersectedNode() == progressPopupPane
                                && progressNotificationPopup.isAutoHide()) {
                            progressNotificationPopup.hide();
                        }
                    });

                    // Close button handler in the progress pane
                    progressController.getCloseProgressButton().setOnAction(actionEvent -> {
                        // Cancel the task
                        ProgressHelper.cancel(task);

                        // Remove the progress pane from the popup
                        progressPopupPane.getChildren().remove(progressPane);
                        if (progressPopupPane.getChildren().isEmpty()) {
                            progressToggleButton.setSelected(false);
                            progressToggleButton.setVisible(false);
                        }
                    });

                    progressNotificationPopup.setOnShown(windowEvent -> {
                        // Select the toggle button when the popup is shown
                        progressToggleButton.setSelected(true);
                    });

                    progressNotificationPopup.setOnHidden(windowEvent -> {
                        // Deselect the toggle button when the popup is hidden
                        progressToggleButton.setSelected(false);
                    });

                    progressToggleButton.setOnAction(actionEvent -> {
                        // Toggle button logic to show/hide the popup
                        if (progressToggleButton.isSelected()) {
                            if (progressNotificationPopup.isShowing()) {
                                progressNotificationPopup.hide();
                            } else {
                                progressNotificationPopup.show(progressToggleButton, this::supplyProgressPopupAnchorPoint);
                            }
                        } else {
                            progressNotificationPopup.hide();
                        }
                    });

                    // Before adding the progress UI to the popup's vertical container
                    // Check if we already have 4 progress panes and remove the oldest one if needed
                    if (progressPopupPane.getChildren().size() >= 4) {
                        // Remove the oldest progress pane (first child)
                        Node oldestPane = progressPopupPane.getChildren().getFirst();
                        progressPopupPane.getChildren().remove(oldestPane);
                    }

                    // Add the progress UI to the popup's vertical container
                    progressPopupPane.getChildren().add(progressPane);

                    // Show the progress popup immediately for this new task
                    progressNotificationPopup.show(progressToggleButton, this::supplyProgressPopupAnchorPoint);
                });
            }
        };
        journalEventBus.subscribe(PROGRESS_TOPIC, ProgressEvent.class, progressPopupSubscriber);
    }

    /**
     * Computes and returns the coordinates at which the progress popup
     * ({@link #progressNotificationPopup}) should be anchored, ensuring it appears to
     * the right of the {@code progressToggleButton} and near the lower edge of
     * the workspace.
     * <p>     * The resulting anchor point is used by {@link NotificationPopup#show(javafx.scene.Node, Supplier)}
     * or similar popup methods to place the popup on the screen.
     *
     * @return a {@code Point2D} representing the (X, Y) coordinates where the progress
     * popup should be anchored
     */
    private Point2D supplyProgressPopupAnchorPoint() {
        final Bounds progressToggleButtonScreenBounds =
                progressToggleButton.localToScreen(progressToggleButton.getBoundsInLocal());
        final Bounds workspaceScreenBounds = workspace.localToScreen(workspace.getBoundsInLocal());
        final double progressListVBoxPadding = 12.0;  // Padding around the progress list VBox

        // Adjust the progress popup’s height to fit within the workspace bounds.
        progressPopupPane.setPrefHeight(workspaceScreenBounds.getHeight() - (4 * progressListVBoxPadding - 4.0));

        // Position the popup to the right of the toggle button, near the bottom of the workspace.
        final double popupAnchorX = progressToggleButtonScreenBounds.getMinX()
                + progressToggleButton.getWidth() + progressListVBoxPadding;
        final double popupAnchorY = workspaceScreenBounds.getMaxY() - 2 * progressListVBoxPadding;
        return new Point2D(popupAnchorX, popupAnchorY);
    }

    private JFXNode<Pane, ProgressController> createProgressBox(Task<Void> task, String cancelButtonText) {
        // Create one inside the list for bump out
        // Inject Stamp view model into form.
        Config config = new Config(ProgressController.class.getResource("progress.fxml"))
                .updateViewModel("progressViewModel", (viewModel -> viewModel
                        .setPropertyValue(TASK_PROPERTY, task)
                        .setPropertyValue(CANCEL_BUTTON_TEXT_PROP, cancelButtonText))
                );

        return FXMLMvvmLoader.make(config);
    }

    /** Opens the app-wide Settings dialog. */
    @FXML
    private void openSettings() {
        SettingsDialog.show(journalRootPane.getScene().getWindow());
    }

    /**
     * Flips the app-wide side panel identicons setting, the one the Settings dialog edits, so every
     * journal follows and the choice is kept for the next launch.
     */
    private static void toggleSidePanelIdenticons() {
        KometSettings settings = KometSettings.get();
        settings.setShowSidePanelIdenticons(!settings.isShowSidePanelIdenticons());
    }

    public BorderPane getJournalRootPane() {
        return journalRootPane;
    }

    private void slideOut(Toggle toggleButton) {
        Pane trayPane = getCurrentSideBarSelection(toggleButton);
        if (trayPane == null) return;
        if (unpublishedChangesToggleButton.equals(toggleButton) && unpublishedChangesController != null) {
            // The list follows the store, but a look at it starts from a fresh read.
            unpublishedChangesController.refresh();
        }
        if (trashToggleButton.equals(toggleButton) && trashTray != null) {
            trashTray.refresh();
        }
        if (pluginTrays.containsKey(toggleButton)) {
            pluginTrays.get(toggleButton).shown();
        }
        SlideOutTrayHelper.slideOut(trayPane);
    }

    private Pane getCurrentSideBarSelection(Toggle selectedToggleButton) {
        if (navigatorToggleButton.equals(selectedToggleButton)) {
            return navSlideoutTrayPane;
        } else if (moreToggleButton.equals(selectedToggleButton)) {
            return legacyTrayPane;
        } else if (nextGenSearchToggleButton.equals(selectedToggleButton)) {
            return nexGenSearchSlideoutTrayPane;
        } else if (nextGenReasonerToggleButton.equals(selectedToggleButton)) {
            return nextGenReasonerSlideoutTrayPane;
        } else if (unpublishedChangesToggleButton.equals(selectedToggleButton)) {
            return unpublishedChangesSlideoutTrayPane;
        } else if (trashToggleButton.equals(selectedToggleButton)) {
            return trashSlideoutTrayPane;
        }
        return pluginTrayPanes.get(selectedToggleButton);
    }

    private void slideIn(Toggle toggleButton) {
        if (toggleButton == null) return;
        Pane trayPane = getCurrentSideBarSelection(toggleButton);
        if (trayPane == null) return;

        SlideOutTrayHelper.slideIn(trayPane);

    }

    public void shutdown() {
        // cleanup code here...
        LOG.info("Journal Window is shutting down...");
        OPEN_JOURNALS.remove(this);
        if (BODY_JOURNALS.remove(this)) {
            partnershipsChanged();
        }

        // The journal's view and its name outlive this window; stop the header following them.
        if (accountSubscription != null) {
            accountSubscription.unsubscribe();
            accountSubscription = null;
        }
        if (journalNameSubscription != null) {
            journalNameSubscription.unsubscribe();
            journalNameSubscription = null;
        }

        // remove the listener, the node and activity streams
        navigatorNode.getController().getTreeView().getSelectionModel().getSelectedItems().removeListener(navigatorNode.getSelectionListener());
        // The navigator follows application-wide state (the path map); released, it no longer holds this journal.
        navigatorNode.getController().shutdownInstance();
        navigatorNode = null;
        activityStreams.forEach(ActivityStreams::delete);

        journalEventBus.unsubscribe(journalTopic, ShowNavigationalPanelEvent.class, showNavigationalPanelEventSubscriber);
        journalEventBus.unsubscribe(journalTopic, MakeConceptWindowEvent.class, makeComponentWindowEventSubscriber);
        journalEventBus.unsubscribe(journalTopic, MakePatternWindowEvent.class, makePatternWindowEventSubscriber);
        journalEventBus.unsubscribe(journalTopic, MakeGenEditingWindowEvent.class, makeGenEditWindowEventSubscriber);
        journalEventBus.unsubscribe(JOURNAL_TOPIC, CloseReasonerPanelEvent.class, closeReasonerPanelEventSubscriber);
        journalEventBus.unsubscribe(CALCULATOR_CACHE_TOPIC, RefreshCalculatorCacheEvent.class, refreshCalculatorEventSubscriber);
        // Every subscription holds this journal until removed: the bus outlives it.
        journalEventBus.unsubscribe(journalTopic, MakeKLWindowEvent.class, makeKLWindowEventSubscriber);
        journalEventBus.unsubscribe(journalTopic, dev.ikm.komet.layout_engine.host.MakeCardWindowEvent.class,
                makeCardWindowEventSubscriber);
        journalEventBus.unsubscribe(journalTopic, OpenJournalBodyEvent.class, openJournalBodyEventSubscriber);
        if (partnerMenuButton != null) {
            partnerMenuButton.textProperty().unbind();   // the partner's name outlives this journal
        }
        if (journalBody != null) {
            journalBody.shutdown();
        }
        journalWindowsRegistration.run();
        if (progressPopupSubscriber != null) {
            journalEventBus.unsubscribe(PROGRESS_TOPIC, ProgressEvent.class, progressPopupSubscriber);
        }

        if (unpublishedChangesController != null) {
            unpublishedChangesController.shutdown();
        }
        if (conceptPatternNavController != null) {
            conceptPatternNavController.shutdown();
        }
        if (trashTray != null) {
            trashTray.shutdown();
        }
        pluginTrays.values().forEach(dev.ikm.komet.layout.tray.KlSidebarTray::shutdown);
        pluginButtons.forEach(dev.ikm.komet.layout.tray.KlSidebarTray::shutdown);
        assistantSidebar.ifPresent(dev.ikm.komet.layout.sidebar.KlAssistantSidebar::shutdown);

        // The journal's cards and its own view go with it: unbound, a card lets go of what outlives the
        // journal (the plugin Trash's listener lists, its workers), and the journal's view lets go of the
        // landing page's, which every journal's view overrides.
        for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
            KlCardAlerts.on(window.fxObject()).close();   // what it asks gets Cancel
            if (window instanceof CardKlWindow || window instanceof ToolCardKlWindow
                    || window instanceof DynamicCardKlWindow) {
                window.knowledgeLayoutUnbind();
            } else if (window instanceof AbstractEntityChapterKlWindow entityWindow) {
                // Concept, pattern, general-editing and LIDR windows: their controllers' bus subscriptions.
                entityWindow.releaseSubscriptions();
            }
        }
        journalNodes.forEach(KometNode::close);
        journalNodes.clear();
        journalOwnedViews.forEach(ViewProperties::dispose);
        journalOwnedViews.clear();
    }

    /**
     * Iterate through all available KometNodeFactories that will be displayed on the journal.
     * Note: Each journal will have a unique navigation activity stream, keyed on the journal's
     * topic — its identity — never its name, which is display text and need not be unique
     * (ike-issues#1127). The key also names the stream's persisted history node.
     *
     * @param navigationFactory A factory to create navigation view.
     * @param searchFactory     A factory to create a search bump out view.
     */
    public void launchKometFactoryNodes(KometNodeFactory navigationFactory,
                                        KometNodeFactory searchFactory) {
        // Generate a unique activity stream for a navigator for each journal launched. Children (window Panels will subscribe to them).
        String uniqueNavigatorTopic = "navigation-%s".formatted(journalTopic);
        UUID uuid = UuidT5Generator.get(uniqueNavigatorTopic);
        final PublicIdStringKey<ActivityStream> navigationActivityStreamKey = new PublicIdStringKey(PublicIds.of(uuid.toString()), uniqueNavigatorTopic);
        navigatorActivityStream = ActivityStreams.create(navigationActivityStreamKey);
        activityStreams.add(navigationActivityStreamKey);

        loadNavigationPanel(this.windowView);
        loadClassicConceptNavigatorPanel(navigationActivityStreamKey, this.windowView, navigationFactory);

        String uniqueSearchTopic = "search-%s".formatted(journalTopic);
        UUID uuidSearch = UuidT5Generator.get(uniqueSearchTopic);
        final PublicIdStringKey<ActivityStream> searchActivityStreamKey = new PublicIdStringKey(PublicIds.of(uuidSearch.toString()), uniqueSearchTopic);
        searchActivityStream = ActivityStreams.create(searchActivityStreamKey);

        loadSearchPanel(searchActivityStreamKey, windowView, searchFactory);
        loadReasonerPanel(ActivityStreams.REASONER, windowView);


        isSlideOutOpen = false;
    }

    public GraphNavigatorNode getNavigatorNode() {
        return navigatorNode;
    }

    /**
     * Add a Next Gen Search, currently tied to the "comment" left lav button
     */
    public void loadNextGenSearchPanel() {
        Config nextGenSearchConfig = new Config(NextGenSearchController.class.getResource(NEXT_GEN_SEARCH_FXML_URL))
                .updateViewModel("nextGenSearchViewModel", (nextGenSearchViewModel) ->
                            nextGenSearchViewModel.setPropertyValue(MODE, CREATE)
                                .setPropertyValue(VIEW_PROPERTIES, journalOwnedView("JournalController.loadNextGenSearchPanel"))
                                .setPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC, journalTopic)
                );

        JFXNode<Pane, NextGenSearchController> nextGenSearchJFXNode = FXMLMvvmLoader.make(nextGenSearchConfig);
        nextGenSearchPanel = nextGenSearchJFXNode.node();

        setupSlideOutTrayPane(nextGenSearchPanel, nexGenSearchSlideoutTrayPane);
    }

    /**
     * Add a Next Gen Reasoner Results, currently tied to the "bell" left nav button
     */
    public void loadNextGenReasonerPanel() {
        JFXNode<Pane, NextGenReasonerController> reasonerJFXNode = FXMLMvvmLoader.make(
                NextGenReasonerController.class.getResource(NEXT_GEN_REASONER_FXML_URL));

        nextGenReasonserController = reasonerJFXNode.controller();
        nextGenReasonerPanel = reasonerJFXNode.node();

        setupSlideOutTrayPane(nextGenReasonerPanel, nextGenReasonerSlideoutTrayPane);
    }

    /**
     * Adds the unpublished-changes tray, tied to the sidebar's pencil toggle: the components with
     * a version saved in an open transaction, and the buttons that publish or discard them all.
     * The toggle's badge shows the count.
     */
    public void loadUnpublishedChangesPanel() {
        FXMLLoader loader = new FXMLLoader(UnpublishedChangesController.class.getResource(UNPUBLISHED_CHANGES_FXML_URL));
        loader.setController(new UnpublishedChangesController(
                journalOwnedView("JournalController.loadUnpublishedChangesPanel"),
                journalTopic,
                this::setupWorkspaceWindow));
        try {
            unpublishedChangesPanel = loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("The unpublished-changes tray FXML failed to load", e);
        }
        unpublishedChangesController = loader.getController();
        // The tray is outside the workspace, so its chips get the journal's chip menu here.
        KonceptBadge.contributeMenuItems(unpublishedChangesPanel, this::componentMenuItems);

        unpublishedChangesBadge.countProperty().bind(unpublishedChangesController.changeCountProperty());

        setupSlideOutTrayPane(unpublishedChangesPanel, unpublishedChangesSlideoutTrayPane);
    }

    /**
     * Adds the Trash tray, tied to the sidebar's bin toggle: what cards moved to Komet's Trash,
     * with Put Back, Delete and Empty Trash. The toggle's badge shows the count.
     */
    private void loadTrashPanel() {
        trashTray = new TrashTray();
        trashBadge.countProperty().bind(trashTray.countProperty());
        setupSlideOutTrayPane(trashTray.fxObject(), trashSlideoutTrayPane);
    }

    /**
     * Adds the Windows panel, tied to the sidebar's Windows toggle: every window open on this journal,
     * to go to, bring here or close. The trays' container moves into a column that shows the panel
     * under whichever tray the sidebar's upper buttons have open, or alone over the column's whole
     * height. The toggle's badge shows how many windows the journal has.
     */
    private void loadWindowsPanel() {
        windowsPanel = new JournalWindowsPanel();
        windowsPanel.setOnGoTo(item -> findWindow(item).ifPresent(window -> RevealWindowEvent.reveal(window.fxObject())));
        windowsPanel.setOnBringHere(item -> findWindow(item).ifPresent(this::bringWindowIntoView));
        windowsPanel.setOnClose(item -> findWindow(item).ifPresent(ChapterKlWindow::close));
        windowsPanel.setOnCloseOthers(item -> closeWindows(window -> !item.id().equals(window.getWindowTopic())));
        windowsPanel.setOnCloseKind(item -> closeWindows(window -> describeWindow(window).kind().equals(item.kind())));
        windowsPanel.setOnCloseAll(() -> closeWindows(window -> true));
        windowsPanel.setOnPanTo(this::panJournalTo);
        windowsPanel.setOnMinimize(() -> windowsToggleButton.setSelected(false));

        trayColumn = new JournalTrayColumn();
        trayColumn.setOnMinimizeTop(() -> sidebarToggleGroup.selectToggle(null));
        BorderPane trayHolder = (BorderPane) trayPaneContainer.getParent();
        trayHolder.setLeft(trayColumn);
        trayColumn.setTop(trayPaneContainer);
        trayColumn.setBottom(windowsPanel);
        loadJournalMapCardOverWorkspace();
        windowsQuestionMark = new KlQuestionMark();
        StackPane.setAlignment(windowsQuestionMark, Pos.BOTTOM_RIGHT);
        ((StackPane) windowsToggleButton.getGraphic()).getChildren().add(windowsQuestionMark);

        windowsToggleButton.selectedProperty().subscribe(open -> {
            trayColumn.setBottomOpen(open);
            queueRefreshOfWindowsPanelAndJournalMaps();
        });

        // The panel is read again whenever what it shows may have changed: a window opened or closed,
        // moved or resized (its block on the map), the journal scrolled or resized (which windows are
        // in view), or the focus moved (which window is being worked in, and an edit to a name is
        // usually finished by then).
        workspace.getWindows().subscribe(this::onJournalWindowsChanged);
        onJournalWindowsChanged();
        workspace.viewportHvalueProperty().subscribe(value -> queueRefreshOfWindowsPanelAndJournalMaps());
        workspace.viewportVvalueProperty().subscribe(value -> queueRefreshOfWindowsPanelAndJournalMaps());
        workspace.widthProperty().subscribe(value -> queueRefreshOfWindowsPanelAndJournalMaps());
        workspace.heightProperty().subscribe(value -> queueRefreshOfWindowsPanelAndJournalMaps());
        workspace.sceneProperty().flatMap(Scene::focusOwnerProperty).subscribe(this::updateLastFocusedWindow);
    }

    /**
     * Adds the journal's map as a card over the journal's bottom-right corner, where it is unless the
     * person has taken it off. The map is in one place at a time: while the card shows, the Windows
     * panel keeps only the map's strip, and the button on that strip is the way to bring the card back
     * once it is dismissed. Dismissing leaves nothing on the journal; the Windows toggle is marked for
     * a moment, as where the map went.
     */
    private void loadJournalMapCardOverWorkspace() {
        final KometPreferences preferences = getJournalPreferences(journalTopic);
        mapOnJournal.set(preferences.getBoolean(MAP_ON_JOURNAL_KEY, true));

        mapCard = new JournalMapCard();
        JournalMap map = mapCard.getMap();
        map.setOnGoTo(item -> findWindow(item).ifPresent(window -> RevealWindowEvent.reveal(window.fxObject())));
        map.setOnPanTo(this::panJournalTo);
        // A row of the panel and a block of the card's map point at each other, as with the panel's own map.
        map.highlightedIdProperty().bind(windowsPanel.highlightedIdProperty());
        windowsPanel.journalMapHoveredIdProperty().bind(map.hoveredIdProperty());
        mapCard.setOnDismiss(() -> {
            mapOnJournal.set(false);
            flashWindowsToggleAfterMapDismissed();
        });
        // A journal of one thing has no canvas to map.
        mapCard.visibleProperty().bind(mapOnJournal.and(workspace.visibleProperty()));
        StackPane.setAlignment(mapCard, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(mapCard, new Insets(0, MAP_CARD_MARGIN, MAP_CARD_MARGIN, 0));
        journalBodyStack.getChildren().add(mapCard);

        windowsPanel.mapOnJournalProperty().bindBidirectional(mapOnJournal);
        windowsToggleFlash.setOnFinished(actionEvent -> windowsToggleButton.pseudoClassStateChanged(MAP_MOVED, false));
        mapOnJournal.subscribe((wasOnJournal, onJournal) -> {
            preferences.putBoolean(MAP_ON_JOURNAL_KEY, onJournal);
            try {
                preferences.flush();
            } catch (BackingStoreException e) {
                LOG.error("Could not save where the map of journal '{}' is shown", getTitle(), e);
            }
            queueRefreshOfWindowsPanelAndJournalMaps();
        });
    }

    /** Flashes the Windows toggle for a moment, unless its panel is open and shows where the map went itself. */
    private void flashWindowsToggleAfterMapDismissed() {
        if (windowsToggleButton.isSelected()) {
            return;
        }
        windowsToggleButton.pseudoClassStateChanged(MAP_MOVED, true);
        windowsToggleFlash.playFromStart();
    }

    /** Keeps the Windows toggle's badge and the panel's list in step with the workspace's windows. */
    private void onJournalWindowsChanged() {
        int count = workspace.getWindows().size();
        windowsBadge.setCount(count);
        if (lastFocusedWindow != null && !workspace.getWindows().contains(lastFocusedWindow)) {
            lastFocusedWindow = null;
        }
        windowPlaceSubscriptions.entrySet().removeIf(entry -> {
            boolean closed = !workspace.getWindows().contains(entry.getKey());
            if (closed) {
                entry.getValue().unsubscribe();
            }
            return closed;
        });
        workspace.getWindows().forEach(window -> windowPlaceSubscriptions.computeIfAbsent(window, this::watchWindowPlace));
        onWindowQuestionsChanged();
    }

    /** Asks for the Windows panel to be read again whenever a window is moved or resized. */
    private Subscription watchWindowPlace(ChapterKlWindow<Pane> window) {
        Pane pane = window.fxObject();
        return Subscription.combine(
                pane.layoutXProperty().subscribe(this::queueRefreshOfWindowsPanelAndJournalMaps),
                pane.layoutYProperty().subscribe(this::queueRefreshOfWindowsPanelAndJournalMaps),
                pane.widthProperty().subscribe(this::queueRefreshOfWindowsPanelAndJournalMaps),
                pane.heightProperty().subscribe(this::queueRefreshOfWindowsPanelAndJournalMaps),
                KlCardAlerts.on(pane).questionProperty().subscribe(question -> onWindowQuestionsChanged()));
    }

    /**
     * Marks the button of the Windows panel while a window waits for an answer, whether or not the panel is
     * open: the window may be out of view, and its question would be forgotten.
     */
    private void onWindowQuestionsChanged() {
        long waiting = workspace.getWindows().stream()
                .filter(window -> KlCardAlerts.on(window.fxObject()).isAsking()).count();
        String words = waiting == 0 ? null : waiting == 1 ? "1 waits for your answer" : waiting + " wait for your answer";
        windowsQuestionMark.setQuestion(words);
        // The button's own tooltip is the one shown, also over the mark.
        windowsToggleButton.getTooltip().setText(words == null ? "Windows" : "Windows: " + words);
        queueRefreshOfWindowsPanelAndJournalMaps();
    }

    /**
     * Remembers the window the focus owner is inside, for the Windows panel to mark. Focus anywhere
     * else changes nothing, so the window the person came from stays marked while they are in the
     * panel or a tray.
     */
    private void updateLastFocusedWindow(Node focusOwner) {
        for (Node node = focusOwner; node != null; node = node.getParent()) {
            for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
                if (window.fxObject() == node) {
                    lastFocusedWindow = window;
                }
            }
        }
        queueRefreshOfWindowsPanelAndJournalMaps();
    }

    /**
     * Asks for the Windows panel's list and the journal's map to be read again, once, after what is
     * happening now. Nothing is read while the panel is closed and the map is not on the journal:
     * opening the panel, or putting the map on the journal, asks again.
     */
    private void queueRefreshOfWindowsPanelAndJournalMaps() {
        if (windowsPanelAndJournalMapsRefreshQueued || !(windowsToggleButton.isSelected() || mapOnJournal.get())) {
            return;
        }
        windowsPanelAndJournalMapsRefreshQueued = true;
        Platform.runLater(this::refreshWindowsPanelAndJournalMaps);
    }

    private void refreshWindowsPanelAndJournalMaps() {
        windowsPanelAndJournalMapsRefreshQueued = false;
        Region desktop = getJournalDesktop();
        if (desktop == null || workspace.lookup(".viewport") == null) {
            // Asked before the workspace has drawn itself, as the map on the journal can: its first
            // layout asks again.
            return;
        }
        List<JournalWindowItem> items = workspace.getWindows().stream().map(this::describeWindow).toList();
        if (!items.equals(windowsPanel.getItems())) {
            windowsPanel.getItems().setAll(items);
        }
        Bounds visible = getVisibleJournalBounds();
        windowsPanel.setJournalWidth(desktop.getWidth());
        windowsPanel.setJournalHeight(desktop.getHeight());
        windowsPanel.setVisibleJournalBounds(visible);
        JournalMap map = mapCard.getMap();
        if (!items.equals(map.getItems())) {
            map.getItems().setAll(items);
        }
        map.setJournalWidth(desktop.getWidth());
        map.setJournalHeight(desktop.getHeight());
        map.setVisibleJournalBounds(visible);
    }

    /** The pane the journal's windows are on: the whole journal, of which the workspace shows a part. */
    private Region getJournalDesktop() {
        return (Region) workspace.lookup("." + KLWorkspace.DESKTOP_PANE_STYLE_CLASS);
    }

    /** The part of the journal on screen, in the coordinates of the pane its windows are on. */
    private Bounds getVisibleJournalBounds() {
        Node viewport = workspace.lookup(".viewport");
        return getJournalDesktop().sceneToLocal(viewport.localToScene(viewport.getLayoutBounds()));
    }

    /**
     * Scrolls the journal so that a point of it is at the top-left corner of the part on screen, as
     * the Windows panel's map asks while its rectangle is dragged.
     */
    private void panJournalTo(Point2D corner) {
        Region desktop = getJournalDesktop();
        Bounds visible = getVisibleJournalBounds();
        double maxX = desktop.getWidth() - visible.getWidth();
        double maxY = desktop.getHeight() - visible.getHeight();
        workspace.setViewportHvalue(maxX > 0 ? Math.clamp(corner.getX() / maxX, 0, 1) : 0);
        workspace.setViewportVvalue(maxY > 0 ? Math.clamp(corner.getY() / maxY, 0, 1) : 0);
    }

    /**
     * A window as the Windows panel shows it: what it shows, what kind of window it is, where it is
     * on the journal, whether any of it is in the part of the journal on screen, and whether it is
     * the one being worked in.
     */
    private JournalWindowItem describeWindow(ChapterKlWindow<Pane> window) {
        Pane pane = window.fxObject();
        boolean inView = pane.localToScene(pane.getLayoutBounds())
                .intersects(workspace.localToScene(workspace.getLayoutBounds()));
        JournalWindowItem.Builder item = JournalWindowItem.builder(window.getWindowTopic())
                .inView(inView)
                .focused(window == lastFocusedWindow)
                .question(KlCardAlerts.on(pane).getQuestion())
                .bounds(pane.localToParent(pane.getLayoutBounds()));
        return switch (window) {
            case GenPurposeKLWindow layout when layout.fxObject() instanceof GenPurposeWindowView view -> {
                // The standard windows are named by what they frame; a window built in the KL editor
                // by its layout's title, which is what its title tab shows.
                String kind = switch (view.getTheme()) {
                    case CONCEPT -> "Concept";
                    case PATTERN -> "Pattern";
                    case SEMANTIC -> "Semantic";
                    case CUSTOM -> view.getWindowTitle();
                };
                JournalWindowItem.Glyph glyph = switch (view.getTheme()) {
                    case CONCEPT -> JournalWindowItem.Glyph.CONCEPT;
                    case PATTERN -> JournalWindowItem.Glyph.PATTERN;
                    case SEMANTIC -> JournalWindowItem.Glyph.SEMANTIC;
                    case CUSTOM -> JournalWindowItem.Glyph.CUSTOM;
                };
                // The banner's name: the component's, or the placeholder of a window still creating one.
                String name = view.getComponentTitle();
                yield item.title(name == null || name.isBlank() ? "New " + kind : name)
                        .kind(kind)
                        .glyph(glyph)
                        .creating(view.isCreating())
                        .unpublished(view.isUnpublishedHintVisible())
                        .build();
            }
            case AbstractEntityChapterKlWindow entity -> {
                dev.ikm.komet.kview.klwindows.EntityKlWindowType type = entity.getWindowType();
                String kind = windowKind(type);
                kind = kind.substring(0, 1).toUpperCase(Locale.ROOT) + kind.substring(1);
                JournalWindowItem.Glyph glyph = type == EntityKlWindowTypes.CONCEPT ? JournalWindowItem.Glyph.CONCEPT
                        : type == EntityKlWindowTypes.PATTERN ? JournalWindowItem.Glyph.PATTERN
                        : type == EntityKlWindowTypes.GEN_EDITING ? JournalWindowItem.Glyph.SEMANTIC
                        : JournalWindowItem.Glyph.CARD;
                EntityFacade component = entity.getEntityFacade();
                String name = component == null
                        ? "New " + kind
                        : entity.getViewProperties().calculator().getDescriptionTextOrNid(component.nid());
                yield item.title(name).kind(kind).glyph(glyph).creating(component == null).build();
            }
            case CardKlWindow card ->
                    item.title(card.card().title()).kind("Card").glyph(JournalWindowItem.Glyph.CARD).build();
            case ToolCardKlWindow tool ->
                    item.title(tool.card().title()).kind("Tool").glyph(JournalWindowItem.Glyph.CARD).build();
            case DynamicCardKlWindow dynamic ->
                    item.title(dynamic.card().title()).kind("Card").glyph(JournalWindowItem.Glyph.CARD).build();
            case ChangeReviewKlWindow review ->
                    item.title("Change review").kind("Review").glyph(JournalWindowItem.Glyph.CARD).build();
            default -> item.title("Window").kind("Window").glyph(JournalWindowItem.Glyph.CARD).build();
        };
    }

    private Optional<ChapterKlWindow<Pane>> findWindow(JournalWindowItem item) {
        return workspace.getWindows().stream()
                .filter(window -> item.id().equals(window.getWindowTopic()))
                .findFirst();
    }

    /**
     * Moves a window to the top-left corner of the part of the journal on screen, in front of the
     * others, and gives it the focus. The journal is not scrolled: the window comes to the person.
     */
    private void bringWindowIntoView(ChapterKlWindow<Pane> window) {
        Pane pane = window.fxObject();
        Point2D corner = pane.getParent().sceneToLocal(workspace.localToScene(0, 0));
        pane.relocate(corner.getX() + workspace.getHorizontalGap(), corner.getY() + workspace.getVerticalGap());
        pane.toFront();
        pane.requestFocus();
    }

    /**
     * Closes the windows a test picks, each as its own close button does. More than one window is
     * closed only once the person has confirmed it.
     */
    private void closeWindows(Predicate<ChapterKlWindow<Pane>> which) {
        List<ChapterKlWindow<Pane>> closing = workspace.getWindows().stream().filter(which).toList();
        if (closing.size() > 1) {
            javafx.scene.control.Alert confirm = new javafx.scene.control.Alert(
                    javafx.scene.control.Alert.AlertType.CONFIRMATION, "",
                    javafx.scene.control.ButtonType.OK, javafx.scene.control.ButtonType.CANCEL);
            confirm.setTitle("Close windows");
            confirm.setHeaderText("Close " + closing.size() + " windows?");
            confirm.initOwner(journalRootPane.getScene().getWindow());
            if (confirm.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                    != javafx.scene.control.ButtonType.OK) {
                return;
            }
        }
        closing.forEach(ChapterKlWindow::close);
    }

    /**
     * Says whether the tray a sidebar toggle opens takes the column's minimize button. The reasoner's
     * tray does not: it has a close button of its own in that corner. Nor do the legacy trays behind
     * More, which are left as they were.
     */
    private boolean takesMinimizeButton(Toggle selected) {
        return getCurrentSideBarSelection(selected) != null
                && selected != nextGenReasonerToggleButton
                && selected != moreToggleButton;
    }

    /**
     * Has the column's bottom panel follow the width of the tray a sidebar toggle opens in the top
     * slot, as the tray is resized too; a toggle with no tray, or none, leaves the panel its own width.
     */
    private void followTopTrayWidth(Toggle selected) {
        topTrayWidthSubscription.unsubscribe();
        topTrayWidthSubscription = Subscription.EMPTY;
        Pane trayPane = getCurrentSideBarSelection(selected);
        if (trayPane == null || trayPane.getChildren().isEmpty()) {
            trayColumn.setTopPanelWidth(0);
            return;
        }
        Region panel = (Region) trayPane.getChildren().getFirst();
        topTrayWidthSubscription = panel.widthProperty()
                .subscribe(width -> trayColumn.setTopPanelWidth(width.doubleValue()));
    }

    private void loadSearchPanel(PublicIdStringKey<ActivityStream> searchActivityStreamKey,
                                 ObservableViewNoOverride windowView,
                                 KometNodeFactory searchFactory) {
        // Create search panel and publish on the search activity stream
        SearchNode searchNode = (SearchNode) searchFactory.create(windowView,
                searchActivityStreamKey, ActivityStreamOption.PUBLISH.keyForOption(), AlertStreams.ROOT_ALERT_STREAM_KEY);
        journalNodes.add(searchNode);

        // What to do when you can double-click on a cell
        SearchPanelController controller = searchNode.getController();
        Consumer<Object> displayInDetailsView = (treeItemValue) -> {
            NidTextEnum nidTextEnum = null;
            if (treeItemValue instanceof SearchPanelController.NidTextRecord nidTextRecord) {
                nidTextEnum = NID_TEXT;
                Entity entity = EntityHandle.get(nidTextRecord.nid()).orNull();
                if (entity instanceof ConceptFacade conceptFacade) {
                    createConceptWindow(conceptFacade, nidTextEnum, null);
                } else if (entity instanceof PatternFacade patternFacade) {
                    createPatternWindow(patternFacade, journalViewProperties);
                } else if (entity instanceof SemanticFacade semanticFacade) {
                    createGenEditWindow(semanticFacade, journalViewProperties, false);
                }
            } else if (treeItemValue instanceof SemanticEntityVersion semanticEntityVersion) {
                SemanticFacade semanticFacade = semanticEntityVersion.entity();
                createGenEditWindow(semanticFacade, journalViewProperties, false);
            }
        };
        controller.getDoubleCLickConsumers().add(displayInDetailsView);
        searchNodePanel = (Pane) searchNode.getNode();
        setupSlideOutTrayPane(searchNodePanel, searchSlideoutTrayPane);

        // When user right clicks selected item in search results (tree view)
        controller.setItemContextMenu((searchTreeView -> {
            // Context menu to allow user to right-click a searched item to show concept in navigator view.
            ContextMenu contextMenu = new ContextMenu();
            MenuItem openNewWindow = new MenuItem("Open");
            openNewWindow.setOnAction(actionEvent -> {
                TreeItem<Object> treeItem = searchTreeView.getSelectionModel().getSelectedItem();
                switch (treeItem.getValue()) {
                    case LatestVersionSearchResult latestVersionSearchResult ->
                            displayInDetailsView.accept(latestVersionSearchResult.latestVersion().get());
                    default -> displayInDetailsView.accept(treeItem.getValue());
                }
            });
            contextMenu.getItems().add(openNewWindow);

            Runnable showInConceptNavigator = () -> {
                TreeItem<Object> treeItem = searchTreeView.getSelectionModel().getSelectedItem();
                switch (treeItem.getValue()) {
                    case LatestVersionSearchResult latestVersionSearchResult -> {
                        long conceptNid = latestVersionSearchResult.latestVersion().get().nid();
                        getNavigatorNode().getController().showConcept(conceptNid);
                        getNavigatorNode().getController().expandAndSelect(LongIds.list.of(conceptNid));
                    }
                    default -> {
                    }
                }
                ConceptFacade conceptFacade = null;
                Object treeItemValue = treeItem.getValue();
                if (treeItemValue instanceof SearchPanelController.NidTextRecord nidTextRecord) {
                    conceptFacade = EntityHandle.get(nidTextRecord.nid()).expectConcept();
                } else if (treeItemValue instanceof SemanticEntityVersion semanticEntityVersion) {
                    conceptFacade = Entity.getConceptForSemantic(semanticEntityVersion.nid()).get();
                } else {
                    return;
                }
                getNavigatorNode().getController().showConcept(conceptFacade.nid());
            };

            MenuItem showInNavigator = new MenuItem("Show in Concept Navigator");
            showInNavigator.setOnAction(actionEvent -> {
                showInConceptNavigator.run();
                navigatorToggleButton.setSelected(true);
            });
            contextMenu.getItems().add(showInNavigator);

            return contextMenu;
        }));
    }

    private void loadClassicConceptNavigatorPanel(PublicIdStringKey<ActivityStream> navigationActivityStreamKey,
                                                  ObservableViewNoOverride windowView, KometNodeFactory navigationFactory) {
        Pane navigatorNodePanel = loadClassicConceptNavigator(navigationActivityStreamKey, windowView, navigationFactory);

        setupSlideOutTrayPane(navigatorNodePanel, conceptNavigatorSlideoutTrayPane);
    }

    /**
     * Creates and displays a concept window for the given concept using default settings.
     * <p>     * This method is a convenience overload that delegates to
     * {@link #createConceptWindow(ConceptFacade, NidTextEnum, KometPreferences)}
     * with the default {@link NidTextEnum} value of {@code NID_TEXT} and no custom preferences.
     *
     * @param conceptFacade the {@link ConceptFacade} representing the concept to be displayed,
     *                     or null to create an empty concept window
     */
    public void createConceptWindow(ConceptFacade conceptFacade) {
        createConceptWindow(conceptFacade, NID_TEXT, null);
    }

    /**
     * Creates and displays a concept window for the given concept with specific settings.
     * <p>     * This method creates a window to display or edit a concept, configures it with the
     * specified settings, and adds it to the workspace. An on-close handler is attached
     * to ensure proper cleanup when the window is closed.
     *
     * @param conceptFacade the {@link ConceptFacade} representing the concept to be displayed,
     *                     or null to create an empty concept window
     * @param nidTextEnum the {@link NidTextEnum} indicating the entity type display mode
     *                   (e.g., {@code NID_TEXT} for concept view or {@code SEMANTIC_ENTITY} for semantic view)
     * @param preferences preferences for persisting window settings, or null to use default settings
     */
    private void createConceptWindow(ConceptFacade conceptFacade,
                                     NidTextEnum nidTextEnum,
                                     KometPreferences preferences) {
        if (preferences != null) {
            preferences.put(ENTITY_READ_TYPE, nidTextEnum.name());
        }

        ViewProperties viewProperties = journalViewProperties;

        // Deferred out of the originating mouse-click/context-menu event handler: building this
        // window's whole subtree (createWindow()) and attaching it (setupWorkspaceWindow()) in the
        // SAME synchronous frame as the context-menu's own close and the tree cell's own
        // hover/selected pseudo-class transitions trips a reentrancy bug in
        // CssStyleHelper.transitionToState()/.lookup() (confirmed via jdb) that corrupts -fx-lookup
        // color resolution app-wide. Running it on a fresh pulse, once the originating event has
        // fully finished dispatching, decouples this window's first CSS pass from that concurrent
        // pseudo-class churn. See IKE-Network/ike-komet-wsr#4.
        Platform.runLater(() -> {
            AbstractEntityChapterKlWindow chapterKlWindow = createWindow(EntityKlWindowTypes.CONCEPT,
                    journalTopic, conceptFacade, viewProperties, preferences);
            setupWorkspaceWindow(chapterKlWindow);
        });
    }

    private void createGenPurposeKLWindow(EntityFacade entityFacade, KometPreferences klEditorWindowPreferences) {
//        if (preferences != null) {
//            preferences.put(ENTITY_READ_TYPE, nidTextEnum.name());
//        }

        ViewProperties viewProperties = journalViewProperties;

        // The window is built from a KL-editor window definition, which the generic create has no slot
        // for, so it goes through the gen-purpose factory's own create.
        GenPurposeKLWindowFactory factory =
                (GenPurposeKLWindowFactory) getFactory(EntityKlWindowTypes.GEN_PURPOSE_KL);
        GenPurposeKLWindow genPurposeKLWindow = factory.create(journalTopic, entityFacade, viewProperties, null,
                klEditorWindowPreferences);

        setupWorkspaceWindow(genPurposeKLWindow);
    }

    /**
     * Creates and displays a pattern window for the given pattern using default settings.
     * <p>     * This method is a convenience overload that delegates to
     * {@link #createPatternWindow(EntityFacade, ViewProperties, KometPreferences)}
     * with no custom preferences.
     *
     * @param patternFacade the {@link EntityFacade} representing the pattern to be displayed,
     *                     or null to create an empty pattern window
     * @param viewProperties the view properties to be used for rendering the pattern
     */
    private void createPatternWindow(EntityFacade patternFacade, ViewProperties viewProperties) {
        createPatternWindow(patternFacade, viewProperties, null);
    }

    /**
     * Creates and displays a pattern window for the given pattern with specific settings.
     * <p>     * This method creates a window to display or edit a pattern, configures it with the
     * specified settings, and adds it to the workspace. An on-close handler is attached
     * to ensure proper cleanup when the window is closed.
     *
     * @param patternFacade the {@link EntityFacade} representing the pattern to be displayed,
     *                     or null to create an empty pattern window
     * @param viewProperties the view properties to be used for rendering the pattern
     * @param preferences preferences for persisting window settings, or null to use default settings
     */
    private void createPatternWindow(EntityFacade patternFacade, ViewProperties viewProperties, KometPreferences preferences) {
        AbstractEntityChapterKlWindow patternKlWindow = createWindow(PATTERN,
                journalTopic, patternFacade, viewProperties, preferences);
        setupWorkspaceWindow(patternKlWindow);
    }

    /**
     * Creates and displays a general editing window for the given entity with default settings.
     * <p>     * This method is a convenience overload that delegates to
     * {@link #createGenEditWindow(EntityFacade, ViewProperties, KometPreferences, boolean)}
     * with no custom preferences.
     *
     * @param entityFacade the {@link EntityFacade} representing the entity to be edited,
     *                    or null to create an empty general editing window
     * @param viewProperties the view properties to be used for rendering the editor
     * @param openProperties whether to automatically open the properties panel on window creation
     *                      (true when creating from a pattern, false when editing an existing semantic)
     */
    private void createGenEditWindow(EntityFacade entityFacade, ViewProperties viewProperties, boolean openProperties) {
        createGenEditWindow(entityFacade, viewProperties, null, openProperties);
    }

    /**
     * Creates and displays a general editing window for the given entity with specific settings.
     * <p>     * This method creates a window for general-purpose semantic editing, configures it with the
     * specified settings, and adds it to the workspace. An on-close handler is attached
     * to ensure proper cleanup when the window is closed. If requested, the properties panel
     * is automatically opened when the window is created.
     *
     * @param entityFacade the {@link EntityFacade} representing the entity to be edited,
     *                    or null to create an empty general editing window
     * @param viewProperties the view properties to be used for rendering the editor
     * @param preferences preferences for persisting window settings, or null to use default settings
     * @param openProperties whether to automatically open the properties panel on window creation
     *                      (true when creating from a pattern, false when editing an existing semantic)
     */
    private void createGenEditWindow(EntityFacade entityFacade, ViewProperties viewProperties,
                                     KometPreferences preferences, boolean openProperties) {
        AbstractEntityChapterKlWindow genEditingKlWindow = createWindow(GEN_EDITING,
                journalTopic, entityFacade, viewProperties, preferences);
        setupWorkspaceWindow(genEditingKlWindow);

        // flag set by caller to open the properties bump-out on window creation
        if (openProperties) {
            // When we open the properties panel for a Semantic we want the stamp form to be showing in Create mode
            EvtBusFactory.getDefaultEvtBus().publish(genEditingKlWindow.getWindowTopic(),
                    new StampEvent(this, StampEvent.CREATE_STAMP));
        }
    }

    /**
     * Creates and displays a new LIDR window for editing or creating a LIDR record.
     * <p>     * This method delegates to {@link #createLidrWindow(ObservableViewNoOverride, ConceptFacade, KometPreferences)}
     * with a null device concept to indicate that a new LIDR record should be created rather than
     * an existing one edited.
     *
     * @param windowView the current window view context (of type {@link ObservableViewNoOverride})
     * @param preferences preferences for persisting window settings, or null to use default settings
     */
    private void createLidrWindow(ObservableViewNoOverride windowView, KometPreferences preferences) {
        createLidrWindow(windowView, null, preferences);
    }

    /**
     * Creates and displays a LIDR window for the specified device concept.
     * <p>     * This method creates a window for viewing or editing a LIDR (Local Identifier for Devices Registry)
     * record, configures it with the specified settings, and adds it to the workspace. An on-close
     * handler is attached to ensure proper cleanup when the window is closed.
     *
     * @param windowView the current window view context (of type {@link ObservableViewNoOverride})
     * @param deviceConcept the {@link ConceptFacade} representing the device concept to be viewed or edited,
     *                     or null to create a new LIDR record
     * @param preferences preferences for persisting window settings, or null to use default settings
     */
    private void createLidrWindow(ObservableViewNoOverride windowView,
                                  ConceptFacade deviceConcept,
                                  KometPreferences preferences) {
        AbstractEntityChapterKlWindow lidrKlWindow = createWindow(EntityKlWindowTypes.LIDR,
                journalTopic, deviceConcept, journalViewProperties, preferences);
        setupWorkspaceWindow(lidrKlWindow);
    }

    /**
     * Configures a window and adds it to the workspace with proper event handling.
     * <p>     * This method performs common setup operations for all window types in the workspace:
     * <ul>
     *   <li>Configures the window's close handler to perform proper cleanup</li>
     *   <li>Adds the window to the workspace's collection of managed windows</li>
     *   <li>Triggers the window's onShown event</li>
     *   <li>For concept windows specifically, registers activity streams and configures
     *       the reasoner slideout tray integration</li>
     * </ul>
     * <p>     * Window lifecycle is managed through this central method to ensure consistent
     * behavior across different window types (Concept, Pattern, General Editing, LIDR).
     *
     * @param chapterKlWindow the window to be configured and added to the workspace
     */
    private void setupWorkspaceWindow(ChapterKlWindow<Pane> chapterKlWindow) {
        if (journalBody != null) {
            // A journal with a body has no canvas to place a window on. The gestures that open windows are
            // handed to the partner before a window is made (sentToPartner); a window made here all the same
            // is shown on the partner's canvas, though the partner will not have it when it is opened again.
            Optional<JournalController> partner = partner();
            if (partner.isPresent()) {
                LOG.info("Journal '{}' shows one thing: its {} window is placed in '{}'",
                        getTitle(), chapterKlWindow.getWindowType(), partner.get().getTitle());
                partner.get().setupWorkspaceWindow(chapterKlWindow);
                partner.get().windowToFront();
                return;
            }
        }
        // Calls the remove method to remove the windows that were closed by the user.
        chapterKlWindow.setOnClose(() -> {
            // Closing a window is Cancel for what it asks, while the window is still whole.
            KlCardAlerts.on(chapterKlWindow.fxObject()).close();
            if (chapterKlWindow instanceof CardKlWindow cardKlWindow) {
                // Close is NOT deletion for card tiles (ike-issues#1047): the preferences node
                // and its payloads (conversations, instruction sets) survive; the tile drops
                // off WINDOW_NAMES at the next journal save and reopens from the Tiles menu.
                // True deletion is that menu's own confirmed gesture. The card is unbound all the
                // same, or the closed tile stays reachable until the journal closes.
                cardKlWindow.closeTile();
            } else {
                chapterKlWindow.delete();
            }
            workspace.getWindows().remove(chapterKlWindow);

            if (chapterKlWindow instanceof ConceptKlWindow conceptKlWindow) {
                final PublicIdStringKey<ActivityStream> streamKey = conceptKlWindow.getDetailsActivityStreamKey();
                if (streamKey != null) {
                    activityStreams.remove(streamKey);
                }
            }
        });

        // Adding the concept window panel as a child to the workspace.
        workspace.getWindows().add(chapterKlWindow);
        chapterKlWindow.onShown();

        if (chapterKlWindow instanceof ConceptKlWindow conceptKlWindow) {
            final PublicIdStringKey<ActivityStream> streamKey = conceptKlWindow.getDetailsActivityStreamKey();
            if (streamKey != null) {
                activityStreams.add(streamKey);
            }

            // Getting the details node from the concept window
            ConceptNode conceptNode = conceptKlWindow.getDetailsNode();
            conceptNode.getConceptDetailsViewController().onReasonerSlideoutTray(reasonerToggleConsumer);
        }
    }

    /**
     * Loads up a navigation panel into the sidebar area.
     *
     * @param navigationActivityStreamKey The newly generated navigation activity stream for this Journal window and all children.
     * @param windowView                  Any window view information
     * @param navigationFactory           The navigation factory to create the navigation panel to be used in the sidebar.
     */
    private Pane loadClassicConceptNavigator(PublicIdStringKey<ActivityStream> navigationActivityStreamKey,
                                             ObservableViewNoOverride windowView,
                                             KometNodeFactory navigationFactory) {

        // Create navigator panel and publish on the navigation activity stream
        navigatorNode = (GraphNavigatorNode) navigationFactory.create(windowView,
                navigationActivityStreamKey, ActivityStreamOption.PUBLISH.keyForOption(), AlertStreams.ROOT_ALERT_STREAM_KEY);
        journalNodes.add(navigatorNode);

        // What to do when you can double-click on a cell
        ViewProperties viewProperties = journalViewCoordAsParent.makeOverridableViewProperties("JournalController.loadClassicConceptNavigator");
        TreeView<ConceptFacade> treeView = navigatorNode.getController().getTreeView();

        // Create a context menu allowing user to Launch as a Lidr Record window.
        ContextMenu contextMenu1 = treeView.getContextMenu();
        ObservableList<MenuItem> menuItems = FXCollections.observableArrayList();
        menuItems.addAll(contextMenu1.getItems());
        ContextMenu contextMenu2 = new ContextMenu();
        contextMenu2.getItems().addAll(menuItems);

        // set as new context menu
        treeView.setContextMenu(contextMenu2);

        MenuItem launchLidrRecord = new MenuItem("LIDR Viewer");
        launchLidrRecord.setOnAction(event -> {
            TreeItem<ConceptFacade> item = treeView.getSelectionModel().getSelectedItem();
            createLidrWindow(windowView, item.getValue(), null);
        });
        contextMenu2.getItems().add(launchLidrRecord);
        // check if there is an existing context menu popup event handler. If so, proxy by adding additional behavior.
        // Additional behavior is to add a menu option to load a lidr based window.
        EventHandler<WindowEvent> eventEventHandler = contextMenu1.onShowingProperty().get();

        EventHandler<WindowEvent> eventEventHandlerProxy = windowEvent -> {
            TreeItem<ConceptFacade> item = treeView.getSelectionModel().getSelectedItem();
            ConceptFacade conceptFacade = item.getValue();

            // add menu item if it's a device, otherwise remove from context menu
            boolean isLidrDevice = DataModelHelper.isDevice(viewProperties.calculator().navigationCalculator(), conceptFacade.publicId());
            if (isLidrDevice) {
                launchLidrRecord.setDisable(false);
            } else {
                launchLidrRecord.setDisable(true);
            }

            if (eventEventHandler != null) {
                // call original event handler.
                eventEventHandler.handle(windowEvent);
            }
        };
        contextMenu2.setOnShowing(eventEventHandlerProxy);

        // When user double clicks launch a detail window display.
        treeView.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                TreeItem<ConceptFacade> item = treeView.getSelectionModel().getSelectedItem();
                if (item == null) return;
                ConceptFacade conceptFacade = item.getValue();
                if (conceptFacade == null) return;

                createConceptWindow(conceptFacade);

            }
        });

        return (Pane) navigatorNode.getNode();
    }

    private void loadNavigationPanel(ObservableViewNoOverride windowView) {
        ViewProperties viewProperties = journalOwnedView("JournalController.loadNavigationPanel");
        Config patternConceptConfig = new Config(ConceptPatternNavController.class.getResource(CONCEPT_PATTERN_NAV_FXML_URL))
                .controller(new ConceptPatternNavController(this))
                .updateViewModel("patternNavViewModel", (patternNavViewModel) ->
                        patternNavViewModel.setPropertyValue(VIEW_PROPERTIES, viewProperties)
                                .setPropertyValue(CURRENT_JOURNAL_WINDOW_TOPIC, journalTopic)
                );
        JFXNode<StackPane, ConceptPatternNavController> conPatJFXNode = FXMLMvvmLoader.make(patternConceptConfig);
        patternConceptNavigationPanel = conPatJFXNode.node();
        conceptPatternNavController = conPatJFXNode.controller();
        setupSlideOutTrayPane(patternConceptNavigationPanel, navSlideoutTrayPane);
    }

    private void loadReasonerPanel(PublicIdStringKey<ActivityStream> activityStreamKey,
                                   ObservableViewNoOverride windowView) {
        // set up a tab group to hold 3 tabs for the reasoner bump out
        TabGroup reasonerTabGroup = TabGroup.create(windowView, TabGroup.REMOVAL.DISALLOW);

        // set up the 3 tabs nodes for the reasoner bump out
        // 1) reasoner results; to run the reasoner
        ReasonerResultsNodeFactory reasonerResultsNodeFactory = new ReasonerResultsNodeFactory();
        ReasonerResultsNode reasonerNode = (ReasonerResultsNode) reasonerResultsNodeFactory.create(windowView,
                null, ActivityStreamOption.PUBLISH.keyForOption(), AlertStreams.ROOT_ALERT_STREAM_KEY);
        DetachableTab resonerResultsTab = new DetachableTab(reasonerNode);
        journalNodes.add(reasonerNode);

        // 2) progress bar / activity tab
        ProgressNodeFactory progressNodeFactory = new ProgressNodeFactory();
        KometNode kometNode = progressNodeFactory.create(windowView,
                null, null, AlertStreams.ROOT_ALERT_STREAM_KEY);
        DetachableTab progressTab = new DetachableTab(kometNode);
        journalNodes.add(kometNode);

        // 3) completion tab
        CompletionNodeFactory completionNodeFactory = new CompletionNodeFactory();
        KometNode completionNode = completionNodeFactory.create(windowView,
                null, null, AlertStreams.ROOT_ALERT_STREAM_KEY);
        DetachableTab completionTab = new DetachableTab(completionNode);
        journalNodes.add(completionNode);

        // collect the 3 tabs and add them to the reasoner panel
        ImmutableList<DetachableTab> detachableTabs = Lists.immutable.of(resonerResultsTab, progressTab, completionTab);
        for (DetachableTab tab : detachableTabs) {
            reasonerTabGroup.getTabs().add(tab);
        }
        reasonerNodePanel.setCenter(reasonerTabGroup);

        ReasonerResultsController controller = reasonerNode.getResultsController();

        // create a function to handle a context menu of one option to compare concepts (launching windows)
        Function<TreeView<StringWithOptionalConceptFacade>, ContextMenu> contextMenuConsumer = (treeView) -> {
            ContextMenu contextMenu = new ContextMenu();
            MenuItem openNewWindows = new MenuItem("Compare Concepts");
            openNewWindows.setOnAction(actionEvent ->
                    treeView.getSelectionModel().getSelectedItems()
                            .forEach(treeItem ->
                                    treeItem.getValue().getOptionalConceptSpecification()
                                            .ifPresent((this::createConceptWindow))));
            contextMenu.getItems().add(openNewWindows);
            return contextMenu;
        };
        controller.setOnContextMenuForEquiv(contextMenuConsumer);
        setupSlideOutTrayPane(reasonerNodePanel, reasonerSlideoutTrayPane);

    }

    private Consumer<ToggleButton> createReasonerToggleConsumer() {
        return (detailToggleReasonerButton) -> {
            // The legacy reasoner's tray is one of the More button's: open while More is selected for it.
            boolean reasonerTrayOpen = moreToggleButton.isSelected() && legacyTrayPane == reasonerSlideoutTrayPane;
            if (detailToggleReasonerButton.isSelected() && !reasonerTrayOpen) {
                showLegacyTray(reasonerSlideoutTrayPane);
            } else if (!detailToggleReasonerButton.isSelected() && reasonerTrayOpen) {
                sidebarToggleGroup.selectToggle(null);
            }
        };
    }

    /**
     * Gives the sidebar's own toggles their icons, from the catalogue the plugins' trays read too
     * ({@link KlSidebarIcons}). The More button sets its own.
     */
    private void setupSidebarIcons() {
        setSidebarIcon(nextGenSearchToggleButton, KlSidebarIcons.MAGNIFIER);
        setSidebarIcon(navigatorToggleButton, KlSidebarIcons.TREE);
        setSidebarIcon(nextGenReasonerToggleButton, KlSidebarIcons.LIGHT_BULB);
        setSidebarIcon(unpublishedChangesToggleButton, KlSidebarIcons.PENCIL);
        setSidebarIcon(windowsToggleButton, KlSidebarIcons.WINDOWS);
        setSidebarIcon(trashToggleButton, KlSidebarIcons.BIN);
    }

    /**
     * Sets the icon of a sidebar toggle declared in the FXML.
     *
     * @param toggle the toggle, whose graphic is its icon or holds it (beside a count)
     * @param shape  the icon as an SVG path, drawn to fit a 20 by 20 box
     */
    private static void setSidebarIcon(ToggleButton toggle, String shape) {
        Region icon = (Region) toggle.getGraphic().lookup(".icon");
        icon.setShape(createSidebarIconShape(shape));
    }

    /**
     * The shape of a sidebar icon. The stylesheet draws it at its own size in the icon's box.
     *
     * @param shape the icon as an SVG path, drawn to fit a 20 by 20 box
     * @return the shape
     */
    private static SVGPath createSidebarIconShape(String shape) {
        SVGPath path = new SVGPath();
        path.setContent(shape);
        return path;
    }

    /**
     * Puts the legacy Search, Navigator and Reasoner on the More button's context menu. Each has a next-gen
     * panel with a button of its own on the sidebar, so these are reached from More alone.
     */
    private void setupMoreButton() {
        moreToggleButton.setHeading("LEGACY PANELS");
        moreToggleButton.addPanel("Search", "search", () -> showLegacyTray(searchSlideoutTrayPane));
        moreToggleButton.addPanel("Navigator", "navigator", () -> showLegacyTray(conceptNavigatorSlideoutTrayPane));
        moreToggleButton.addPanel("Reasoner", "reasoner-icon", () -> showLegacyTray(reasonerSlideoutTrayPane));
    }

    /**
     * Opens a legacy tray under the More button, which is selected for as long as the tray is open.
     * Whatever tray is open goes in first, another legacy tray included.
     *
     * @param trayPane the legacy tray to open
     */
    private void showLegacyTray(Pane trayPane) {
        if (moreToggleButton.isSelected() && legacyTrayPane == trayPane) {
            return;
        }
        sidebarToggleGroup.selectToggle(null);
        legacyTrayPane = trayPane;
        sidebarToggleGroup.selectToggle(moreToggleButton);
    }

    /**
     * Returns the journal's current name, the same text its window title shows.
     *
     * @return the journal's name
     */
    public String getTitle() {
        return JournalNames.get().name(journalTopic);
    }

    public void close() {
        Stage stage = (Stage) journalRootPane.getScene().getWindow();
        stage.close();
    }

    /**
     * Generates a unique journal directory name based on the journal's UUID.
     * This ensures a consistent identifier for preference storage even if the journal is renamed.
     *
     * @return A string in the format "JOURNAL_" + UUID for use as a preference folder name
     */
    public String getJournalDirName() {
        return KlWindowPreferencesUtils.getJournalDirName(journalTopic);
    }

    /**
     * Returns the unique UUID that identifies this journal instance.
     * This UUID is used for event publication and subscription within the application.
     *
     * @return The UUID that uniquely identifies this journal
     */
    public UUID getJournalTopic() {
        return journalTopic;
    }

    /**
     * Saves the current state of all windows in the journal workspace to the specified preferences.
     * <p>     * This method iterates through all open windows in the workspace, saves their individual
     * states (including size, position, and content), and stores the list of window IDs
     * in the provided preferences node. Only windows with a valid topic UUID are saved.
     *
     * @param journalWindowPreferences The preferences node to save the window states to
     * @throws NullPointerException if journalWindowPreferences is null
     */
    public void saveWindows(KometPreferences journalWindowPreferences) {
        Objects.requireNonNull(journalWindowPreferences, "journalWindowPreferences cannot be null");

        // Persist each window's current state before recording the list, so restoration
        // brings them back where they were (tool windows have no reactive save trigger).
        workspace.getWindows().forEach(window -> {
            if (window instanceof AbstractChapterKlWindow<?> chapterWindow) {
                try {
                    chapterWindow.save();
                } catch (Exception e) {
                    LOG.error("Error saving window state for {}", window.getWindowTopic(), e);
                }
            }
        });

        if (journalBody != null) {
            journalBody.save();
        }

        // A transient window (the change review) lives only while open and is not restored.
        final ImmutableList<String> windowNames = Lists.immutable.fromStream(workspace.getWindows()
                .stream().filter(window -> !ChangeReviewKlWindow.isTransient(window)).map(window -> {
                    final UUID windowTopic = window.getWindowTopic();
                    final String prefix = window.getWindowType().getPrefix();
                    return prefix + shortenUUID(windowTopic);
                }));

        // Put journal metadata in our preferences.
        final Stage stage = (Stage) journalRootPane.getScene().getWindow();
        // The journal's name is not written here: JournalNames stores it on every rename (ike-issues#1128).
        journalWindowPreferences.putUuid(JOURNAL_TOPIC, getJournalTopic());
        journalWindowPreferences.put(JOURNAL_DIR_NAME, getJournalDirName());
        journalWindowPreferences.putDouble(JOURNAL_WIDTH, stage.getWidth());
        journalWindowPreferences.putDouble(JOURNAL_HEIGHT, stage.getHeight());
        journalWindowPreferences.putDouble(JOURNAL_XPOS, stage.getX());
        journalWindowPreferences.putDouble(JOURNAL_YPOS, stage.getY());
        // The workspace's equivalent place — which region of the desktop was showing — so the
        // journal reopens exactly where it was left (ike-issues#943).
        journalWindowPreferences.putDouble(JOURNAL_SCROLL_H, workspace.getViewportHvalue());
        journalWindowPreferences.putDouble(JOURNAL_SCROLL_V, workspace.getViewportVvalue());
        // The journal's own coordinate pins persist as a delta pair — resolved coordinate plus
        // the inherited KB baseline — the #745 card pattern lifted one stratum (ike-issues#945).
        // No pins → drop any stale persisted pair, so a cleared pin does not resurrect.
        if (journalViewProperties != null
                && journalViewProperties.nodeView() instanceof ObservableViewWithOverride overrideView
                && overrideView.hasOverrides()) {
            LOG.info("Journal '{}' save: view {}@{} carries pins — persisting delta (#945)",
                    getTitle(), overrideView.getClass().getSimpleName(),
                    System.identityHashCode(overrideView));
            journalWindowPreferences.putObject(JOURNAL_VIEW_OVERRIDE, overrideView.getValue());
            journalWindowPreferences.putObject(JOURNAL_VIEW_BASELINE, overrideView.getOriginalValue());
        } else {
            LOG.info("Journal '{}' save: view {}@{} carries NO pins — no delta persisted (#945)",
                    getTitle(),
                    journalViewProperties == null ? "null"
                            : journalViewProperties.nodeView().getClass().getSimpleName(),
                    journalViewProperties == null ? 0
                            : System.identityHashCode(journalViewProperties.nodeView()));
            journalWindowPreferences.remove(JOURNAL_VIEW_OVERRIDE);
            journalWindowPreferences.remove(JOURNAL_VIEW_BASELINE);
        }
        journalWindowPreferences.put(JOURNAL_AUTHOR, DEMO_AUTHOR);
        journalWindowPreferences.putLong(JOURNAL_LAST_EDIT, (LocalDateTime.now())
                .atZone(ZoneId.systemDefault()).toEpochSecond());

        // Putting the list of windows in our preferences.
        journalWindowPreferences.putList(WINDOW_NAMES, windowNames.castToList());
        try {
            journalWindowPreferences.flush();
            LOG.info("Saved state for {} chapter window(s) in journal '{}'", windowNames.size(), getTitle());
        } catch (BackingStoreException ex) {
            LOG.error("Error saving window states for journal '{}'", getTitle(), ex);
        }
    }

    /**
     * Restores previously saved windows for this journal from the provided settings.
     * <p>     * This method retrieves the list of saved window IDs from the journal preferences,
     * then attempts to recreate each window with its saved state and content.
     * Window restoration statistics are logged for diagnostic purposes.
     *
     * @param journalWindowSettings The settings object containing journal metadata
     * @throws NullPointerException if journalWindowSettings is null
     */
    public void restoreWindows(WindowSettings windowSettings, PrefX journalWindowSettings) {
        Objects.requireNonNull(journalWindowSettings, "journalWindowSettings cannot be null");
        final String journalName = getTitle();

        try {
            final KometPreferences journalPreferences = getJournalPreferences(journalTopic);
            if (journalPreferences == null) {
                LOG.info("No saved windows found for journal '{}'", journalName);
                return;
            }

            // Re-apply this journal's own coordinate pins as a DELTA against the current KB
            // parent, before the windows restore under it (ike-issues#945): only genuinely-pinned
            // dimensions re-pin; a journal with no pins keeps tracking the live KB view, so the
            // #666 cascade is untouched. A pair persisted without its baseline (should not occur)
            // falls back to the whole-value re-apply, mirroring the #745 legacy path.
            final Optional<ViewCoordinateRecord> savedViewOverride =
                    journalPreferences.getObject(JOURNAL_VIEW_OVERRIDE);
            if (savedViewOverride.isPresent()
                    && journalViewProperties.nodeView() instanceof ObservableViewWithOverride overrideView) {
                final Optional<ViewCoordinateRecord> savedViewBaseline =
                        journalPreferences.getObject(JOURNAL_VIEW_BASELINE);
                if (savedViewBaseline.isPresent()) {
                    overrideView.setOverridesFromDelta(savedViewOverride.get(), savedViewBaseline.get());
                } else {
                    overrideView.setOverrides(savedViewOverride.get());
                }
            }

            // A journal of one thing shows it now, under the coordinate just restored.
            installBody(journalPreferences);

            // Looping through each window in each journal
            final List<String> windowsList = journalPreferences.getList(WINDOW_NAMES);

            // Restore windows
            for (String windowId : windowsList) {
                if (!journalPreferences.nodeExists(windowId)) {
                    LOG.warn("Window preferences not found for window: {}", windowId);
                    continue;
                }
                final KometPreferences windowPreferences = journalPreferences.node(windowId);
                windowPreferences.putUuid(JOURNAL_TOPIC, getJournalTopic());
                try {
                    if (windowId.startsWith(CardKlWindow.CARD_WINDOW_TYPE.getPrefix())) {
                        // Plugin-contributed first-class card window: restore via its provider (resolved by
                        // class name across module layers) from the card's own node. Hand it the live
                        // journalViewProperties so the restored card tracks journal-coordinate changes.
                        setupWorkspaceWindow(CardKlWindow.restore(windowPreferences, journalViewProperties));
                    } else if (windowId.startsWith(ToolCardKlWindow.TOOL_CARD_WINDOW_TYPE.getPrefix())) {
                        // Non-entity tool-card window: restore via its own static factory, which
                        // re-instantiates the hosted tool from the card's per-instance node. Hand it the
                        // live journalViewProperties so the restored card tracks journal-coordinate changes.
                        setupWorkspaceWindow(ToolCardKlWindow.restore(windowPreferences, journalViewProperties));
                    } else if (windowId.startsWith(DynamicCardKlWindow.DYNAMIC_CARD_WINDOW_TYPE.getPrefix())) {
                        // Non-entity dynamic-card window: restore via its own static factory, which
                        // re-realizes the editor layout for the saved reference component. Hand it the
                        // live journalViewProperties (not a reconstructed view) so the restored card
                        // tracks journal-coordinate changes like a freshly created one.
                        setupWorkspaceWindow(DynamicCardKlWindow.restore(windowPreferences, journalViewProperties));
                    } else {
                        // Pass the live journalViewProperties (like the card branch above) so a restored
                        // entity window derives its coordinate from the live journal, not a reconstruction
                        // from preferences — keeping the logged-in author (ike-issues#756).
                        // A factory answers null for a window it skips (a general-purpose window whose
                        // KL-editor definition is missing); the factory has already logged why.
                        AbstractEntityChapterKlWindow restored =
                                restoreWindow(windowSettings, windowPreferences, journalViewProperties);
                        if (restored != null) {
                            setupWorkspaceWindow(restored);
                        }
                    }
                } catch (Exception e) {
                    LOG.error("Error restoring window: {}", windowId, e);
                }
            }

            // Return to the equivalent place: the desktop region that was showing when the
            // journal was last saved (ike-issues#943). The desktop pane is fixed-size, so the
            // saved h/v values are stable coordinates; deferred two pulses so the workspace
            // skin and the freshly restored windows have joined layout.
            final double scrollH = journalPreferences.getDouble(JOURNAL_SCROLL_H, -1);
            final double scrollV = journalPreferences.getDouble(JOURNAL_SCROLL_V, -1);
            if (scrollH >= 0 && scrollV >= 0) {
                Platform.runLater(() -> Platform.runLater(() -> {
                    workspace.setViewportHvalue(scrollH);
                    workspace.setViewportVvalue(scrollV);
                }));
            }
        } catch (Exception e) {
            LOG.error("Error recreating concept windows for journal '{}'", journalName, e);
        }
    }

    /**
     * Asynchronously saves the current state of all windows in the journal workspace.
     * <p>     * This method provides a non-blocking alternative to {@link #saveWindows(KometPreferences)}
     * by executing the save operation on a background thread pool. It delegates to the synchronous
     * version after scheduling the task.
     *
     * @param journalWindowPreferences The preferences node to save the window states to
     * @throws NullPointerException if journalWindowPreferences is null
     * @see #saveWindows(KometPreferences)
     */
    public void saveWindowsAsync(KometPreferences journalWindowPreferences) {
        CompletableFuture.runAsync(() -> {
            try {
                saveWindows(journalWindowPreferences);
            } catch (Exception e) {
                LOG.error("Error in asynchronous window save operation for journal '{}'", getTitle(), e);
                throw new CompletionException(e);
            }
        }, TinkExecutor.ioThreadPool());
    }


    /**
     * Bring window to the front of all windows.
     */
    public void windowToFront() {
        if (journalRootPane != null && journalRootPane.getScene() != null && journalRootPane.getScene().getWindow() != null) {
            ((Stage) journalRootPane.getScene().getWindow()).toFront();
        }
    }

    @FXML
    private void popupAddContextMenu(ActionEvent actionEvent) {
        LOG.info("popupAddContextMenu: " + addButton.getScene().getRoot().getStyleClass().toString());
        rebuildTilesMenu();
        MenuHelper.fireContextMenuEvent(actionEvent, Side.BOTTOM, 0, 2);
    }

    /**
     * Returns a Region representing the icon for a menu item.
     * Utility to create a region with a style class defined in CSS as the icon graphic to the left of the menu item.
     *
     * @param styleClass
     * @return
     */
    private Region createMenuIcon(String styleClass) {
        Region graphic = new Region();
        graphic.getStyleClass().add(styleClass);
        return graphic;
    }

    /**
     * Creates a new concept window when triggered from the menu.
     * <p>     * This method creates a new concept window with default NID_TEXT display type
     * and no predefined concept. The user can then create or select a concept to work with.
     *
     * @param actionEvent The event triggered by selecting the menu item
     */
    @FXML
    public void newCreateConceptWindow(ActionEvent actionEvent) {
        createConceptWindow(null, NID_TEXT, null);
    }

    /**
     * Opens the standard "Concept" window in create mode when triggered from the menu.
     * <p>
     * "Concept" is a standard (application-provided) KL window definition stored under
     * kl-editor-app/standard-windows.
     *
     * @param actionEvent The event triggered by selecting the menu item
     */
    @FXML
    public void newCreateConcept2Window(ActionEvent actionEvent) {
        newCreateStandardKLWindow(StandardEditorWindows.CONCEPT_WINDOW);
    }

    /**
     * Opens the standard "Pattern" window in create mode when triggered from the menu.
     * <p>
     * "Pattern" is a standard (application-provided) KL window definition stored under
     * kl-editor-app/standard-windows.
     *
     * @param actionEvent The event triggered by selecting the menu item
     */
    @FXML
    public void newCreatePattern2Window(ActionEvent actionEvent) {
        newCreateStandardKLWindow(StandardEditorWindows.PATTERN_WINDOW);
    }

    /**
     * Opens the named standard (application-provided) KL window in create mode, seeding the
     * standard window definitions first so the named definition exists on disk.
     *
     * @param windowTitle the title of the standard window (e.g. {@link StandardEditorWindows#CONCEPT_WINDOW})
     */
    private void newCreateStandardKLWindow(String windowTitle) {
        newCreateStandardKLWindow(null, windowTitle);
    }

    /**
     * Opens the named standard (application-provided) KL window for the given entity, seeding the
     * standard window definitions first so the named definition exists on disk.
     *
     * @param entityFacade the entity the window is about, or {@code null} to open in create mode
     * @param windowTitle  the title of the standard window (e.g. {@link StandardEditorWindows#CONCEPT_WINDOW})
     */
    public void newCreateStandardKLWindow(EntityFacade entityFacade, String windowTitle) {
        newCreateStandardKLWindow(entityFacade, windowTitle, null);
    }

    /**
     * Opens the named standard KL window for the given entity beside the window a node is in.
     *
     * @param entityFacade the entity the window is about, or {@code null} to open in create mode
     * @param windowTitle  the title of the standard window
     * @param near         the node the window opens beside; null places it as usual
     */
    public void newCreateStandardKLWindow(EntityFacade entityFacade, String windowTitle, Node near) {
        if (journalBody != null) {
            // No canvas here: the partner journal opens the window, and comes to the front to show it.
            partner().ifPresent(partner -> {
                partner.showOrOpenStandardKLWindow(entityFacade, windowTitle);
                partner.windowToFront();
            });
            return;
        }
        GenPurposeKLWindow window = standardKLWindow(entityFacade, windowTitle);
        placeNear(window, near);
        setupWorkspaceWindow(window);
    }

    /**
     * Shows the named standard KL window for an entity as a peek at a node (KEC 2026-10-31): a
     * transient popover that a click outside or Esc closes, leaving nothing in the journal, and
     * that <em>Keep in journal</em> places as a window beside the one the node is in.
     *
     * @param entityFacade the entity the window is about
     * @param windowTitle  the title of the standard window
     * @param near         the node the peek is anchored at
     */
    public void peekStandardKLWindow(EntityFacade entityFacade, String windowTitle, Node near) {
        if (near == null || near.getScene() == null) {
            newCreateStandardKLWindow(entityFacade, windowTitle, near);
            return;
        }
        GenPurposeKLWindow window = standardKLWindow(entityFacade, windowTitle);
        javafx.geometry.Bounds at = near.localToScreen(near.getBoundsInLocal());
        String title = entityFacade == null ? windowTitle
                : journalViewProperties.calculator().getPreferredDescriptionTextWithFallbackOrNid(entityFacade.nid());
        PeekPopover peek = PeekPopover.show(window.fxObject(), KLWorkspace.DEFAULT_WINDOW_WIDTH, title, near,
                at.getMinX(), at.getMaxY(),
                () -> {
                    if (journalBody != null) {
                        // Nowhere here to keep it: the partner journal opens the same component, and this card goes.
                        window.delete();
                        newCreateStandardKLWindow(entityFacade, windowTitle, null);
                        return;
                    }
                    placeNear(window, near);
                    setupWorkspaceWindow(window);
                },
                window::delete);
        // the card's own close button closes the peek; chips inside it offer the same menu as the journal's
        window.setOnClose(peek::hide);
        KonceptBadge.contributeMenuItems(peek.content(), this::componentMenuItems);
        window.onShown();
    }

    /**
     * Opens the standard KL Semantic window: on a semantic, or, given a pattern, to create a new
     * semantic of that pattern. Its definition is generated for the pattern rather than seeded,
     * so there is nothing to ensure first. Like the other standard windows it derives its
     * coordinate from the journal's.
     *
     * @param semanticOrPattern the semantic to show, or the pattern to create a semantic of
     */
    public void newCreateSemanticKLWindow(EntityFacade semanticOrPattern) {
        GenPurposeKLWindowFactory factory =
                (GenPurposeKLWindowFactory) getFactory(EntityKlWindowTypes.GEN_PURPOSE_KL);
        GenPurposeKLWindow window;
        if (semanticOrPattern instanceof PatternFacade pattern) {
            window = factory.createSemanticWindow(journalTopic, null, pattern, journalViewProperties, null);
        } else {
            long patternNid = EntityHandle.get(semanticOrPattern.nid()).expectSemantic().patternNid();
            window = factory.createSemanticWindow(journalTopic, semanticOrPattern, PatternFacade.make(patternNid),
                    journalViewProperties, null);
        }
        setupWorkspaceWindow(window);
    }

    private GenPurposeKLWindow standardKLWindow(EntityFacade entityFacade, String windowTitle) {
        final KometPreferences appPreferences = KometPreferencesImpl.getConfigurationRootPreferences();
        final KometPreferences standardWindowsPreferences =
                appPreferences.node(KL_EDITOR_APP).node(KL_STANDARD_WINDOWS_DIR);

        StandardEditorWindows.ensureStandardWindows(standardWindowsPreferences, journalViewProperties.calculator());

        return standardKLWindow(entityFacade, windowTitle, journalViewProperties);
    }

    /** The named standard KL window under a view, from the definitions already seeded. */
    private GenPurposeKLWindow standardKLWindow(EntityFacade entityFacade, String windowTitle, ViewProperties viewProperties) {
        GenPurposeKLWindowFactory factory =
                (GenPurposeKLWindowFactory) getFactory(EntityKlWindowTypes.GEN_PURPOSE_KL);
        return factory.create(journalTopic, entityFacade, viewProperties, null,
                KometPreferencesImpl.getConfigurationRootPreferences().node(KL_EDITOR_APP)
                        .node(KL_STANDARD_WINDOWS_DIR).node(windowTitle));
    }

    /**
     * Opens the named standard KL window on an entity under a view, writing nothing to the store:
     * see {@link MakeKLWindowEvent#VIEW_STANDARD_WINDOW}. The journal seeded the definitions when
     * it opened.
     *
     * @param entityFacade   the entity the window is about
     * @param windowTitle    the title of the standard window
     * @param viewProperties the view the window reads; null reads the journal's
     */
    public void viewStandardKLWindow(EntityFacade entityFacade, String windowTitle, ViewProperties viewProperties) {
        setupWorkspaceWindow(standardKLWindow(entityFacade, windowTitle,
                viewProperties == null ? journalViewProperties : viewProperties));
    }

    /** Names the node a new window opens beside, for the workspace's placement. */
    private static void placeNear(ChapterKlWindow<Pane> window, Node near) {
        if (near != null) {
            window.fxObject().getProperties().put(KLWorkspace.WINDOW_PLACE_NEAR_KEY, near);
        }
    }

    /*******************************************************************************
     *  A journal of one thing, and its partner journal                            *
     ******************************************************************************/

    /**
     * Whether this journal shows one thing in place of a canvas of windows.
     *
     * @return true when the journal has a body
     */
    public boolean hasBody() {
        return journalBody != null;
    }

    /**
     * Shows this journal's body in place of its canvas, when its preferences name one. The canvas is hidden,
     * never taken out of the scene graph, and the "+" button goes with it: there is nowhere here to add a
     * window.
     */
    private void installBody(KometPreferences journalPreferences) {
        Optional<String> providerClassName = journalPreferences.get(BODY_PROVIDER_KEY);
        if (journalBody != null || providerClassName.isEmpty()) {
            return;
        }
        Optional<KlJournalBodyProvider> provider = KlJournalBodies.provider(providerClassName.get());
        if (provider.isEmpty()) {
            LOG.warn("Journal '{}' names a body no plugin provides ({}); it opens with its canvas",
                    getTitle(), providerClassName.get());
            return;
        }
        String argument = journalPreferences.get(BODY_ARGUMENT_KEY).orElse(null);
        journalPreferences.remove(BODY_ARGUMENT_KEY);   // the body keeps what it shows from here on
        journalBody = provider.get().create(new KlJournalBodyProvider.Host(journalPreferences.node(BODY_NODE),
                journalViewProperties, new JournalKlContext(journalViewProperties.nodeView()), journalTopic, argument));
        Region bodyNode = journalBody.fxObject();
        // As large as the journal's working area, whatever its content asks for: the journal's root declares
        // its minimum size as its preferred size, and a long document would push it past its window.
        bodyNode.setMinSize(0, 0);
        bodyNode.setPrefSize(0, 0);
        bodyNode.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        // The body's chips get the journal's chip menu, as the canvas's do.
        KonceptBadge.contributeMenuItems(bodyNode, this::componentMenuItems);
        workspace.setVisible(false);
        workspace.setManaged(false);
        journalBodyStack.getChildren().add(bodyNode);
        addButton.setVisible(false);
        addButton.setManaged(false);
        installPartnerMenu();
        BODY_JOURNALS.add(this);
        partnershipsChanged();
        LOG.info("Journal '{}' shows the body of {}", getTitle(), providerClassName.get());
    }

    /** The open journals that show a body: what the journals that are partner to them list. */
    private static final List<JournalController> BODY_JOURNALS = new ArrayList<>();
    /** Advanced whenever a journal with a body opens, closes or changes its partner. */
    private static final javafx.beans.property.ReadOnlyIntegerWrapper PARTNERSHIPS = new javafx.beans.property.ReadOnlyIntegerWrapper();

    private static void partnershipsChanged() {
        PARTNERSHIPS.set(PARTNERSHIPS.get() + 1);
    }

    /** @return a count that changes whenever a journal with a body opens, closes or changes its partner */
    static javafx.beans.property.ReadOnlyIntegerProperty partnershipsProperty() {
        return PARTNERSHIPS.getReadOnlyProperty();
    }

    /** @return the open journals that show a body and have this journal as their partner, in the order they opened */
    List<JournalController> partneredBodies() {
        return BODY_JOURNALS.stream().filter(journal -> journalTopic.equals(journal.savedPartner())).toList();
    }

    /** @return this journal's body, or {@code null} for a journal with a canvas */
    KlJournalBody body() {
        return journalBody;
    }

    /** @return the view this journal's windows are read under */
    ViewProperties viewProperties() {
        return journalViewProperties;
    }

    /**
     * Opens a component's standard window in this journal, or shows the one it already has open on it.
     *
     * @param entity a concept or a pattern; any other component has no standard window, and nothing opens
     */
    void showOrOpen(Entity<?> entity) {
        if (entity instanceof ConceptEntity<?>) {
            showOrOpenStandardKLWindow(entity, StandardEditorWindows.CONCEPT_WINDOW);
        } else if (entity instanceof PatternEntity<?>) {
            showOrOpenStandardKLWindow(entity, StandardEditorWindows.PATTERN_WINDOW);
        }
    }

    /**
     * Opens a new journal whose working area is one body, as an {@link OpenJournalBodyEvent} asks. This
     * journal becomes its partner; a journal that itself shows a body hands on its own partner instead.
     */
    private void openJournalWithBody(OpenJournalBodyEvent event) {
        final UUID topic = UUID.randomUUID();
        if (JournalNames.get().rename(topic, event.getJournalName()).isEmpty()) {
            JournalNames.get().rename(topic, "Document");
        }
        final KometPreferences preferences = getJournalPreferences(topic);
        preferences.put(BODY_PROVIDER_KEY, event.getProviderClassName());
        if (event.getArgument() != null) {
            preferences.put(BODY_ARGUMENT_KEY, event.getArgument());
        }
        final UUID partnerTopic = journalBody == null ? journalTopic : savedPartner();
        if (partnerTopic != null) {
            preferences.put(PARTNER_JOURNAL_KEY, partnerTopic.toString());
        }
        try {
            preferences.flush();
        } catch (BackingStoreException e) {
            LOG.error("Could not save the new journal '{}'", event.getJournalName(), e);
        }
        // Beside this window rather than over all of it, and no wider than a document needs: the two
        // journals are used together.
        final Stage stage = (Stage) journalRootPane.getScene().getWindow();
        final PrefX settings = newJournalSettings(topic)
                .setValue(JOURNAL_XPOS, stage.getX() + BODY_JOURNAL_OFFSET)
                .setValue(JOURNAL_YPOS, stage.getY() + BODY_JOURNAL_OFFSET)
                .setValue(JOURNAL_WIDTH, Math.min(stage.getWidth(), BODY_JOURNAL_WIDTH))
                .setValue(JOURNAL_HEIGHT, stage.getHeight());
        journalEventBus.publish(JOURNAL_TOPIC, new JournalTileEvent(this, JournalTileEvent.CREATE_JOURNAL_TILE, settings));
        journalEventBus.publish(JOURNAL_TOPIC, new CreateJournalEvent(this, CreateJournalEvent.CREATE_JOURNAL, settings));
    }

    /** How far down and right of its partner's window a new journal with a body opens. */
    private static final double BODY_JOURNAL_OFFSET = 48;
    /** The widest a new journal with a body opens: a document's measure, a tray beside it and the assistant. */
    private static final double BODY_JOURNAL_WIDTH = 1180;

    /** What the app needs to open a journal: its topic, its preferences folder and the view it overrides. */
    private PrefX newJournalSettings(UUID topic) {
        return PrefX.create()
                .setValue(JOURNAL_TOPIC, topic)
                .setValue(JOURNAL_DIR_NAME, KlWindowPreferencesUtils.getJournalDirName(topic))
                .setValue(dev.ikm.komet.preferences.JournalWindowSettings.PARENT_VIEW_COORDINATES, windowView);
    }

    /**
     * Hands a window-opening gesture published on this journal's topic to the partner journal, when this
     * journal shows a body and so has no canvas for the window.
     *
     * @param gesture the gesture, as published
     * @return whether the gesture is the partner's to answer: true for every such gesture of a journal with a body
     */
    private boolean sentToPartner(dev.ikm.tinkar.events.Evt gesture) {
        if (journalBody == null) {
            return false;
        }
        partner().ifPresentOrElse(partner -> {
            journalEventBus.publish(partner.journalTopic, gesture);
            partner.windowToFront();
        }, () -> LOG.warn("Journal '{}' has no partner journal to open a window in", getTitle()));
        return true;
    }

    /**
     * Shows the window this journal already has open on a component, or opens its standard window. A window
     * asked for from a journal of one thing is asked for where the person cannot see what this journal has
     * open, so asking twice must not make two.
     */
    private void showOrOpenStandardKLWindow(EntityFacade entityFacade, String windowTitle) {
        if (entityFacade != null) {
            for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
                if (window instanceof AbstractEntityChapterKlWindow open && open.getEntityFacade() != null
                        && open.getEntityFacade().nid() == entityFacade.nid()) {
                    RevealWindowEvent.reveal(open.fxObject());
                    return;
                }
            }
        }
        newCreateStandardKLWindow(entityFacade, windowTitle, null);
    }

    /** The topic of this journal's saved partner, or {@code null} when it has none. */
    private UUID savedPartner() {
        return getJournalPreferences(journalTopic).get(PARTNER_JOURNAL_KEY).map(UUID::fromString).orElse(null);
    }

    /** Makes a journal this journal's partner from now on. */
    private void savePartner(UUID partnerTopic) {
        final KometPreferences preferences = getJournalPreferences(journalTopic);
        preferences.put(PARTNER_JOURNAL_KEY, partnerTopic.toString());
        try {
            preferences.flush();
        } catch (BackingStoreException e) {
            LOG.error("Could not save the partner of journal '{}'", getTitle(), e);
        }
        refreshPartnerMenu();
        partnershipsChanged();
    }

    /** The open journal of a topic that has a canvas; {@code null} when it is closed or shows a body itself. */
    private static JournalController openCanvasJournal(UUID topic) {
        for (JournalController journal : OPEN_JOURNALS) {
            if (journal.journalTopic.equals(topic) && journal.journalBody == null) {
                return journal;
            }
        }
        return null;
    }

    /**
     * The journal where the windows opened from this journal's body are placed: the saved partner, opened
     * first when it is closed. When this journal has no partner, or its partner has been deleted, a new
     * journal is made and becomes the partner.
     *
     * @return the partner, open; empty when no journal could be opened
     */
    private Optional<JournalController> partner() {
        final UUID saved = savedPartner();
        if (saved != null) {
            JournalController open = openCanvasJournal(saved);
            // A saved journal's node records its topic; a deleted journal's node is gone, or contains a name alone.
            if (open == null && getJournalPreferences(saved).getUuid(JOURNAL_TOPIC).isPresent()) {
                final KometPreferences savedPreferences = getJournalPreferences(saved);
                final PrefX settings = newJournalSettings(saved);
                if (savedPreferences.hasKey(JOURNAL_HEIGHT)) {
                    settings.setValue(JOURNAL_XPOS, savedPreferences.getDouble(JOURNAL_XPOS, 0))
                            .setValue(JOURNAL_YPOS, savedPreferences.getDouble(JOURNAL_YPOS, 0))
                            .setValue(JOURNAL_WIDTH, savedPreferences.getDouble(JOURNAL_WIDTH, 0))
                            .setValue(JOURNAL_HEIGHT, savedPreferences.getDouble(JOURNAL_HEIGHT, 0));
                }
                journalEventBus.publish(JOURNAL_TOPIC,
                        new CreateJournalEvent(this, CreateJournalEvent.CREATE_JOURNAL, settings));
                open = openCanvasJournal(saved);
            }
            if (open != null) {
                return Optional.of(open);
            }
        }
        final UUID created = UUID.randomUUID();
        JournalNames.get().rename(created, "Partner of " + getTitle());
        final PrefX settings = newJournalSettings(created);
        journalEventBus.publish(JOURNAL_TOPIC, new JournalTileEvent(this, JournalTileEvent.CREATE_JOURNAL_TILE, settings));
        journalEventBus.publish(JOURNAL_TOPIC, new CreateJournalEvent(this, CreateJournalEvent.CREATE_JOURNAL, settings));
        final JournalController opened = openCanvasJournal(created);
        if (opened != null) {
            savePartner(created);
        }
        return Optional.ofNullable(opened);
    }

    /** The partner's name for a menu, whether or not it is open; what will be made, when there is none. */
    private String partnerName() {
        final UUID saved = savedPartner();
        final String name = saved == null ? "" : JournalNames.get().name(saved);
        return name.isBlank() ? "a new journal" : name;
    }

    /** Adds the partner control to the header of a journal with a body, after the journal's name. */
    private void installPartnerMenu() {
        partnerMenuButton = new MenuButton();
        partnerMenuButton.setId("partnerJournalMenu");
        partnerMenuButton.getStyleClass().add("partner-journal-menu");
        partnerMenuButton.setTooltip(new javafx.scene.control.Tooltip(
                "The journal where concepts and cards opened from here are placed"));
        partnerMenuButton.setOnShowing(e -> fillPartnerMenu());
        journalNameBox.getChildren().add(journalNameBox.getChildren().indexOf(journalNameField) + 1, partnerMenuButton);
        refreshPartnerMenu();
    }

    /** Brings the partner control in line with the saved partner; its text follows the partner's name. */
    private void refreshPartnerMenu() {
        if (partnerMenuButton == null) {
            return;
        }
        final UUID saved = savedPartner();
        partnerMenuButton.textProperty().unbind();
        if (saved == null) {
            partnerMenuButton.setText("No partner journal");
        } else {
            partnerMenuButton.textProperty().bind(JournalNames.get().nameProperty(saved)
                    .map(name -> name.isBlank() ? "No partner journal" : "Partner: " + name));
        }
        fillPartnerMenu();
    }

    /** The partner control's menu: show the partner, or make another open journal the partner. */
    private void fillPartnerMenu() {
        final UUID saved = savedPartner();
        final List<MenuItem> items = new ArrayList<>();
        final MenuItem show = new MenuItem(saved == null ? "Open a new partner journal" : "Show partner journal");
        show.setId("partnerJournalShow");
        show.setOnAction(e -> partner().ifPresent(JournalController::windowToFront));
        items.add(show);
        final List<JournalController> others = OPEN_JOURNALS.stream()
                .filter(journal -> journal != this && journal.journalBody == null
                        && !journal.journalTopic.equals(saved))
                .toList();
        if (!others.isEmpty()) {
            items.add(new SeparatorMenuItem());
            for (JournalController other : others) {
                final MenuItem choose = new MenuItem("Use " + other.getTitle() + " as partner");
                choose.setOnAction(e -> savePartner(other.journalTopic));
                items.add(choose);
            }
        }
        partnerMenuButton.getItems().setAll(items);
    }

    /**
     * What a chip's right-click menu offers for its component, beside copying: a peek at its
     * standard card, the card as a window beside the chip's, and a concept's place in the navigator.
     */
    private List<MenuItem> componentMenuItems(KonceptBadge badge, long nid) {
        Entity<?> entity = EntityHandle.get(nid).orNull();
        String windowTitle;
        if (entity instanceof ConceptEntity<?>) {
            windowTitle = StandardEditorWindows.CONCEPT_WINDOW;
        } else if (entity instanceof PatternEntity<?>) {
            windowTitle = StandardEditorWindows.PATTERN_WINDOW;
        } else {
            return List.of();
        }
        MenuItem peek = new MenuItem("Peek");
        peek.setOnAction(e -> peekStandardKLWindow(entity, windowTitle, badge));
        // A journal with a body names where the window goes: its partner journal.
        MenuItem open = new MenuItem(journalBody == null
                ? "Open in " + windowTitle.toLowerCase(Locale.ROOT) + " window"
                : "Open in " + partnerName());
        open.setOnAction(e -> newCreateStandardKLWindow(entity, windowTitle, badge));
        List<MenuItem> items = new ArrayList<>(List.of(peek, open));
        if (entity instanceof ConceptEntity<?> concept) {
            MenuItem navigator = new MenuItem("Show in navigator");
            navigator.setOnAction(e -> journalEventBus.publish(journalTopic, new ShowNavigationalPanelEvent(this,
                    ShowNavigationalPanelEvent.SHOW_CONCEPT_NAVIGATIONAL_FROM_CONCEPT, concept)));
            items.add(navigator);
        }
        return items;
    }

    public void newCreateGenPurposeKLWindow(EntityFacade entityFacade, String windowTitle) {
        final KometPreferences appPreferences = KometPreferencesImpl.getConfigurationRootPreferences();
        final KometPreferences userWindowsPreferences = appPreferences.node(KL_EDITOR_APP).node(KL_USER_WINDOWS_DIR);

        final KometPreferences editorWindowPreferences = userWindowsPreferences.node(windowTitle);

        createGenPurposeKLWindow(entityFacade, editorWindowPreferences);
    }

    /**
     * Creates a {@link DynamicCardKlWindow} hosting a kview-free, layout-engine {@code DynamicCard}
     * that realizes the given editor-designed layout, and adds it to the workspace.
     *
     * @param entityFacade            the reference component the layout is about, or {@code null}
     * @param editorWindowPreferences the preferences node of the designed layout
     * @param layoutTitle             the title of the designed layout
     */
    private void createDynamicCardWindow(EntityFacade entityFacade,
                                         KometPreferences editorWindowPreferences,
                                         String layoutTitle,
                                         boolean componentFocused) {
        DynamicCardKlWindow window = DynamicCardKlWindow.create(journalTopic, entityFacade, layoutTitle,
                editorWindowPreferences, componentFocused, journalViewProperties, null);
        setupWorkspaceWindow(window);
    }

    /**
     * Opens the named editor-designed layout as a plain {@link DynamicCardKlWindow} in the workspace.
     *
     * @param entityFacade the reference component, or {@code null}
     * @param windowTitle  the title of the saved editor layout to realize
     */
    public void newCreateDynamicCardWindow(EntityFacade entityFacade, String windowTitle) {
        final KometPreferences appPreferences = KometPreferencesImpl.getConfigurationRootPreferences();
        final KometPreferences userWindowsPreferences = appPreferences.node(KL_EDITOR_APP).node(KL_USER_WINDOWS_DIR);
        final KometPreferences editorWindowPreferences = userWindowsPreferences.node(windowTitle);
        createDynamicCardWindow(entityFacade, editorWindowPreferences, windowTitle, false);
    }

    /**
     * Opens the named editor-designed layout as a component-focused {@link DynamicComponentCard}
     * (hosted in a {@link DynamicCardKlWindow}) in the workspace, with the given component as subject.
     *
     * @param entityFacade the component the card views
     * @param windowTitle  the title of the saved editor layout to realize
     */
    public void newCreateDynamicComponentCardWindow(EntityFacade entityFacade, String windowTitle) {
        final KometPreferences appPreferences = KometPreferencesImpl.getConfigurationRootPreferences();
        final KometPreferences userWindowsPreferences = appPreferences.node(KL_EDITOR_APP).node(KL_USER_WINDOWS_DIR);
        final KometPreferences editorWindowPreferences = userWindowsPreferences.node(windowTitle);
        createDynamicCardWindow(entityFacade, editorWindowPreferences, windowTitle, true);
    }

    /**
     * Creates a new LIDR window when triggered from the menu.
     * <p>     * This method initializes a new LIDR window in creation mode with the current
     * window view context but no predefined device concept.
     *
     * @param actionEvent The event triggered by selecting the menu item
     */
    @FXML
    public void newCreateLidrWindow(ActionEvent actionEvent) {
        createLidrWindow(windowView, null);
    }

    /**
     * Creates a new pattern window when triggered from the menu.
     * <p>     * This method initializes a new pattern window with the current window view
     * properties but no predefined pattern, allowing the user to create or select
     * a pattern to work with.
     *
     * @param actionEvent The event triggered by selecting the menu item
     */
    @FXML
    public void newCreatePatternWindow(ActionEvent actionEvent) {
        createPatternWindow(null, journalOwnedView("JournalController.newCreatePatternWindow"));
    }

    /**
     * Returns the toast of the open journal with the focus, else of the most recently opened open journal,
     * for the view models that report to "the journal" without holding one.
     *
     * @return an open journal's toast, or {@code null} when no journal is open
     */
    /**
     * Every view this journal makes over the landing page's (its own, its panels', its windows'); the landing
     * page outlives every journal, so {@link #shutdown()} disposes them all, or each would keep the journal
     * reachable through what observes it.
     */
    private final List<ViewProperties> journalOwnedViews = new ArrayList<>();

    /** The Komet nodes this journal makes for its panels, closed at {@link #shutdown()}. */
    private final List<KometNode> journalNodes = new ArrayList<>();

    /** Makes an override of the landing page's view that this journal owns and disposes at shutdown. */
    private ViewProperties journalOwnedView(String name) {
        ViewProperties viewProperties = windowView.makeOverridableViewProperties(name);
        journalOwnedViews.add(viewProperties);
        return viewProperties;
    }

    /**
     * Sets {@link #focusedWindowComponentProperty()} from the scene's focus owner: the component of the
     * window the focus owner is inside, or null when focus is outside every window. Focus inside the
     * navigation panel changes nothing, so the window the user came from stays marked in the concept
     * navigator while they explore the tree around its concept.
     */
    private void updateFocusedWindowComponent(Node focusOwner) {
        EntityFacade component = null;
        for (Node node = focusOwner; node != null && component == null; node = node.getParent()) {
            if (node == patternConceptNavigationPanel) {
                return;
            }
            for (ChapterKlWindow<Pane> window : workspace.getWindows()) {
                if (window.fxObject() == node && window instanceof AbstractEntityChapterKlWindow entityWindow) {
                    component = entityWindow.getEntityFacade();
                }
            }
        }
        focusedWindowComponent.set(component);
    }

    /** Clears {@link #focusedWindowComponentProperty()} once no open window frames its component. */
    private void clearFocusedWindowComponentIfClosed() {
        EntityFacade component = getFocusedWindowComponent();
        if (component != null && workspace.getWindows().stream().noneMatch(window ->
                window instanceof AbstractEntityChapterKlWindow entityWindow
                        && entityWindow.getEntityFacade() != null
                        && entityWindow.getEntityFacade().nid() == component.nid())) {
            focusedWindowComponent.set(null);
        }
    }

    public static Toast toast() {
        JournalController journal = openJournal();
        return journal == null ? null : journal.toast;
    }

    /** The open journal with the focus, else the most recently opened one; null when none is open. */
    private static JournalController openJournal() {
        JournalController latest = null;
        for (JournalController journal : OPEN_JOURNALS) {
            latest = journal;
            if (journal.journalRootPane != null && journal.journalRootPane.getScene() != null
                    && journal.journalRootPane.getScene().getWindow() != null
                    && journal.journalRootPane.getScene().getWindow().isFocused()) {
                return journal;
            }
        }
        return latest;
    }

    /***************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     **************************************************************************/

    // -- focused window component
    /**
     * The component framed by the journal window that holds keyboard focus (the one drawn with the
     * larger shadow), or that held it before focus moved into the navigation panel; null while focus
     * is anywhere else.
     */
    private final ReadOnlyObjectWrapper<EntityFacade> focusedWindowComponent =
            new ReadOnlyObjectWrapper<>(this, "focusedWindowComponent");
    public ReadOnlyObjectProperty<EntityFacade> focusedWindowComponentProperty() { return focusedWindowComponent.getReadOnlyProperty(); }
    public EntityFacade getFocusedWindowComponent() { return focusedWindowComponent.get(); }

}
