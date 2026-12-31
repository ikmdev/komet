package dev.ikm.komet.kview.mvvm.view.genpurpose.control.standard;

import dev.ikm.komet.kview.controls.UnsentChanges;
import dev.ikm.komet.framework.observable.ObservableComposer;
import dev.ikm.komet.framework.observable.ObservableField;
import dev.ikm.komet.framework.observable.ObservableSemanticSnapshot;
import dev.ikm.komet.framework.observable.ObservableSemanticVersion;
import dev.ikm.komet.framework.view.ViewProperties;
import dev.ikm.komet.kview.controls.KLReadOnlyBaseControl;
import dev.ikm.komet.kview.fxutils.FXUtils;
import dev.ikm.komet.kview.klfields.KlFieldHelper;
import dev.ikm.komet.kview.mvvm.view.genpurpose.control.AbstractPatternSemanticsPresenter;
import dev.ikm.komet.layout.InlineEditSaver;
import dev.ikm.komet.layout.PatternSemanticsPresenter;
import dev.ikm.komet.layout.editor.model.EditorFieldModel;
import dev.ikm.komet.layout.editor.model.EditorPatternModel;
import dev.ikm.komet.layout.editor.property.StandardPatternProperties;
import dev.ikm.tinkar.coordinate.stamp.calculator.Latest;
import dev.ikm.tinkar.entity.Field;
import dev.ikm.tinkar.entity.FieldRecord;
import dev.ikm.tinkar.entity.SemanticEntity;
import dev.ikm.tinkar.entity.SemanticEntityVersion;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import org.eclipse.collections.api.list.ImmutableList;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

public class PatternSemanticsStandardPresenter extends AbstractPatternSemanticsPresenter implements PatternSemanticsPresenter {

    /**
     * Shown in place of a semantic's fields when the view holds no version of it — the wording the
     * classic concept window uses for the same situation.
     */
    private static final String NO_VERSION_FOR_VIEW_TEXT = "No version for view";

    /**
     * Given a SemanticEntity what's its associated Semantic Control.
     */
    private final Map<SemanticEntity<SemanticEntityVersion>, SemanticStandardControl> semanticEntityToSemanticView = new HashMap<>();

    private final PatternSemanticsStandardControl patternSemanticsControl;

    private final ObservableComposer composer;
    private final ViewProperties viewProperties;
    private final UUID journalTopic;
    private final EditorPatternModel editorPatternModel;

    /**
     * The pattern's factory-specific properties. A presenter is only ever created by the factory the
     * pattern holds, and the model keeps this set in lockstep with that factory, so for this
     * presenter it is always the Standard factory's set.
     */
    private final StandardPatternProperties factoryProperties;

    /** Saves inline edits uncommitted until the window publishes; null to commit them as applied (see {@link #setInlineEditSaver}). */
    private InlineEditSaver inlineEditSaver;

    public PatternSemanticsStandardPresenter(EditorPatternModel editorPatternModel, ViewProperties viewProperties, ObservableComposer composer, UUID journalTopic) {
        this.composer = composer;
        this.viewProperties = viewProperties;
        this.journalTopic = journalTopic;
        this.editorPatternModel = editorPatternModel;
        this.factoryProperties = (StandardPatternProperties) editorPatternModel.getFactoryProperties();

        patternSemanticsControl = PatternSemanticsStandardControl.create();
        patternSemanticsControl.separatorVisibleProperty().bind(factoryProperties.separatorVisibleProperty());
    }

    @Override
    public void addNewSemantic(SemanticEntity<SemanticEntityVersion> semanticEntity) {
        SemanticStandardControl semanticViewControl = createSemanticControl(editorPatternModel, semanticEntity);

        patternSemanticsControl.getSemantics().add(semanticViewControl);
        semanticEntityToSemanticView.put(semanticEntity, semanticViewControl);
    }

    @Override
    public void clearSemantics() {
        patternSemanticsControl.getSemantics().clear();
    }

    @Override
    public void setPreviewingSemantic(SemanticEntity<SemanticEntityVersion> semanticEntity) {
        SemanticStandardControl semanticStandardControl = semanticEntityToSemanticView.get(semanticEntity);
        patternSemanticsControl.setPreviewingSemantic(semanticStandardControl);
    }

    @Override
    public void setEditingSemantic(SemanticEntity<SemanticEntityVersion> semanticEntity) {
        SemanticStandardControl semanticStandardControl = semanticEntityToSemanticView.get(semanticEntity);
        patternSemanticsControl.setEditingSemantic(semanticStandardControl);
    }

    @Override
    public Node getView() {
        return patternSemanticsControl;
    }

