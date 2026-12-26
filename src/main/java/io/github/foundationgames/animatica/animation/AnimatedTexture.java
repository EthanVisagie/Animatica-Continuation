package io.github.foundationgames.animatica.animation;

import com.google.common.collect.ImmutableList;
import io.github.foundationgames.animatica.Animatica;
import io.github.foundationgames.animatica.util.TextureUtil;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AnimatedTexture extends NativeImageBackedTexture {
    public final Animation[] anims;
    private final NativeImage original;
    private int frame = 0;

    public static Optional<AnimatedTexture> tryCreate(ResourceManager resources, Identifier targetTexId, List<AnimationMeta> anims) {
        try (var targetTexResource = resources.getResourceOrThrow(targetTexId).getInputStream()) {
            var texture = new AnimatedTexture(resources, anims, NativeImage.read(targetTexResource));
            if (texture.anims.length > 0) {
                return Optional.of(texture);
            }
            texture.close();
        } catch (IOException e) { Animatica.LOG.error(e); }

        return Optional.empty();
    }

    public AnimatedTexture(ResourceManager resources, List<AnimationMeta> metas, NativeImage image) throws IOException {
        super(() -> "animatica animated texture", new NativeImage(image.getFormat(), image.getWidth(), image.getHeight(), true));

        this.original = image;
        var valid = new ArrayList<Animation>();
        for (var meta : metas) {
            // A higher priority pack can replace the target without replacing its animations.
            if (meta.width() <= 0 || meta.height() <= 0 || meta.targetX() < 0 || meta.targetY() < 0
                    || meta.targetX() > image.getWidth() - meta.width()
                    || meta.targetY() > image.getHeight() - meta.height()) {
                Animatica.LOG.warn("Skipping animation {} -> {}: region ({}, {}) {}x{} outside {}x{} target",
                        meta.source(), meta.target(), meta.targetX(), meta.targetY(), meta.width(), meta.height(),
                        image.getWidth(), image.getHeight());
                continue;
            }
            try {
                valid.add(new Animation(meta, resources));
            } catch (IOException e) {
                Animatica.LOG.warn("Skipping animation {} -> {}: {}", meta.source(), meta.target(), e.getMessage());
            }
        }
        this.anims = valid.toArray(Animation[]::new);
        if (this.anims.length == 0) {
            return;
        }

        updateAndDraw(this.getImage(), true);
        this.upload();
    }

    public boolean canLoop() {
        for (var anim : anims) {
            if (!anim.isOnFrameZero()) {
                return false;
            }
        }
        // All animations for this texture are at zero again, so the frame counter can be reset
        return true;
    }

    public boolean updateAndDraw(NativeImage image, boolean force) {
        boolean changed = false;

        if (canLoop()) {
            if (frame > 0) {
                frame = 0;
            }
        } else if (frame <= 0) {
            changed = true;
        }

        for (var anim : anims) {
            if (anim.isChanged()) {
                changed = true;
                break;
            }
        }

        if (changed || force) {
            image.copyFrom(this.original);

            Phase phase;
            for (var anim : anims) {
                phase = anim.getCurrentPhase();
                if (phase instanceof InterpolatedPhase iPhase) {
                    TextureUtil.blendCopy(anim.sourceTexture, 0, iPhase.prevV, 0, iPhase.v, anim.width, anim.height, image, anim.targetX, anim.targetY, iPhase.blend.getBlend(anim.getPhaseFrame()));
                } else {
                    TextureUtil.copy(anim.sourceTexture, 0, phase.v, anim.width, anim.height, image, anim.targetX, anim.targetY);
                }
            }
        }

        for (var anim : anims) {
            anim.advance();
        }
        frame++;

        return changed;
    }

    public void tick() {
        if (this.updateAndDraw(this.getImage(), false)) {
            this.upload();
        }
    }

    @Override
    public void close() {
        for (var anim : anims) {
            anim.close();
        }

        this.original.close();
        super.close();
    }

    // Represents an active animation from an animation meta file; progresses through phases while being drawn
    public static class Animation implements AutoCloseable {
        private final List<Phase> phases;
        public final NativeImage sourceTexture;
        public final int targetX;
        public final int targetY;
        public final int width;
        public final int height;
        private final int duration;

        private int frame = 0;
        private Phase currentPhase = null;
        private int phaseFrame = 0;
        private boolean changed = true;

        // Assembles all animation phases for one texture animation being baked
        public Animation(AnimationMeta meta, ResourceManager resources) throws IOException {
            this.targetX = meta.targetX();
            this.targetY = meta.targetY();
            this.width = meta.width();
            this.height = meta.height();

            try (var source = resources.getResourceOrThrow(meta.source()).getInputStream()) {
                this.sourceTexture = NativeImage.read(source);
            }

            if (width > sourceTexture.getWidth() || height > sourceTexture.getHeight()) {
                String dimensions = sourceTexture.getWidth() + "x" + sourceTexture.getHeight();
                sourceTexture.close();
                throw new IOException("Frame " + width + "x" + height + " exceeds source " + dimensions);
            }

            var phases = ImmutableList.<Phase>builder();
            int duration = 0;

            final int textureFrameCount = sourceTexture.getHeight() / height;
            final int animFrameCount = Math.max(textureFrameCount, meta.getGreatestUsedFrame() + 1);

            // The int array stored for each frame must contain the frame mapping and duration
            List<int[]> frames = new ArrayList<>();
            for (int f = 0; f < animFrameCount; f++) {
                if (f >= textureFrameCount && !meta.frameMapping().containsKey(f)) {
                    continue;
                }

                // OptiFine shows every frame for at least one tick, and packs use "duration=0" for static overrides
                int ticks = Math.max(1, meta.frameDurations().getOrDefault(f, meta.defaultFrameDuration()));
                frames.add(new int[] {meta.frameMapping().getOrDefault(f, f), ticks});
            }

            for (int i = 0; i < frames.size(); i++) {
                int[] frame = frames.get(i);

                int fMap = frame[0];
                int fDuration = frame[1];

                // Every tick must belong to a phase, including after the cycle wraps.
                if (fDuration > Integer.MAX_VALUE - duration) {
                    sourceTexture.close();
                    throw new IOException("Cycle too long at frame " + i + ": " + fDuration);
                }
                duration += fDuration;

                int v = getVForFrame(fMap, textureFrameCount);
                int nextV = getVForFrame(frames.get(Math.floorMod(i + 1, frames.size()))[0], textureFrameCount);

                if (!meta.interpolate()) {
                    phases.add(new Phase(fDuration, v));
                    continue;
                }

                int delay = meta.interpolationDelay();
                if (delay < 0) {
                    sourceTexture.close();
                    throw new IOException("Negative interpolation delay: " + delay);
                }
                if (delay > 0) {
                    phases.add(new Phase(Math.min(delay, fDuration), v));
                }
                if (delay < fDuration) {
                    int blendTicks = fDuration - delay;
                    phases.add(new InterpolatedPhase(blendTicks, v, nextV, tick -> (float) tick / blendTicks));
                }
            }

            this.duration = duration;
            this.phases = phases.build();

            updateCurrentPhase();
        }

        public void updateCurrentPhase() {
            changed = false;
            int progress = frame;

            for (var phase : phases) {
                progress -= phase.duration; // Take away as much progress as each phase is long, until progress is below zero
                if (progress < 0) {
                    if (currentPhase != phase) {
                        // Marks baking anim as changed should it be in a new, unique phase
                        changed = true;
                    }
                    if (phase instanceof InterpolatedPhase iPhase) changed = iPhase.hasChangingV(); // Marks baking anim as changed should its current phase be changing

                    this.currentPhase = phase;
                    this.phaseFrame = phase.duration + progress; // Adding progress to the phase duration results in how far it is into the phase

                    return;
                }
            }
        }

        public Phase getCurrentPhase() {
            return currentPhase;
        }

        public int getPhaseFrame() {
            return phaseFrame;
        }

        public boolean isOnFrameZero() {
            return frame <= 0;
        }

        public boolean isChanged() {
            return changed;
        }

        public void advance() {
            frame++;
            if (frame >= duration) {
                frame = 0;
            }
            updateCurrentPhase();
        }

        @Override
        public void close() {
            this.sourceTexture.close();
        }

        private int getVForFrame(int frame, int textureFrameCount) {
            return MathHelper.clamp(frame, 0, textureFrameCount - 1) * this.height;
        }
    }

    // Represents a phase that an animation is in (loosely defined by the animation file's "tile"s)
    // Base class represents the simplest possible type of animation phase, which only needs to generate
    // one texture to be used over a period of time
    public static class Phase {
        public final int duration;
        public final int v;

        public Phase(int duration, int v) {
            this.duration = duration;
            this.v = v;
        }

        @Override
        public String toString() {
            return "Animation Bakery Phase { v: "+this.v+" }";
        }
    }

    // A phase that blends between its previous phase and itself, requiring the generation of many
    // more textures to construct the blend animation
    public static class InterpolatedPhase extends Phase {
        public final int prevV;
        public final BlendInterpolator blend;

        public InterpolatedPhase(int duration, int v1, int v2, BlendInterpolator blend) {
            super(duration, v2);
            this.prevV = v1;
            this.blend = blend;
        }

        public boolean hasChangingV() {
            return this.prevV != this.v;
        }
    }

    @FunctionalInterface
    public interface BlendInterpolator {
        float getBlend(int phaseFrame);
    }
}
