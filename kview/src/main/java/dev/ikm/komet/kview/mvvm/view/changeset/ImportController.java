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
package dev.ikm.komet.kview.mvvm.view.changeset;

import static dev.ikm.tinkar.events.FrameworkTopics.CALCULATOR_CACHE_TOPIC;
import static dev.ikm.komet.framework.events.appevents.RefreshCalculatorCacheEvent.GLOBAL_REFRESH;
import static dev.ikm.komet.kview.mvvm.viewmodel.ImportViewModel.ImportField.DESTINATION_TOPIC;
import static dev.ikm.komet.kview.mvvm.viewmodel.ImportViewModel.ImportField.SELECTED_FILE;
import static dev.ikm.komet.kview.mvvm.viewmodel.ViewModelKey.VIEW_PROPERTIES;
import com.jpro.webapi.WebAPI;
import dev.ikm.tinkar.events.EvtBusFactory;
import dev.ikm.tinkar.events.FrameworkTopics;
import dev.ikm.komet.framework.events.appevents.RefreshCalculatorCacheEvent;
import dev.ikm.komet.framework.progress.ProgressHelper;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.events.pattern.PatternSavedEvent;
import dev.ikm.komet.kview.mvvm.viewmodel.ImportViewModel;
import dev.ikm.tinkar.common.alert.AlertStreams;
import dev.ikm.tinkar.common.service.EntityCountSummary;
import dev.ikm.tinkar.common.service.TrackingCallable;
import dev.ikm.komet.kview.storage.StorageGestures;
import dev.ikm.komet.layout.storage.KlFileImportProvider;
import dev.ikm.komet.layout.storage.KlStorage;
import dev.ikm.tinkar.coordinate.Coordinates;
import dev.ikm.tinkar.coordinate.edit.EditCoordinate;
import dev.ikm.tinkar.entity.load.LoadEntitiesFromProtobufFile;
import dev.ikm.tinkar.entity.scope.ScopeOperations;
import dev.ikm.tinkar.importer.registry.Registry;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;
import one.jpro.platform.file.ExtensionFilter;
import one.jpro.platform.file.FileSource;
import one.jpro.platform.file.dropper.FileDropper;
import one.jpro.platform.file.picker.FileOpenPicker;
import org.carlfx.cognitive.loader.InjectViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import static dev.ikm.komet.kview.events.EventTopics.SAVE_PATTERN_TOPIC;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;

/**
 * The {@code ImportController} class manages the user interface interactions
 * for importing datasets within the application. It handles file selection via
 * drag-and-drop or browsing, validates the selected file, and initiates the import process.
 *
 * <p>This controller is associated with the FXML view and interacts with the
 * {@link ImportViewModel} to maintain the state and validation of the import form.</p>
 */
public class ImportController {

    private static final Logger LOG = LoggerFactory.getLogger(ImportController.class);

    /**
     * Pseudo-class applied to the drop area when files are being dragged over it.
     */
    private static final PseudoClass FILES_DRAG_OVER_PSEUDO_CLASS = PseudoClass.getPseudoClass("files-drag-over");

    /**
     * Extension filter for ZIP files used in file selection dialogs.
     */
    private static final ExtensionFilter ZIP_EXTENSION_FILTER = ExtensionFilter.of("Zip Files", ".zip");

    /** The file name ending of a zip, which the dialog takes whatever is in it. */
    private static final String ZIP = ".zip";

    /**
     * The area where users can drag and drop dataset files for import.
     */
    @FXML
    private VBox dropDatasetArea;

    /**
     * The label displaying the name of the selected dataset file.
     */
    @FXML
    private Label datasetLabel;

    /**
     * The pane containing the progress indicator for the import operation.
     */
    @FXML
    public StackPane uploadProgressPane;

    /**
     * The button that opens a file chooser dialog for browsing dataset files.
     */
    @FXML
    private Button browseButton;

    /**
     * The button to cancel the import operation and close the dialog.
     */
    @FXML
    private Button cancelButton;

    /**
     * The button to initiate the import process of the selected dataset file.
     */
    @FXML
    private Button importButton;

    /**
     * The ViewModel managing the import form's state and validation logic.
     */
    @InjectViewModel
    private ImportViewModel importViewModel;

    /**
     * The progress indicator for the upload operation.
     */
    private ProgressIndicator uploadProgressIndicator;

    @FXML
    public void initialize() {
        // Create a progress indicator for the upload operation
        uploadProgressIndicator = new ProgressIndicator();

        // Setup file dropper for the drop area
        setupFileDropperHandler(dropDatasetArea);
        setupBrowseHandler(browseButton);

        // Initially validate the view model
        importViewModel.validate();
        importButton.disableProperty().bind(importViewModel.invalidProperty());
    }

