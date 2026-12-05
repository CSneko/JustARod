package org.cneko.justarod.maggot;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/**
 * 极寒超导散热块（高阶反应堆散热物）：
 * <ul>
 *   <li>单块冷端温度可达 <b>-55°C</b>（多块夹套最高深冷至 <b>-85°C</b>），远超蓝冰的 -20°C；</li>
 *   <li>提供 3 倍强效废热抽离，可稳稳压住 32~64 只大型满载蛆团反应堆的高温，防止蛆娘被热伤或热死！</li>
 * </ul>
 */
public class MaggotCryoCoolerBlock extends Block {

    public MaggotCryoCoolerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SNOWFLAKE,
                    pos.getX() + 0.15 + random.nextDouble() * 0.7,
                    pos.getY() + 1.05,
                    pos.getZ() + 0.15 + random.nextDouble() * 0.7,
                    0.0, 0.02, 0.0);
        }
    }

    public static final class Item extends BlockItem {
        public Item(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                    Consumer<Component> adder, TooltipFlag flag) {
            super.appendHoverText(stack, context, display, adder, flag);
            adder.accept(Component.translatable("tooltip.justarod.maggot_cryo_cooler.temp")
                    .withStyle(ChatFormatting.AQUA));
            adder.accept(Component.translatable("tooltip.justarod.maggot_cryo_cooler.hint")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
