package org.cneko.justarod;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.cneko.toneko.common.mod.entities.INeko;

import java.util.ArrayList;
import java.util.List;

import static org.cneko.justarod.Justarod.MODID;

// awa
public class JRUtil {
    // 26.x：权限系统改为 PermissionSet/LevelBasedPermissionSet，
    // 这里提供旧的 hasPermission(int level) 语义（0=ALL 1=MOD 2=GM 3=ADMIN 4=OWNER）。
    public static boolean hasPermissionLevel(CommandSourceStack source, int level) {
        PermissionSet set = source.permissions();
        if (set == PermissionSet.ALL_PERMISSIONS) {
            return true;
        }
        if (!(set instanceof LevelBasedPermissionSet lb)) {
            return false;
        }
        return lb.level().isEqualOrHigherThan(PermissionLevel.byId(level));
    }

    // 26.x：Entity#spawnAtLocation 需要 ServerLevel，Level#addFreshEntity 也被移除；
    // 这里统一封装：仅服务端生成 ItemEntity，客户端调用安全忽略。
    public static void spawnItemAtLocation(LivingEntity entity, ItemLike item) {
        spawnItemAtLocation(entity, new ItemStack(item));
    }

    public static void spawnItemAtLocation(LivingEntity entity, ItemStack stack) {
        Level lvl = entity.level();
        if (lvl instanceof ServerLevel serverLevel) {
            serverLevel.addFreshEntity(new ItemEntity(serverLevel, entity.getX(), entity.getY(), entity.getZ(), stack));
        }
    }

    public static List<INeko> getNekoInRange(Level level, Entity entity, float radius) {
        AABB box = new AABB(
                entity.getX() - radius,
                entity.getY() - radius,
                entity.getZ() - radius,
                entity.getX() + radius,
                entity.getY() + radius,
                entity.getZ() + radius
        );
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, box);
        List<INeko> result = new ArrayList<>();
        for (LivingEntity e : entities) {
            if (e instanceof INeko neko && e != entity) {
                result.add(neko);
            }
        }
        return result;
    }

    public static List<Player> getPlayerInRange(Level level, Entity entity, float radius) {
        AABB box = new AABB(
                entity.getX() - radius,
                entity.getY() - radius,
                entity.getZ() - radius,
                entity.getX() + radius,
                entity.getY() + radius,
                entity.getZ() + radius
        );
        List<Player> entities = level.getEntitiesOfClass(Player.class, box);
        List<Player> result = new ArrayList<>();
        for (Player p : entities) {
            if (p != entity) {
                result.add(p);
            }
        }
        return result;
    }

    public static Identifier rodId(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static boolean containsEnchantment(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        return stack.isEnchanted() && stack.getEnchantments().entrySet().stream()
                .anyMatch(e -> e.getKey().isBound() && e.getKey().is(enchantment));
    }

    public static int getEnchantmentLevel(ItemStack stack, Level world, ResourceKey<Enchantment> enchantment) {
        // 26.x：RegistryAccess#registry -> lookupOrThrow，HolderGetter#getOrThrow(ResourceKey)
        Holder.Reference<Enchantment> holder = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
        return stack.getEnchantments().getLevel(holder);
    }
}