    private SemanticStandardControl createSemanticControl(EditorPatternModel editorPatternModel, SemanticEntity<SemanticEntityVersion> semanticEntity) {
        SemanticStandardControl semanticViewControl = new SemanticStandardControl();

        semanticEntityToSemanticView.put(semanticEntity, semanticViewControl);

        // Read fields directly from the observable semantic without creating an editable version.
        // Creating an editable version via composeSemantic()/getEditableVersion() would track this
        // semantic in the shared composer's transaction, causing a spurious new version to be
        // written for every displayed semantic when any single semantic is committed.
        ObservableSemanticSnapshot snapshot = snapshotForView(semanticEntity, viewProperties.calculator());
        Latest<ObservableSemanticVersion> latestVersion = snapshot.getLatestVersion();

        latestVersion.ifPresentOrElse(version -> {
            // The values a version not published yet changed from the last published version are
            // washed amber (the section header's NOT PUBLISHED chip names the change itself). A
            // semantic with no published version is new altogether, so every value washes.
            // One that did not reach the IKE Service is not published either, where the window has a
            // Publish button to send it again with.
            Predicate<ObservableSemanticVersion> unsent = each -> inlineEditSaver != null && UnsentChanges.isUnsent(each.stampNid());
            boolean unpublished = version.uncommitted() || unsent.test(version);
            ImmutableList<Object> publishedValues = unpublished
                    ? snapshot.getHistoricVersions().stream().filter(unsent.negate()).findFirst()
                            .map(ObservableSemanticVersion::fieldValues).orElse(null)
                    : null;
            for (ObservableField<?> observableField : version.fields()) {
                for (EditorFieldModel editorFieldModel : editorPatternModel.getVisibleFields()) {
                    if (observableField.indexInPattern() == editorFieldModel.getIndex()) {
                        KLReadOnlyBaseControl fieldControl = addFieldView(observableField, editorFieldModel, semanticViewControl);
                        boolean valueChanged = unpublished && (publishedValues == null
                                || !Objects.equals(observableField.value(), publishedValues.get(observableField.indexInPattern())));
                        fieldControl.setUnpublished(valueChanged);
                    }
                }
            }
        }, () -> semanticViewControl.setPlaceholderText(NO_VERSION_FOR_VIEW_TEXT));

        // The column count is a Standard-factory property; bind it from the pattern's factory property set.
        semanticViewControl.numberColumnsProperty().bind(factoryProperties.numberColumnsProperty());

        return semanticViewControl;
    }

    @Override
    public void revealSemantic(SemanticEntity<SemanticEntityVersion> semanticEntity) {
        patternSemanticsControl.revealSemantic(semanticEntityToSemanticView.get(semanticEntity));
    }

    @Override
    public boolean isSemanticOnScreen(SemanticEntity<SemanticEntityVersion> semanticEntity) {
        SemanticStandardControl semanticView = semanticEntityToSemanticView.get(semanticEntity);
        return semanticView != null && FXUtils.isOnScreen(semanticView);
    }

    @Override
    public void setReferencedBy(SemanticEntity<SemanticEntityVersion> semanticEntity, ReferencingSection referencedBy) {
        SemanticStandardControl semanticView = semanticEntityToSemanticView.get(semanticEntity);
        if (semanticView != null) {
            semanticView.setReferencedBy(referencedBy);
        }
    }

    @Override
    public void setInlineEditSaver(InlineEditSaver inlineEditSaver) {
        this.inlineEditSaver = inlineEditSaver;
    }

    private KLReadOnlyBaseControl addFieldView(ObservableField<?> observableField, EditorFieldModel fieldModel, SemanticStandardControl semanticViewControl) {
        Field<?> field = observableField.field();

        // Generate node using the underlying ObservableField (read-only view)
        // This was throwing a cast exception, expecting KLReadOnlyBaseControl.
        Node baseControl = KlFieldHelper.createReadOnlyKlField(
                (FieldRecord<?>) field,
                observableField, // Use underlying ObservableField for display
                viewProperties,
                null,
                journalTopic,
                inlineEditSaver
        );

        fieldModel.rowIndexProperty().subscribe(newRowIndex -> {
            GridPane.setRowIndex(baseControl, newRowIndex.intValue());
        });

        fieldModel.columnIndexProperty().subscribe(newColumnIndex -> {
            GridPane.setColumnIndex(baseControl, newColumnIndex.intValue());
        });

        fieldModel.columnSpanProperty().subscribe(newColumnSpan -> {
            GridPane.setColumnSpan(baseControl, newColumnSpan.intValue());
        });

        KLReadOnlyBaseControl fieldControl = (KLReadOnlyBaseControl) baseControl;
        fieldControl.titleVisibleProperty().bind(fieldModel.titleVisibleProperty());

        semanticViewControl.getFields().add(fieldControl);
        return fieldControl;
    }
}