package org.cneko.justarod.property;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.cneko.justarod.entity.Pregnant;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

// --- 特殊类型：可选实体类型 (胚胎种类) ---
public class JREntityTypeProperty extends JRProperty<Optional<EntityType<?>>> {
    public JREntityTypeProperty(
            String name,
            String displayName,
            Function<Pregnant, Optional<EntityType<?>>> getter,
            BiConsumer<Pregnant, Optional<EntityType<?>>> setter,
            JRPropertyCategory category,
            boolean editable,
            String description
    ) {
        super(name, displayName, getter, setter, category, editable, "", description, false, false);
    }

    @Override
    public @Nullable FriendlyByteBuf writeToBuf(RegistryFriendlyByteBuf buf, Optional<EntityType<?>> value) {
        ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.ENTITY_TYPE))
                .encode(buf, value);
        return buf;
    }

    @Override
    public Optional<EntityType<?>> readFromBuf(RegistryFriendlyByteBuf buf) {
        return ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.ENTITY_TYPE))
                .decode(buf);
    }

    @Override
    public ArgumentType<Optional<EntityType<?>>> getArgumentType() {
        throw new UnsupportedOperationException("实体类型暂不支持自动生成命令参数");
    }

    @Override
    public Optional<EntityType<?>> getArgumentFromContext(CommandContext<CommandSourceStack> ctx) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String formatValue(Optional<EntityType<?>> value) {
        return value.map(t -> t.getDescription().getString()).orElse("无");
    }

    @Override
    public String toEditText(Optional<EntityType<?>> value) {
        return value.map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()).orElse("");
    }

    @Override
    public @Nullable Optional<EntityType<?>> parseEditText(String text) {
        String raw = text.trim();
        if (raw.isEmpty() || raw.equalsIgnoreCase("none") || raw.equals("无")) {
            return Optional.empty();
        }
        Identifier id = Identifier.tryParse(raw);
        if (id == null) {
            return null;
        }
        Optional<EntityType<?>> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        return entityType.isPresent() ? entityType : null;
    }

    @Override
    public Optional<EntityType<?>> getZeroValue() {
        return Optional.empty();
    }

    @Override
    public @Nullable LiteralArgumentBuilder<CommandSourceStack> registerCommand() {
        return null;
    }
}
