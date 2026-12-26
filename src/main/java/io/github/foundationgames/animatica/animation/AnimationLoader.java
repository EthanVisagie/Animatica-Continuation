package io.github.foundationgames.animatica.animation;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.foundationgames.animatica.Animatica;
import io.github.foundationgames.animatica.util.Flags;
import io.github.foundationgames.animatica.util.exception.PropertyParseException;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.BiConsumer;

public final class AnimationLoader implements ResourceManagerReloadListener {
    public static final String[] ANIM_PATHS = {
            "animatica/anim",
            "mcpatcher/anim",
            "optifine/anim"
    };
    public static final Identifier ID = Animatica.id("animation_storage");

    public static final AnimationLoader INSTANCE = new AnimationLoader();

    private final Map<Identifier, Identifier> animationIds = new HashMap<>();
    private final Set<AnimatedTexture> animatedTextures = new HashSet<>();

    private static final Map<Identifier, Identifier> MOVED_TEXTURES = loadMovedTextures();

    private AnimationLoader() {
    }

    private static void findAllMCPAnimations(ResourceManager manager, BiConsumer<Identifier, Resource> action) {
        for (var path : ANIM_PATHS) {
            manager.listResources(path, p -> p.getPath().endsWith(".properties")).forEach(action);
        }
    }

    public @Nullable Identifier getAnimationId(Identifier id) {
        return animationIds.get(id);
    }

    public void tickTextures() {
        if (!RenderSystem.isOnRenderThread()) {
            RenderSystem.queueFencedTask(this::tickTextures);
        } else {
            for (var texture : animatedTextures) {
                texture.tick();
            }
        }
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        var textureManager = Minecraft.getInstance().getTextureManager();
        // TextureManager owns the native images and GPU allocations after registration.
        this.animationIds.values().forEach(textureManager::release);
        this.animatedTextures.clear();
        this.animationIds.clear();

        if (!Animatica.CONFIG.animatedTextures) {
            return;
        }

        Flags.ALLOW_INVALID_ID_CHARS = true;
        try {
            loadAnimations(manager);
        } finally {
            Flags.ALLOW_INVALID_ID_CHARS = false;
        }
    }

    private static Map<Identifier, Identifier> loadMovedTextures() {
        var moved = new HashMap<Identifier, Identifier>();
        try (var in = AnimationLoader.class.getResourceAsStream("/assets/animatica/moved_textures.properties")) {
            var properties = new Properties();
            properties.load(in);
            properties.forEach((from, to) -> moved.put(Identifier.parse((String) from), Identifier.parse((String) to)));
        } catch (IOException e) {
            Animatica.LOG.error("Could not read the list of moved textures", e);
        }
        return moved;
    }

    // Packs often move an animation folder without updating "from". Only images beside the rule are
    // considered: first one with the expected file name, then one named after the rule itself.
    private static @Nullable Identifier findSource(ResourceManager manager, Identifier rule, Identifier source) {
        if (manager.getResource(source).isPresent()) {
            return source;
        }
        var folder = rule.getPath().substring(0, rule.getPath().lastIndexOf('/') + 1);
        var sameName = rule.withPath(folder + source.getPath().substring(source.getPath().lastIndexOf('/') + 1));
        if (sameName.getPath().endsWith(".png") && manager.getResource(sameName).isPresent()) {
            return sameName;
        }
        var ruleName = rule.withPath(path -> path.substring(0, path.length() - ".properties".length()) + ".png");
        return manager.getResource(ruleName).isPresent() ? ruleName : null;
    }

    private void loadAnimations(ResourceManager manager) {
        var animations = new HashMap<Identifier, LinkedHashSet<AnimationMeta>>();

        findAllMCPAnimations(manager, (id, resource) -> {
            try {
                try (var resourceInputStream = resource.open()) {
                    var ppt = new Properties();
                    ppt.load(resourceInputStream);

                    var anim = AnimationMeta.of(id, ppt);
                    var moved = MOVED_TEXTURES.get(anim.target());
                    if (moved != null) {
                        if (manager.getResource(anim.target()).isEmpty()) {
                            // The rule animates a vanilla texture, which is the same image at its new path
                            anim = anim.withTarget(moved);
                        } else {
                            Animatica.LOG.warn("[{}] {} animates {}, which this version of Minecraft no longer uses. The pack should move that texture and rule to {}",
                                    resource.sourcePackId(), id, anim.target(), moved);
                        }
                    }
                    if (manager.getResource(anim.target()).isEmpty()) {
                        Animatica.LOG.warn("[{}] {} animates {}, but no loaded pack or mod has that texture. Skipping it",
                                resource.sourcePackId(), id, anim.target());
                        return;
                    }
                    var source = findSource(manager, id, anim.source());
                    if (source == null) {
                        Animatica.LOG.warn("[{}] {} uses the image {}, which does not exist. Skipping it",
                                resource.sourcePackId(), id, anim.source());
                        return;
                    }
                    if (!source.equals(anim.source())) {
                        Animatica.LOG.warn("[{}] {} uses the image {}, which does not exist. Using {} instead; the pack's \"from\" path should be corrected",
                                resource.sourcePackId(), id, anim.source(), source);
                        anim = anim.withSource(source);
                    }

                    // Some packs mirror the same resolved rule under both MCPatcher and OptiFine.
                    // Keep its last draw position so overlapping regions retain their priority.
                    animations.computeIfAbsent(anim.target(), key -> new LinkedHashSet<>()).addLast(anim);
                }
            } catch (IOException | PropertyParseException e) {
                Animatica.LOG.error("[{}] {}", resource.sourcePackId(), e.getMessage());
            }
        });

        for (var targetId : animations.keySet()) {
            AnimatedTexture.tryCreate(manager, targetId, List.copyOf(animations.get(targetId)))
                    .ifPresent(tex -> {
                        var animId = Identifier.fromNamespaceAndPath(targetId.getNamespace(), targetId.getPath() + "-anim");
                        this.animationIds.put(targetId, animId);
                        this.animatedTextures.add(tex);
                        Minecraft.getInstance().getTextureManager().register(animId, tex);
                    });
        }
    }
}
