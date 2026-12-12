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
package dev.ikm.komet.framework.settings;

import dev.ikm.komet.preferences.KometPreferences;
import dev.ikm.komet.preferences.PreferencesService;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.prefs.BackingStoreException;

/**
 * Application-wide user settings: the values edited in the Settings dialog.
 *
 * <p>These apply to every Komet window and to every database, for the current OS user, so they
 * are stored in {@link PreferencesService#userPreferences()} — the per-user tier backed by the JDK
 * preferences store — rather than in the per-database configuration preferences. Keys use the
 * reverse-DNS convention already used by other per-user settings in the workspace.
 *
 * <p>Each setting is a JavaFX property so that windows can subscribe and react as they are wired
 * up. The text size takes effect through {@link TextSizeStylesheet} and the glyph settings
 * through {@link KonceptGlyphSettings}, both installed once at start-up; the language setting is
 * persisted by the dialog and wired in separately.
 */
public final class KometSettings {

    private static final Logger LOG = LoggerFactory.getLogger(KometSettings.class);

    private static final String KEY_PREFIX = "dev.ikm.komet.settings.";
    static final String TEXT_SIZE_KEY = KEY_PREFIX + "textSize";
    static final String SHOW_KIND_SIGIL_KEY = KEY_PREFIX + "showKindSigil";
    static final String SHOW_DEFINITION_STATUS_KEY = KEY_PREFIX + "showDefinitionStatus";
    static final String SHOW_MULTIPLE_PARENTS_KEY = KEY_PREFIX + "showMultipleParents";
    static final String SHOW_SIDE_PANEL_IDENTICONS_KEY = KEY_PREFIX + "showSidePanelIdenticons";
    static final String DISPLAY_LANGUAGE_KEY = KEY_PREFIX + "displayLanguage";
    static final String REOPEN_WINDOWS_KEY = KEY_PREFIX + "reopenWindowsAtLaunch";

    /**
     * The side panel identicons setting of a user who has never chosen: off. The Settings dialog's
     * "Reset to default" goes back to this.
     */
    public static final boolean DEFAULT_SHOW_SIDE_PANEL_IDENTICONS = false;

    /** Lazily created so the preferences service is only looked up on first use. */
    private static final class Holder {
        private static final KometSettings INSTANCE = new KometSettings(PreferencesService.userPreferences());
    }

    private final KometPreferences preferences;

    /** The settings for the current OS user. */
    public static KometSettings get() {
        return Holder.INSTANCE;
    }

    /**
     * Settings read from and written to {@code preferences} instead of the user tier. For tests
     * and tools that must not touch the user's real settings.
     */
    public static KometSettings backedBy(KometPreferences preferences) {
        return new KometSettings(preferences);
    }

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    private KometSettings(KometPreferences preferences) {
        this.preferences = preferences;

        textSize.set(readEnum(TEXT_SIZE_KEY, TextSize.DEFAULT));
        showKindSigil.set(preferences.getBoolean(SHOW_KIND_SIGIL_KEY, true));
        showDefinitionStatus.set(preferences.getBoolean(SHOW_DEFINITION_STATUS_KEY, true));
        showMultipleParents.set(preferences.getBoolean(SHOW_MULTIPLE_PARENTS_KEY, true));
        showSidePanelIdenticons.set(
                preferences.getBoolean(SHOW_SIDE_PANEL_IDENTICONS_KEY, DEFAULT_SHOW_SIDE_PANEL_IDENTICONS));
        displayLanguage.set(readEnum(DISPLAY_LANGUAGE_KEY, DisplayLanguage.SYSTEM_DEFAULT));
        reopenWindowsAtLaunch.set(preferences.getBoolean(REOPEN_WINDOWS_KEY, true));

        textSize.subscribe(() -> store(TEXT_SIZE_KEY, textSize.get().name()));
        showKindSigil.subscribe(() -> store(SHOW_KIND_SIGIL_KEY, showKindSigil.get()));
        showDefinitionStatus.subscribe(() -> store(SHOW_DEFINITION_STATUS_KEY, showDefinitionStatus.get()));
        showMultipleParents.subscribe(() -> store(SHOW_MULTIPLE_PARENTS_KEY, showMultipleParents.get()));
        showSidePanelIdenticons.subscribe(
                () -> store(SHOW_SIDE_PANEL_IDENTICONS_KEY, showSidePanelIdenticons.get()));
        displayLanguage.subscribe(() -> store(DISPLAY_LANGUAGE_KEY, displayLanguage.get().name()));
        reopenWindowsAtLaunch.subscribe(() -> store(REOPEN_WINDOWS_KEY, reopenWindowsAtLaunch.get()));
    }

    /*=*************************************************************************
     *                                                                         *
     * Properties                                                              *
     *                                                                         *
     ************************************************************************=*/

    // -- text size
    /**
     * The text-size step applied to every window.
     */
    private final ObjectProperty<TextSize> textSize = new SimpleObjectProperty<>(this, "textSize");
    public final ObjectProperty<TextSize> textSizeProperty() {
        return textSize;
    }
    public final TextSize getTextSize() {
        return textSize.get();
    }
    public final void setTextSize(TextSize value) {
        textSize.set(value);
    }

