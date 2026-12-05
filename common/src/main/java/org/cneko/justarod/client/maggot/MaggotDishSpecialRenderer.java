package org.cneko.justarod.client.maggot;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.maggot.MaggotEntity;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * 活体碗装蛆娘 & 全套蛆娘料理的 3D SpecialModelRenderer：
 * <ul>
 *   <li>根据物品类型与 NBT 实时切换 粉白 / 野生灰白 / 焦香炙烤 / 活造刺身 / 温泉奶冻 5 套高精 128x128 贴图；</li>
 *   <li>浓汤汤面按食材风味与配菜动态着色（蜜金 / 奶白 / 暗黑绿 / 荧光青 / 粉红浓汤）；</li>
 *   <li>在物品栏、主副手、展示框与地面掉落物中均可清晰看到碗/锅/盘里活灵活现的 3D 迷你蛆娘模型！</li>
 * </ul>
 */
public final class MaggotDishSpecialRenderer implements SpecialModelRenderer<MaggotDishSpecialRenderer.Argument> {

    public static final Identifier ID = Identifier.fromNamespaceAndPath(Justarod.MODID, "maggot_dish");

    private static final Identifier TEX_ARTIFICIAL = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_artificial.png");
    private static final Identifier TEX_WILD = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_wild.png");
    private static final Identifier TEX_ROASTED = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_roasted.png");
    private static final Identifier TEX_SASHIMI = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_sashimi.png");
    private static final Identifier TEX_ONSEN = Identifier.fromNamespaceAndPath(Justarod.MODID, "textures/item/maggot_dish_onsen.png");

    public record Argument(int kind, boolean wild, int brothColor) {
    }

    private final MaggotDish3DModel model = new MaggotDish3DModel();

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Argument> {
        public static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

        @Override
        public SpecialModelRenderer<Argument> bake(BakingContext context) {
            return new MaggotDishSpecialRenderer();
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }
    }

    @Override
    public Argument extractArgument(ItemStack stack) {
        int kind = resolveKind(stack);
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        boolean wild;
        if (kind == MaggotDish3DModel.KIND_LIVE_BOWL) {
            wild = tag.getIntOr("Variant", MaggotEntity.VARIANT_ARTIFICIAL) == MaggotEntity.VARIANT_WILD;
        } else {
            wild = tag.getBooleanOr("Wild", false);
        }
        int brothColor = resolveBrothColor(kind, tag, wild);
        return new Argument(kind, wild, brothColor);
    }

    private static int resolveKind(ItemStack stack) {
        if (stack.is(JRItems.Companion.getMAGGOT_SIMMER_SOUP())) return MaggotDish3DModel.KIND_SIMMER_SOUP;
        if (stack.is(JRItems.Companion.getMAGGOT_SKILLET_ROAST())) return MaggotDish3DModel.KIND_SKILLET_ROAST;
        if (stack.is(JRItems.Companion.getMAGGOT_LIVE_SASHIMI())) return MaggotDish3DModel.KIND_LIVE_SASHIMI;
        if (stack.is(JRItems.Companion.getMAGGOT_ONSEN_PUDDING())) return MaggotDish3DModel.KIND_ONSEN_PUDDING;
        return MaggotDish3DModel.KIND_LIVE_BOWL;
    }

    private static int resolveBrothColor(int kind, CompoundTag tag, boolean wild) {
        if (kind == MaggotDish3DModel.KIND_ONSEN_PUDDING) {
            return 0xFFFFF3DC; // 温润牛奶蜂蜜奶冻色
        }
        if (kind != MaggotDish3DModel.KIND_SIMMER_SOUP) {
            return 0xFFFFFFFF;
        }
        String seasonings = tag.getStringOr("Seasonings", "");
        int flavor = tag.getIntOr("Flavor", MaggotEntity.FLAVOR_NONE);
        int stomach = tag.getIntOr("Stomach", MaggotEntity.STOMACH_EMPTY);
        if (seasonings.contains("rot") || stomach == MaggotEntity.STOMACH_ROT_GREEN) return 0xFF8AB852;
        if (flavor == MaggotEntity.FLAVOR_GLOW || seasonings.contains("glow")) return 0xFF70F0E0;
        if (flavor == MaggotEntity.FLAVOR_HONEY || seasonings.contains("honey") || seasonings.contains("gold")) return 0xFFF8C64E;
        if (seasonings.contains("milk")) return 0xFFFFF4E6;
        if (flavor == MaggotEntity.FLAVOR_CHORUS) return 0xFFC58BF2;
        return wild ? 0xFFD9C096 : 0xFFFFC2D4;
    }

    private static Identifier resolveTexture(int kind, boolean wild) {
        return switch (kind) {
            case MaggotDish3DModel.KIND_SKILLET_ROAST -> TEX_ROASTED;
            case MaggotDish3DModel.KIND_LIVE_SASHIMI -> TEX_SASHIMI;
            case MaggotDish3DModel.KIND_ONSEN_PUDDING -> TEX_ONSEN;
            default -> wild ? TEX_WILD : TEX_ARTIFICIAL;
        };
    }

    private static void transform(PoseStack poses) {
        poses.translate(0.5, 0.14, 0.5);
        poses.scale(0.95f, -0.95f, -0.95f);
    }

    @Override
    public void submit(Argument arg, PoseStack poses, SubmitNodeCollector collector,
                       int light, int overlay, boolean foil, int outline) {
        if (arg == null) {
            arg = new Argument(MaggotDish3DModel.KIND_LIVE_BOWL, false, 0xFFFFC2D4);
        }
        Minecraft mc = Minecraft.getInstance();
        float time = (mc.level != null ? (mc.level.getGameTime() % 24000L) : (System.currentTimeMillis() / 50L % 24000L));
        model.poseFor(arg.kind(), arg.wild(), time);

        Identifier tex = resolveTexture(arg.kind(), arg.wild());
        poses.pushPose();
        transform(poses);
        collector.submitModelPart(model.root, poses, RenderTypes.entityTranslucent(tex),
                light, overlay, null, false, foil, -1, null, outline);
        if (arg.kind() == MaggotDish3DModel.KIND_SIMMER_SOUP || arg.kind() == MaggotDish3DModel.KIND_ONSEN_PUDDING) {
            collector.submitModelPart(model.brothRoot, poses, RenderTypes.entityTranslucent(tex),
                    light, overlay, null, false, foil, arg.brothColor(), null, outline);
        }
        poses.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        model.poseFor(MaggotDish3DModel.KIND_LIVE_BOWL, false, 0f);
        PoseStack poses = new PoseStack();
        transform(poses);
        model.root.getExtentsForGui(poses, consumer);
    }
}
