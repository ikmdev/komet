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
package dev.ikm.komet.framework;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.sparrowwallet.toucan.LifeHash;
import com.sparrowwallet.toucan.LifeHashVersion;
import dev.ikm.tinkar.common.id.PublicId;
import dev.ikm.tinkar.common.id.PublicIds;
import javafx.application.Platform;
import javafx.scene.Group;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class Identicon {

    /** How far a muted identicon is faded, so a list of them stays quieter than the journal's windows. */
    private static final double MUTED_OPACITY = 0.5;
    private static final double MUTED_SATURATION = -0.7;

    /**
     * The LifeHash variant every identicon is rendered with. {@code DETAILED} runs a 32×32 cell
     * grid mirrored to a 64×64 image (vs. 32×32 for {@code VERSION2}), so the identicon keeps
     * distinct detail when the cache upscales it to 128×128. It is about 7× costlier per image
     * (≈25 ms vs ≈3.5 ms), paid on {@link #generationExecutor}, never on the FX thread.
     */
    private static final LifeHashVersion LIFE_HASH_VERSION = LifeHashVersion.DETAILED;

    /**
     * Generator pool: a few low-priority daemon threads, never most of the machine. A burst of cold
     * misses (a pattern list showing, a fast scroll through unseen concepts) used to fan out over
     * cores-minus-one normal-priority threads, which on a hyperthreaded box left the FX and render
     * threads sharing physical cores with busy generators: a six-second identicon burst read as a
     * stalled UI. Identicons are decoration, so the pool takes a quarter of the cores (2-4) and
     * drains a burst more slowly while the UI stays responsive, and {@link Thread#MIN_PRIORITY}
     * lets the FX thread win any core the two contend for.
     */
    private static final int GENERATOR_THREADS =
            Math.clamp(Runtime.getRuntime().availableProcessors() / 4, 2, 4);

    private static final ExecutorService generationExecutor = Executors.newFixedThreadPool(
            GENERATOR_THREADS,
            r -> {
                Thread t = new Thread(r);
                t.setDaemon(true);
                t.setPriority(Thread.MIN_PRIORITY);
                t.setName("Identicon-Generator");
                return t;
            }
    );

    /** Completed fills awaiting the FX thread, delivered a batch at a time by {@link #deliverOnFxThread}. */
    private static final ConcurrentLinkedQueue<Runnable> PENDING_FILLS = new ConcurrentLinkedQueue<>();

    /** Whether a drain of {@link #PENDING_FILLS} is already queued on the FX thread. */
    private static final AtomicBoolean DRAIN_SCHEDULED = new AtomicBoolean();

    /**
     * Maximum number of cached identicons. Default 2,048 entries
     * (≈128 MB at 128×128 ARGB per image). Override via system property
     * {@code ike.identicon.cache.size} for memory-constrained deployments.
     * Caffeine evicts least-recently-used entries when the cache is full;
     * misses cost a single async generation, same as the pre-cache behavior,
     * so being conservative on size has bounded downside.
     */
    private static final int CACHE_MAX_SIZE =
            Integer.getInteger("ike.identicon.cache.size", 2_048);

    /**
     * LRU cache of generated identicon images keyed by source {@link PublicId}.
     * The {@link WritableImage} stored here is the same instance returned to
     * every caller for that publicId. The first lookup for an unseen publicId
     * gets a fresh transparent placeholder which is filled asynchronously by
     * {@link #generationExecutor}; once filled, the image stays in the cache,
     * and every subsequent lookup returns it synchronously — no flicker, no
     * regeneration, no executor work.
     *
     * <p>Cell-reuse-driven scroll churn (search panels, list views, navigation
     * trees) was the original motivation: every cell rebind hits the cache,
     * so an identicon that was once on screen and scrolled back to comes back
     * instantly without a transparent flash.
     */
    /**
     * The publicIds whose cached image has finished filling — so a caller that needs pixels
     * <em>now</em> ({@link #generateIdenticonSync}, for a drag image) can reuse the shared filled
     * image instead of regenerating, and generate synchronously only on a genuine cold miss.
     * Declared before {@link #IMAGE_CACHE} so the cache's removal listener may reference it.
     */
    private static final Set<List<UUID>> FILLED = ConcurrentHashMap.newKeySet();

    /**
     * Keyed by a public id's UUIDs, sorted: a public id is never a hash key (its {@code hashCode} is
     * deliberately inconsistent with its any-shared-UUID {@code equals}), and the sorted list is the
     * same for the same UUIDs whatever order a public id lists them in.
     */
    private static final Cache<List<UUID>, Image> IMAGE_CACHE = Caffeine.newBuilder()
            .maximumSize(CACHE_MAX_SIZE)
            // When an image is evicted, drop its "filled" flag too, so FILLED never outlives the
            // cached image (else a later sync lookup would trust FILLED and return an evicted-and-
            // re-created blank placeholder) and never grows unbounded past the cache.
            .removalListener((List<UUID> key, Image image, com.github.benmanes.caffeine.cache.RemovalCause cause) -> {
                if (key != null) {
                    FILLED.remove(key);
                }
            })
            .build();

    /*
    https://github.com/bryc/code/wiki/Identicons

    https://barro.github.io/2018/02/avatars-identicons-and-hash-visualization/

    https://www.puls200.de/?p=316

    https://web.archive.org/web/20200430104323/http://scott.sherrillmix.com:80/blog/blogger/wp_identicon/

    https://blog.codinghorror.com/identicons-for-net/

    http://web.archive.org/web/20070208033427/http://www.docuverse.com/blog/donpark/2004/05/03/secure-ui-9-block-phishmarks

    http://www.levitated.net/daily/lev9block.html

    https://github-wiki-see.page/m/bryc/code/wiki/Identicons

    https://github.com/davidhampgonsalves/Contact-Identicons

     */

    /**
     * Shows an identicon muted (faded and desaturated) or in full colour. The side panels mute the
     * identicons of their resting rows, and bring the hovered and the selected row's to life.
     *
     * @param identicon the view showing the identicon
     * @param muted     whether the identicon is muted
     */
    public static void setMuted(ImageView identicon, boolean muted) {
        identicon.setOpacity(muted ? MUTED_OPACITY : 1);
        identicon.setEffect(muted ? new ColorAdjust(0, MUTED_SATURATION, 0, 0) : null);
    }

    public static ImageView generateIdenticon(PublicId publicId, int image_width, int image_height) {

        Image identicon = generateIdenticonImage(publicId);

        ImageView finalImageView = new ImageView(identicon);
        finalImageView.setFitWidth(image_width);
        finalImageView.setFitHeight(image_height);

        return finalImageView;
    }

    /**
     * An identicon whose pixels are present <em>immediately</em> — for a caller that snapshots the
     * node at once (a drag glyph, whose image the OS captures at drag-start and will not let update
     * mid-drag), where {@link #generateIdenticon}'s first-lookup async placeholder would snapshot
     * blank. It stays on the async cache in the common case: when the concept's image has already
     * filled (rendered anywhere, or a prior drag), the shared cached instance is reused with no work;
     * only a genuine cold miss generates on the calling thread — once per concept, then cached for
     * every caller. Never use it for a list of many identicons.
     *
     * @param publicId     the concept id
     * @param image_width  the fit width (px)
     * @param image_height the fit height (px)
     * @return an image view whose identicon pixels are already present
     */
    public static ImageView generateIdenticonSync(PublicId publicId, int image_width, int image_height) {
        ImageView view = new ImageView(identiconImageNow(publicId));
        view.setFitWidth(image_width);
        view.setFitHeight(image_height);
        return view;
    }

    /**
     * The filled identicon image for {@code publicId}, ready now: the shared cached image when it has
     * finished filling, else generated synchronously and cached (so it is produced at most once per
     * concept across the app, and every later async or sync lookup returns it filled).
     */
    private static Image identiconImageNow(PublicId publicId) {
        List<UUID> key = key(publicId);
        if (FILLED.contains(key)) {
            Image cached = IMAGE_CACHE.getIfPresent(key);
            if (cached != null) {
                return cached;
            }
        }
        Image image = generateIdenticonImageLifeHash(key, LIFE_HASH_VERSION);
        IMAGE_CACHE.put(key, image);
        FILLED.add(key);
        return image;
    }

    /** A public id's UUIDs, sorted: the same for the same UUIDs, in whatever order they were listed. */
    private static List<UUID> key(PublicId publicId) {
        UUID[] uuids = publicId.asUuidArray();
        Arrays.sort(uuids);
        return List.of(uuids);
    }

    /**
     * Get the identicon image for a {@link PublicId}, returning a cached
     * instance if available. First lookup for an unseen publicId returns a
     * transparent placeholder that fills asynchronously via
     * {@link #generationExecutor}; subsequent lookups for the same publicId
     * return the same instance synchronously.
     *
     * <p>The cache is bounded to {@link #CACHE_MAX_SIZE} entries (LRU
     * eviction). The cost of a cache miss is one async generation — the same
     * cost every call paid before this cache existed.
     *
     * <p>Concurrency: Caffeine's {@code get(key, mappingFunction)} runs the
     * mapping function at most once per absent key, so concurrent callers for
     * the same publicId share one {@link WritableImage} and one async
     * generation.
     *
     * @param publicId the source identifier
     * @return the cached identicon image (may still be filling the first time
     *         it's requested for a given {@code publicId})
     */
    public static Image generateIdenticonImage(PublicId publicId) {
        return IMAGE_CACHE.get(key(publicId), Identicon::createAndFillAsync);
    }

    /**
     * Caffeine mapping function: build a transparent 128×128 placeholder, kick
     * off the async LifeHash generation that fills it later, and return the
     * placeholder. The cache stores the placeholder; once the async fill
     * completes via {@link #deliverOnFxThread}, the same instance is now the
     * fully-rendered identicon and any {@link ImageView} bound to it repaints
     * automatically (JavaFX observes pixel-buffer changes on
     * {@link WritableImage}).
     */
    private static Image createAndFillAsync(List<UUID> publicId) {
        // This runs on a cache miss (unseen or evicted): the new placeholder is transparent until the
        // async fill completes, so clear any stale "filled" flag now (the removalListener is async, so
        // an evict-then-re-request could otherwise still see FILLED true against this blank placeholder).
        FILLED.remove(publicId);
        int size = 128;
        WritableImage progressiveImage = new WritableImage(size, size);
        CompletableFuture.runAsync(() -> {
            Image result = generateIdenticonImageLifeHash(publicId, LIFE_HASH_VERSION);
            int w = (int) result.getWidth();
            int h = (int) result.getHeight();
            int[] scaledPixels = new int[size * size];
            PixelReader reader = result.getPixelReader();
            // Nearest-neighbor scaling to the cache's 128×128 target.
            for (int y = 0; y < size; y++) {
                int sourceY = Math.min(y * h / size, h - 1);
                for (int x = 0; x < size; x++) {
                    int sourceX = Math.min(x * w / size, w - 1);
                    scaledPixels[y * size + x] = reader.getArgb(sourceX, sourceY);
                }
            }
            deliverOnFxThread(() -> {
                progressiveImage.getPixelWriter().setPixels(
                        0, 0, size, size,
                        PixelFormat.getIntArgbInstance(),
                        scaledPixels, 0, size);
                FILLED.add(publicId);
            });
        }, generationExecutor);
        return progressiveImage;
    }

    /**
     * Hands a completed fill to the FX thread, coalesced with every other fill that completes before
     * the FX thread gets to it. One {@code runLater} per image meant a burst of thousands of tiny
     * tasks interleaved with layout and input, each a queue round trip and a repaint request; one
     * drain per batch gives the FX thread long uninterrupted stretches and a single repaint pulse
     * for the whole batch.
     */
    private static void deliverOnFxThread(Runnable fill) {
        PENDING_FILLS.add(fill);
        if (DRAIN_SCHEDULED.compareAndSet(false, true)) {
            Platform.runLater(Identicon::drainFills);
        }
    }

    private static void drainFills() {
        // Clear the flag before draining, so a fill that lands mid-drain schedules the next one
        // rather than waiting in the queue until some later fill happens to come along.
        DRAIN_SCHEDULED.set(false);
        Runnable fill;
        while ((fill = PENDING_FILLS.poll()) != null) {
            fill.run();
        }
    }

    /**
     * Generates an identicon based on a publicID using the Lifehash algorithm.
     * The Lifehash algorithm has different modes of operation which you can choose from by passing a different LifeHashVersion instanece.
     *
     * @param sortedUuids a public id's UUIDs, sorted, the basis for generating the identicon. Different
     *                    public ids generate different identicons; the same UUIDs, the same one.
     * @param lifeHashVersion the LifehashVersion to use. Different versions will produce different images.
     * @return the generated Identicon image.
     */
    private static Image generateIdenticonImageLifeHash(List<UUID> sortedUuids, LifeHashVersion lifeHashVersion) {
        // Drawn from the sorted UUIDs, so a component looks the same however its public id lists them.
        // A public id's own idString, of its UUIDs sorted: unchanged for a single UUID.
        LifeHash.Image lifeHashImage = LifeHash.makeFromUTF8(
                PublicIds.of(sortedUuids.toArray(new UUID[0])).idString(), lifeHashVersion, 1, false);

        WritableImage writableImage = new WritableImage(lifeHashImage.width(), lifeHashImage.height());
        PixelWriter pixelWriter = writableImage.getPixelWriter();
        for (int y = 0; y < lifeHashImage.height(); y++) {
            for (int x = 0; x < lifeHashImage.width(); x++) {
                int offset = (y * lifeHashImage.width() + x) * (lifeHashImage.hasAlpha() ? 4 : 3);
                int r = lifeHashImage.colors().get(offset) & 0xFF;
                int g = lifeHashImage.colors().get(offset + 1) & 0xFF;
                int b = lifeHashImage.colors().get(offset + 2) & 0xFF;
                if(lifeHashImage.hasAlpha()) {
                    double a = (lifeHashImage.colors().get(offset + 3) & 0xFF) / 255.0;
                    pixelWriter.setColor(x, y, Color.rgb(r, g, b, a));
                } else {
                    pixelWriter.setColor(x, y, Color.rgb(r, g, b));
                }
            }
        }
        return writableImage;
    }
}
