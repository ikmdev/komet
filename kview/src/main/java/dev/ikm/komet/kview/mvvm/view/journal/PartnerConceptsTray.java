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

import dev.ikm.komet.framework.controls.KonceptBadge;
import dev.ikm.komet.kview.mvvm.model.JournalNames;
import dev.ikm.komet.layout.body.KlNamedConcept;
import dev.ikm.komet.layout.tray.KlSidebarTray;
import dev.ikm.tinkar.common.service.PrimitiveData;
import dev.ikm.tinkar.entity.Entity;
import dev.ikm.tinkar.entity.EntityHandle;
import javafx.beans.InvalidationListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.ObservableIntegerValue;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The tray of a journal that is partner to journals of one document each: for every such document that is
 * open, what it names. The concepts the knowledge base does not have come first, since they are the ones
 * still to be made, each with Create; then the candidates, words a statement uses where it needs a concept
 * and none is chosen yet, each with the field it stands in; then the concepts the knowledge base has, each as its chip, with the journal's own
 * chip menu, and opened in this journal by a double-click; then the statements, what the document states
 * with a value, each as its sentence under its value, since a statement is not a concept like the others.
 * A statement has Create too, which writes the complex concept its sentence names, and Open once the
 * knowledge base has that. Every row has Show, which shows where the document names it. The count on the tray's toggle is of the concepts not
 * in the knowledge base. The journal shows the toggle only while it is partner to an open document.
 */
final class PartnerConceptsTray implements KlSidebarTray {

    /** The sidebar toggle's id. */
    static final String TOGGLE_ID = "partnerConceptsToggle";
    /** The toggle's tooltip. */
    static final String TOOLTIP = "Document concepts: what the documents this journal is partner to name";
    /** The toggle's icon: a page with a list on it. */
    static final String ICON = "M14 2H6c-1.1 0-2 .9-2 2v16c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V8l-6-6Zm4 18H6V4h7v5h5v11ZM7 11h2v2H7v-2Zm3 0h7v2h-7v-2Zm-3 4h2v2H7v-2Zm3 0h7v2h-7v-2Z";

    private static final String TRAY_ID = "partnerConceptsTray";

    private final JournalController journal;
    private final VBox root = new VBox();
    private final VBox sections = new VBox();
    private final SimpleIntegerProperty waiting = new SimpleIntegerProperty();
    private final ReadOnlyBooleanWrapper hasDocuments = new ReadOnlyBooleanWrapper();
    /** The lists followed, by identity: a document's list is followed while its journal is a partnered one. */
    private final Map<ObservableList<KlNamedConcept>, ListChangeListener<KlNamedConcept>> followed = new IdentityHashMap<>();
    private final InvalidationListener partnershipsChanged = observable -> refresh();

