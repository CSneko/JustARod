package org.cneko.justarod.client.tooltip;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class StructureTextureCache {
    public record Size(int width, int height) {}

    // 用于缓存图片原始尺寸的 Map
    private static final Map<Identifier, Size> DIMENSIONS = new HashMap<>();

    private StructureTextureCache() {}

    public static Size getOriginalSize(Identifier id) {
        return DIMENSIONS.computeIfAbsent(id, key -> {
            try {
                // 获取客户端的资源管理器
                ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();
                Optional<Resource> resource = resourceManager.getResource(key);

                if (resource.isPresent()) {
                    // 读取图片文件
                    // 【非常重要】NativeImage 使用的是直接内存，读取完必须 close()，否则会导致严重的内存泄漏！
                    try (InputStream stream = resource.get().open();
                         NativeImage image = NativeImage.read(stream)) {
                        return new Size(image.getWidth(), image.getHeight());
                    }
                } else {
                    return new Size(64, 64); // 找不到文件时的默认回退大小
                }
            } catch (Exception e) {
                e.printStackTrace();
                return new Size(64, 64); // 报错时的默认回退大小
            }
        });
    }
}