    /**
     * Configures the file dropper handler for the specified node. This enables
     * drag-and-drop functionality for importing dataset files.
     *
     * @param dropNode the UI node that will act as the drop area
     */
    private void setupFileDropperHandler(Node dropNode) {
        FileDropper fileDropper = FileDropper.create(dropNode);
        fileDropper.setExtensionFilter(droppedFilter(KlStorage.fileImporters()));
        fileDropper.setOnDragEntered(fileDragEvent ->
                dropNode.pseudoClassStateChanged(FILES_DRAG_OVER_PSEUDO_CLASS, true));
        fileDropper.setOnDragExited(fileDragEvent ->
                dropNode.pseudoClassStateChanged(FILES_DRAG_OVER_PSEUDO_CLASS, false));
        fileDropper.setOnFilesSelected(this::handleSelectedFile);
    }

    /**
     * Sets up the action handler for the browse button. When clicked, it opens a
     * file chooser dialog allowing users to select dataset files for import.
     *
     * @param button the browse button to which the handler is attached
     */
    private void setupBrowseHandler(Button button) {
        button.setOnAction(actionEvent -> {
            FileOpenPicker fileOpenPicker = FileOpenPicker.create(button);
            fileOpenPicker.setTitle("Open Resource File");
            fileOpenPicker.getExtensionFilters().addAll(browsedFilters(KlStorage.fileImporters()));
            fileOpenPicker.setOnFilesSelected(this::handleSelectedFile);
        });
    }

    /**
     * What may be dropped on the dialog: a zip, or a file of a kind that a plugin reads, such as
     * one IKE Document.
     *
     * @param importers the kinds of file that plugins read
     * @return the one filter of the drop area
     */
    public static ExtensionFilter droppedFilter(List<KlFileImportProvider> importers) {
        List<String> endings = new ArrayList<>(List.of(ZIP));
        importers.forEach(importer -> importer.extensions().stream().filter(ending -> !endings.contains(ending)).forEach(endings::add));
        return endings.size() == 1 ? ZIP_EXTENSION_FILTER : new ExtensionFilter("Data sets and documents", List.copyOf(endings));
    }

    /**
     * The filters of the file chooser: zip files first, as before, then one for each kind of file
     * that a plugin reads, then any file.
     *
     * @param importers the kinds of file that plugins read
     * @return the filters in the chooser's order
     */
    public static List<ExtensionFilter> browsedFilters(List<KlFileImportProvider> importers) {
        List<ExtensionFilter> filters = new ArrayList<>(List.of(ZIP_EXTENSION_FILTER));
        for (KlFileImportProvider importer : importers) {
            if (!importer.extensions().isEmpty()) {
                filters.add(new ExtensionFilter(importer.kindName(), List.copyOf(importer.extensions())));
            }
        }
        filters.add(ExtensionFilter.ANY);
        return filters;
    }

    /**
     * Handles the event when files are selected either via drag-and-drop or browsing.
     * It processes the first selected file, updates the ViewModel, and reflects the
     * selection in the UI.
     *
     * @param fileSources the list of selected file sources
     */
    private void handleSelectedFile(List<? extends FileSource> fileSources) {
        if (!fileSources.isEmpty()) {
            FileSource selectedFileSource = fileSources.getFirst();
            if (WebAPI.isBrowser()) {
                uploadProgressIndicator.progressProperty().unbind();
                uploadProgressIndicator.progressProperty().bind(selectedFileSource.progressProperty());
                uploadProgressPane.getChildren().setAll(uploadProgressIndicator);
            }
            selectedFileSource.uploadFileAsync().thenAccept(file -> Platform.runLater(() -> {
                datasetLabel.setText(file.getName());
                importViewModel.setPropertyValue(SELECTED_FILE, file);
                importViewModel.save();
                LOG.info("Selected file for import: {}", file);
            })).exceptionally(throwable -> {
                LOG.error("Error uploading file: ", throwable);
                AlertStreams.dispatchToRoot(new RuntimeException("Error uploading file: " + throwable.getMessage()));
                return null;
            });
        }
    }

    /**
     * Handles the cancel button event by closing the import dialog without performing any action.
     *
     * @param event the action event triggered by clicking the cancel button
     */
    @FXML
    void handleCancelButtonEvent(ActionEvent event) {
        closeDialog();
    }