    PartnerConceptsTray(JournalController journal) {
        this.journal = journal;
        root.setId(TRAY_ID);
        root.getStyleClass().addAll("unpublished-changes-container", "trash-container", "partner-concepts");
        root.setPrefWidth(372);

        Label title = new Label("Document concepts");
        title.getStyleClass().add("title-label");
        HBox titleRow = new HBox(title);
        titleRow.getStyleClass().add("title-row");
        Label subtitle = new Label("What the documents this journal is partner to name");
        subtitle.getStyleClass().add("subtitle-label");
        VBox header = new VBox(titleRow, subtitle);
        header.getStyleClass().add("header");

        sections.getStyleClass().add("partner-concepts-sections");
        ScrollPane scroll = new ScrollPane(sections);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("partner-concepts-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        root.getChildren().addAll(header, scroll);

        JournalController.partnershipsProperty().addListener(partnershipsChanged);
        refresh();
    }

    @Override
    public Pane fxObject() {
        return root;
    }

    @Override
    public ObservableIntegerValue badge() {
        return waiting;
    }

    /** @return whether this journal is partner to an open journal of a document */
    ReadOnlyBooleanProperty hasDocumentsProperty() {
        return hasDocuments.getReadOnlyProperty();
    }

    @Override
    public void shown() {
        refresh();                                                // what the knowledge base has may have changed since
    }

    @Override
    public void shutdown() {
        JournalController.partnershipsProperty().removeListener(partnershipsChanged);
        unfollow();
    }

    private void unfollow() {
        followed.forEach(ObservableList::removeListener);
        followed.clear();
    }

    /** Reads the partnered documents and what they name, and draws the list again. */
    private void refresh() {
        unfollow();
        List<JournalController> documents = journal.partneredBodies();
        List<Node> drawn = new ArrayList<>();
        int notHad = 0;
        for (JournalController document : documents) {
            ObservableList<KlNamedConcept> named = document.body().namedConcepts();
            ListChangeListener<KlNamedConcept> listener = change -> refresh();
            named.addListener(listener);
            followed.put(named, listener);
            List<KlNamedConcept> missing = new ArrayList<>();
            List<KlNamedConcept> had = new ArrayList<>();
            List<KlNamedConcept> statements = new ArrayList<>();
            List<KlNamedConcept> candidates = new ArrayList<>();
            for (KlNamedConcept concept : named) {
                switch (concept.kind()) {
                    case STATEMENT -> statements.add(concept);    // something stated with a value: not a concept, whatever names it
                    case CANDIDATE -> candidates.add(concept);    // words where a concept is needed and none is chosen yet
                    case CONCEPT -> (inKnowledgeBase(concept) ? had : missing).add(concept);
                }
            }
            notHad += missing.size();
            drawn.add(section(document, missing, candidates, had, statements));
        }
        if (documents.isEmpty()) {
            Label none = new Label("No open document has this journal as its partner.");
            none.getStyleClass().add("subtitle-label");
            none.setWrapText(true);
            drawn.add(none);
        }
        sections.getChildren().setAll(drawn);
        waiting.set(notHad);
        hasDocuments.set(!documents.isEmpty());
    }

    /**
     * Whether the knowledge base has a concept as this journal's view reads it, a version not yet
     * published included. A record left with no version, its one version discarded, is not a concept
     * the knowledge base has.
     */
    private boolean inKnowledgeBase(KlNamedConcept concept) {
        try {
            if (!PrimitiveData.running() || !PrimitiveData.get().hasPublicId(concept.publicId())) {
                return false;
            }
            return journal.viewProperties() == null
                    || journal.viewProperties().calculator().latest(PrimitiveData.nid(concept.publicId())).isPresent();
        } catch (RuntimeException storeCannotSay) {
            return false;
        }
    }

    /**
     * One document: its journal's name with a way to it, then what it names. The concepts still to be made
     * come first, then the concepts the knowledge base has, then the statements: what the document states
     * with a value, each with its value, drawn as a sentence and not as a concept's chip.
     */
    private Node section(JournalController document, List<KlNamedConcept> missing, List<KlNamedConcept> candidates,
                         List<KlNamedConcept> had, List<KlNamedConcept> statements) {
        Label name = new Label();
        name.textProperty().bind(JournalNames.get().nameProperty(document.getJournalTopic()));
        name.getStyleClass().add("partner-concepts-document");
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        Button show = new Button("Show document");
        show.getStyleClass().add("partner-concepts-show");
        show.setMinWidth(Region.USE_PREF_SIZE);
        show.setTooltip(new Tooltip("Bring the document's journal to the front"));
        show.setOnAction(e -> document.windowToFront());
        HBox heading = new HBox(8, name, show);
        heading.getStyleClass().add("partner-concepts-heading");

        VBox section = new VBox(heading);
        section.getStyleClass().add("partner-concepts-section");
        if (missing.isEmpty() && candidates.isEmpty() && had.isEmpty() && statements.isEmpty()) {
            Label none = new Label("The document names no concepts and no statements.");
            none.getStyleClass().add("subtitle-label");
            section.getChildren().add(none);
            return section;
        }
        Label notice = new Label();
        notice.getStyleClass().add("partner-concepts-notice");
        notice.setWrapText(true);
        notice.setMinHeight(Region.USE_PREF_SIZE);
        notice.setVisible(false);
        notice.setManaged(false);
        section.getChildren().add(notice);                        // under the document's name, over every group
        group(section, "Concepts not in the knowledge base", missing, concept -> {
            KonceptBadge badge = new KonceptBadge(concept.publicId(), concept.name());
            badge.setDefinitionPopoutVisible(false);
            HBox row = row(badge, concept, document);
            if (document.body().canCreate(concept)) {
                Tooltip.install(badge, new Tooltip("The document names this concept; the knowledge base has none of that identity yet"));
                Button create = new Button("Create");
                create.getStyleClass().add("partner-concepts-create");
                create.setMinWidth(Region.USE_PREF_SIZE);
                create.setTooltip(new Tooltip("Write this concept into the knowledge base, not yet published, and open it in this journal"));
                create.setOnAction(e -> create(document, concept, create, notice));
                row.getChildren().add(create);
            } else {
                Tooltip.install(badge, new Tooltip("The document names this concept by an identifier, not by a name of its own: "
                        + "the knowledge base it comes from has it, and this one does not"));
            }
            return row;
        });
        group(section, "Candidates", candidates, candidate -> {
            Label words = new Label(candidate.name());
            words.getStyleClass().add("partner-concepts-candidate");
            words.setWrapText(true);
            words.setMinHeight(Region.USE_PREF_SIZE);
            VBox stands = new VBox(2, words);
            if (!candidate.value().isBlank()) {
                Label standing = new Label(candidate.value().substring(0, 1).toUpperCase() + candidate.value().substring(1));
                standing.getStyleClass().add("group-count");
                standing.setWrapText(true);
                standing.setMinHeight(Region.USE_PREF_SIZE);
                stands.getChildren().add(standing);
            }
            HBox.setHgrow(stands, Priority.ALWAYS);
            HBox row = row(stands, candidate, document);
            if (inKnowledgeBase(candidate)) {
                long nid = PrimitiveData.nid(candidate.publicId());
                Tooltip.install(stands, new Tooltip("A candidate: words a statement uses where it needs a concept. "
                        + "The knowledge base has a concept of exactly this name, which may be the one meant"));
                Button open = new Button("Open");
                open.getStyleClass().add("partner-concepts-create");
                open.setMinWidth(Region.USE_PREF_SIZE);
                open.setTooltip(new Tooltip("Open the concept the knowledge base has under exactly this name, in this journal"));
                open.setOnAction(e -> open(nid));
                row.getChildren().add(open);
            } else {
                Tooltip.install(stands, new Tooltip("A candidate: words a statement uses where it needs a concept. "
                        + "No concept is chosen for it yet, and the knowledge base has none of exactly this name"));
            }
            return row;
        });
        group(section, "Concepts in the knowledge base", had, concept -> {
            long nid = PrimitiveData.nid(concept.publicId());
            KonceptBadge badge = new KonceptBadge(nid, journal.viewProperties());
            badge.setDefinitionPopoutVisible(false);              // the row opens its concept: the chip's menu has Peek and Open
            HBox row = row(badge, concept, document);
            Tooltip.install(badge, new Tooltip("Double-click to open in this journal"));
            row.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                    open(nid);
                    e.consume();
                }
            });
            return row;
        });
        group(section, "Statements", statements, statement -> {
            Label sentence = new Label(statement.name());
            sentence.getStyleClass().add("partner-concepts-sentence");
            sentence.setWrapText(true);
            sentence.setMinHeight(Region.USE_PREF_SIZE);
            VBox stated = new VBox(2);
            stated.getStyleClass().add("partner-concepts-statement");
            if (!statement.value().isBlank()) {
                Label value = new Label(statement.value());
                value.getStyleClass().add("partner-concepts-value");
                value.setWrapText(true);
                value.setMinHeight(Region.USE_PREF_SIZE);
                stated.getChildren().add(value);
            }
            stated.getChildren().add(sentence);
            HBox.setHgrow(stated, Priority.ALWAYS);
            HBox row = row(stated, statement, document);
            if (inKnowledgeBase(statement)) {
                long nid = PrimitiveData.nid(statement.publicId());
                Tooltip.install(stated, new Tooltip("A statement: something the document states with a value. "
                        + "The knowledge base has the complex concept that names it"));
                Button open = new Button("Open");
                open.getStyleClass().add("partner-concepts-create");
                open.setMinWidth(Region.USE_PREF_SIZE);
                open.setTooltip(new Tooltip("Open the complex concept that names this statement, in this journal"));
                open.setOnAction(e -> open(nid));
                row.getChildren().add(open);
            } else {
                Tooltip.install(stated, new Tooltip("A statement: something the document states with a value. "
                        + "No complex concept names it in the knowledge base yet"));
                if (document.body().canCreate(statement)) {
                    Button create = new Button("Create");
                    create.getStyleClass().add("partner-concepts-create");
                    create.setMinWidth(Region.USE_PREF_SIZE);
                    create.setTooltip(new Tooltip("Write the complex concept that names this statement into the knowledge base, "
                            + "not yet published and with no specification yet, and open it in this journal"));
                    create.setOnAction(e -> create(document, statement, create, notice));
                    row.getChildren().add(create);
                }
            }
            return row;
        });
        return section;
    }

    /** A group of what a document names under what the group has in common, when there is any. */
    private static void group(VBox section, String title, List<KlNamedConcept> named, java.util.function.Function<KlNamedConcept, Node> row) {
        if (named.isEmpty()) {
            return;
        }
        Label heading = new Label(title + " (" + named.size() + ")");
        heading.getStyleClass().add("partner-concepts-group");
        section.getChildren().add(heading);
        for (KlNamedConcept one : named) {
            section.getChildren().add(row.apply(one));
        }
    }

    /**
     * A row: what is named, how many times when it is more than once, and Show, which shows where the
     * document names it. The row's own controls follow, when it has any.
     */
    private HBox row(Node what, KlNamedConcept named, JournalController document) {
        HBox row = new HBox(8, what);
        row.getStyleClass().add("partner-concepts-row");
        if (!(what instanceof VBox)) {
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            row.getChildren().add(spacer);
        }
        if (named.mentions() > 1) {
            Label mentions = new Label("\u00d7" + named.mentions());
            mentions.getStyleClass().add("group-count");
            mentions.setMinWidth(Region.USE_PREF_SIZE);
            mentions.setTooltip(new Tooltip("The document names it " + named.mentions() + " times"));
            row.getChildren().add(mentions);
        }
        Button show = new Button("Show");
        show.getStyleClass().add("partner-concepts-create");
        show.setMinWidth(Region.USE_PREF_SIZE);
        show.setTooltip(new Tooltip("Show in document: where the document names it. Press again for the next place"));
        show.setOnAction(e -> {
            document.windowToFront();
            document.body().show(named);
        });
        row.getChildren().add(show);
        return row;
    }

    /**
     * Has a document write a concept it names into the knowledge base, then draws the list again, where
     * the concept now stands among those the knowledge base has, and opens it in this journal: it is
     * written saying only that it is a concept, and the person says what it is. A concept that is not
     * written leaves the reason above the rows.
     */
    private void create(JournalController document, KlNamedConcept concept, Button create, Label notice) {
        create.setDisable(true);
        document.body().create(concept).whenComplete((sentence, failure) -> javafx.application.Platform.runLater(() -> {
            if (failure != null) {
                Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
                notice.setText("\u201c" + concept.name() + "\u201d was not created: " + cause.getMessage());
                notice.setVisible(true);
                notice.setManaged(true);
                create.setDisable(false);
                return;
            }
            refresh();
            if (inKnowledgeBase(concept)) {
                open(PrimitiveData.nid(concept.publicId()));
            }
        }));
    }

    /** Opens a component's window in this journal, or shows the one it already has open on it. */
    private void open(long nid) {
        Entity<?> entity = EntityHandle.get(nid).orNull();
        if (entity != null) {
            journal.showOrOpen(entity);
            journal.windowToFront();
        }
    }
}
