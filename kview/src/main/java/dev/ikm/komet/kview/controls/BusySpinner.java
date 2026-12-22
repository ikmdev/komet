package dev.ikm.komet.kview.controls;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.scene.layout.Region;
import javafx.util.Duration;

/**
 * A small ring, open on one quarter, that turns to say that work is under way: reading, counting,
 * filtering. It goes beside the words that say what the work is, as the graphic of their label
 * or in a row with them.
 * <p>
 * It turns only while it is visible and in a scene, so one that is put away costs nothing. Whoever
 * owns it shows and hides it. As the graphic of a label, set it and take it away rather than hide
 * it: a label does not follow its graphic's managed flag once it is laid out.
 */
public class BusySpinner extends Region {

    /** How long the ring takes to turn once, as the concept navigator's loading ring does. */
    private static final Duration TURN_DURATION = Duration.millis(900);

    private final RotateTransition spin = new RotateTransition(TURN_DURATION, this);

    /*=*************************************************************************
     *                                                                         *
     * Constructors                                                            *
     *                                                                         *
     ************************************************************************=*/

    public BusySpinner() {
        getStyleClass().add("busy-spinner");
        getStylesheets().add(BusySpinner.class.getResource("busy-spinner.css").toExternalForm());
        spin.setByAngle(360);
        spin.setCycleCount(Animation.INDEFINITE);
        spin.setInterpolator(Interpolator.LINEAR);
        visibleProperty().subscribe(this::updateSpin);
        sceneProperty().subscribe(this::updateSpin);
        updateSpin();
    }

    /*=*************************************************************************
     *                                                                         *
     * Private Implementation                                                  *
     *                                                                         *
     ************************************************************************=*/

    private void updateSpin() {
        if (isVisible() && getScene() != null) {
            spin.play();
        } else {
            spin.stop();
        }
    }
}