    /**
     * Handles the import button event by initiating the import process if the ViewModel is valid.
     * It loads entities from the selected Protobuf file and shows a progress indicator.
     *
     * @param event the action event triggered by clicking the import button
     */
    @FXML
    void handleImportButtonEvent(ActionEvent event) {

        if (importViewModel.validProperty().get()) {
            File selectedFile = importViewModel.getPropertyValue(SELECTED_FILE);
            if (ScopeOperations.exportedScope(selectedFile)) {
                // A conversation, or other local data, that Export wrote: checked before anything is loaded, where
                // a data set is loaded as it is (IKE-Network/ike-issues#1313).
                importExported(selectedFile);
                return;
            }
            Optional<KlFileImportProvider> importer = KlStorage.fileImporter(selectedFile.toPath());
            if (importer.isPresent()) {
                // An IKE Document, or a library of them: the plugin that knows the kind reads it and asks before it
                // changes a document this knowledge base has (plan-2026-12-23-documents-as-an-artifact, decision 7).
                importWith(importer.get(), selectedFile);
                return;
            }
            // Connected to a server: import there, where the data lives, rather than into this
            // Komet's local view of it.
            boolean local = RemoteChangesetTask.remote().isEmpty();
            TrackingCallable<EntityCountSummary> importTask = RemoteChangesetTask.remote()
                    .<TrackingCallable<EntityCountSummary>>map(remote -> new RemoteChangesetTask(remote,
                            "Import " + selectedFile.getName() + " on the server",
                            (service, listener, tracker) -> service.importChangeset(selectedFile, listener, tracker)))
                    .orElseGet(() -> new LoadEntitiesFromProtobufFile(selectedFile));
            FrameworkTopics destTopic = importViewModel.getPropertyValue(DESTINATION_TOPIC);
            CompletableFuture<EntityCountSummary> future = ProgressHelper.progress(destTopic, importTask, "Cancel Import");
            future.whenComplete((entityCountSummary, throwable) -> {
                if (throwable != null) {
                    importTask.updateMessage("Import Failed: "+throwable.getMessage());
                    throwable.printStackTrace();
                } else {
                    if (entityCountSummary != null) {
                        EntityCountSummary ecs = entityCountSummary;
                        String completeMsg = importTask.getMessage();
                        importTask.updateMessage("%s - total: %,d, C: %,d, Sem: %,d, P: %,d, Stamps: %,d".formatted(
                                completeMsg,
                                ecs.getTotalCount(),
                                ecs.conceptCount(),
                                ecs.semanticCount(),
                                ecs.patternCount(),
                                ecs.stampCount())
                        );
                    }
                    // What this store is made of now: a local load is registered here; a server
                    // registers its own (IKE-Network/ike-issues#1304).
                    if (local) {
                        Registry.registerLoad(List.of(selectedFile.toPath()), Instant.now());
                    }
                    // Refresh the Pattern Navigation
                    EvtBusFactory.getDefaultEvtBus().publish(SAVE_PATTERN_TOPIC,new PatternSavedEvent(event.getSource(), PatternSavedEvent.PATTERN_UPDATE_EVENT));

                    EvtBusFactory.getDefaultEvtBus().publish(CALCULATOR_CACHE_TOPIC, new RefreshCalculatorCacheEvent(event.getSource(), GLOBAL_REFRESH));

                }

            });

            closeDialog();
            LOG.info("Importing dataset from file: {}", selectedFile);
        }
    }

    /** Closes the dialog and imports a file that Export wrote, reporting in the window the dialog was opened from. */
    private void importExported(File file) {
        Window owner = ((Stage) cancelButton.getScene().getWindow()).getOwner();
        Node from = owner == null || owner.getScene() == null ? null : owner.getScene().getRoot();
        closeDialog();
        if (RemoteChangesetTask.remote().isPresent()) {
            StorageGestures.report(from, StorageGestures.IMPORT, false, "Not imported. This Komet reads its knowledge base from a server,"
                    + " and an exported conversation is imported into a knowledge base opened here.");
            return;
        }
        StorageGestures.importFile(from, file, Coordinates.Edit.Default(), () -> { });
    }

    /** Closes the dialog and imports a file that a plugin reads, reporting in the window the dialog was opened from. */
    private void importWith(KlFileImportProvider importer, File file) {
        Window owner = ((Stage) cancelButton.getScene().getWindow()).getOwner();
        Node from = owner == null || owner.getScene() == null ? null : owner.getScene().getRoot();
        EditCoordinate edit = edit();
        closeDialog();
        if (RemoteChangesetTask.remote().isPresent()) {
            StorageGestures.report(from, StorageGestures.IMPORT, false, "Not imported. This Komet reads its knowledge base from a server, and "
                    + file.getName() + " is imported into a knowledge base opened here.");
            return;
        }
        LOG.info("Importing {} as {}", file, importer.kindName());
        StorageGestures.importWith(from, file, importer, edit, () -> { });
    }

    /**
     * The edit coordinate that what a plugin imports is written with: the one of the view the
     * dialog was opened with, whose author is the person signed in, so that a document they import
     * is written by them, as a document they copy in is.
     */
    private EditCoordinate edit() {
        ViewProperties properties = importViewModel.getPropertyValue(VIEW_PROPERTIES);
        return properties == null ? Coordinates.Edit.Default() : properties.nodeView().editCoordinate().toEditCoordinateRecord();
    }

    /**
     * Closes the import dialog window.
     */
    private void closeDialog() {
        Stage stage = (Stage) cancelButton.getScene().getWindow();
        if (stage != null) {
            stage.close();
        }
    }
}
