package io.github.foundationgames.animatica.util;

import net.minecraft.util.Identifier;

public enum Utilities {;
    public static Identifier processPath(Identifier fileRelativeTo, Identifier path) {
        if (path.getPath().startsWith("./")) {
            int lInd = fileRelativeTo.getPath().lastIndexOf("/");
            if (lInd > 0) {
                var builder = new StringBuilder(fileRelativeTo.getPath());
                builder.replace(lInd, builder.length(), path.getPath().replaceFirst("\\./", "/"));
                return Identifier.of(fileRelativeTo.getNamespace(), builder.toString());
            }
        } else if (path.getPath().startsWith("~/")) {
            return Identifier.of(path.getNamespace(), path.getPath().replaceFirst("~/", "optifine/"));
        } else if (path.getPath().startsWith("assets/minecraft/")) {
            // OptiFine accepts the path as it appears inside the resource pack
            return Identifier.of("minecraft", path.getPath().substring("assets/minecraft/".length()));
        }
        return path;
    }
}