    // -- show kind sigil
    /**
     * Whether the component-kind sigil (D / S / P / ? letter, stamp pentagon) is drawn beside names.
     */
    private final BooleanProperty showKindSigil = new SimpleBooleanProperty(this, "showKindSigil");
    public final BooleanProperty showKindSigilProperty() {
        return showKindSigil;
    }
    public final boolean isShowKindSigil() {
        return showKindSigil.get();
    }
    public final void setShowKindSigil(boolean value) {
        showKindSigil.set(value);
    }

    // -- show definition status
    /**
     * Whether the definition-status glyph (defined, primitive, root) is drawn beside concept names.
     */
    private final BooleanProperty showDefinitionStatus = new SimpleBooleanProperty(this, "showDefinitionStatus");
    public final BooleanProperty showDefinitionStatusProperty() {
        return showDefinitionStatus;
    }
    public final boolean isShowDefinitionStatus() {
        return showDefinitionStatus.get();
    }
    public final void setShowDefinitionStatus(boolean value) {
        showDefinitionStatus.set(value);
    }

    // -- show multiple parents
    /**
     * Whether the multiple-parents fork is appended to the status glyph. It only ever appears on
     * top of the definition status, so it has no effect while {@link #showDefinitionStatusProperty()}
     * is false.
     */
    private final BooleanProperty showMultipleParents = new SimpleBooleanProperty(this, "showMultipleParents");
    public final BooleanProperty showMultipleParentsProperty() {
        return showMultipleParents;
    }
    public final boolean isShowMultipleParents() {
        return showMultipleParents.get();
    }
    public final void setShowMultipleParents(boolean value) {
        showMultipleParents.set(value);
    }

    // -- show side panel identicons
    /**
     * Whether the rows of lists and panels of components lead with the component's identicon: a
     * journal's left side panel (the pattern navigator, the changes panel) was the first of them,
     * which the property is named for, and the list of a concept set's members is another.
     * Identicons elsewhere, in a journal's windows and in what is dragged out of a list, are not
     * affected. Off until the user turns it on ({@link #DEFAULT_SHOW_SIDE_PANEL_IDENTICONS}).
     */
    private final BooleanProperty showSidePanelIdenticons =
            new SimpleBooleanProperty(this, "showSidePanelIdenticons");
    public final BooleanProperty showSidePanelIdenticonsProperty() {
        return showSidePanelIdenticons;
    }
    public final boolean isShowSidePanelIdenticons() {
        return showSidePanelIdenticons.get();
    }
    public final void setShowSidePanelIdenticons(boolean value) {
        showSidePanelIdenticons.set(value);
    }

    // -- display language
    /**
     * The language of Komet's own user interface.
     */
    private final ObjectProperty<DisplayLanguage> displayLanguage = new SimpleObjectProperty<>(this, "displayLanguage");
    public final ObjectProperty<DisplayLanguage> displayLanguageProperty() {
        return displayLanguage;
    }
    public final DisplayLanguage getDisplayLanguage() {
        return displayLanguage.get();
    }
    public final void setDisplayLanguage(DisplayLanguage value) {
        displayLanguage.set(value);
    }

    // -- reopen windows at launch
    /**
     * Whether opening a knowledge base reopens the journals and KL editor windows that were open
     * when Komet last quit on it, where they were (IKE-Network/ike-issues#1151). On by default;
     * the {@code --no-restore} launch option skips it for one launch.
     */
    private final BooleanProperty reopenWindowsAtLaunch = new SimpleBooleanProperty(this, "reopenWindowsAtLaunch");
    public final BooleanProperty reopenWindowsAtLaunchProperty() {
        return reopenWindowsAtLaunch;
    }
    public final boolean isReopenWindowsAtLaunch() {
        return reopenWindowsAtLaunch.get();
    }
    public final void setReopenWindowsAtLaunch(boolean value) {
        reopenWindowsAtLaunch.set(value);
    }

    /*=*************************************************************************
     *                                                                         *
     * Private implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    /**
     * Reads an enum-valued setting by constant name. The stored value comes from an external store
     * that an older or newer Komet may have written, so a name this build does not know falls back
     * to the default rather than failing.
     */
    private <E extends Enum<E>> E readEnum(String key, E defaultValue) {
        String stored = preferences.get(key, defaultValue.name());
        return Arrays.stream(defaultValue.getDeclaringClass().getEnumConstants())
                .filter(constant -> constant.name().equals(stored))
                .findFirst()
                .orElse(defaultValue);
    }

    private void store(String key, String value) {
        preferences.put(key, value);
        flush();
    }

    private void store(String key, boolean value) {
        preferences.putBoolean(key, value);
        flush();
    }

    /** Pushes the change to the OS-level store now, so it survives an abrupt exit. */
    private void flush() {
        try {
            preferences.flush();
        } catch (BackingStoreException e) {
            LOG.warn("Unable to flush user settings to the preferences store", e);
        }
    }
}
