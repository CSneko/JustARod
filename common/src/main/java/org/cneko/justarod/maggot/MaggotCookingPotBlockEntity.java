package org.cneko.justarod.maggot;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 田园铜边炖锅方块实体：
 * <ul>
 *   <li>存储最多 4 种已投入的配菜/调味料，并实时计算敞口锅内的汤底色泽（清汤 / 奶白温泉 / 蜜金 / 暗黑绿 / 粉白浓汤）；</li>
 *   <li>下方有热源时自动沸腾冒泡，活体蛆娘跳入或被丢入后直接在敞口锅中发抖挣扎；</li>
 *   <li>煮熟后在锅内保温暂存成品，玩家右键即可热腾腾端出！</li>
 * </ul>
 */
public class MaggotCookingPotBlockEntity extends BlockEntity {

    public static final int MAX_SEASONINGS = 4;

    private final List<String> seasonings = new ArrayList<>();
    private ItemStack finishedDish = ItemStack.EMPTY;
    private boolean cookingActive = false;

    public MaggotCookingPotBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public List<String> getSeasonings() {
        return Collections.unmodifiableList(seasonings);
    }

    public boolean addSeasoning(String key) {
        if (seasonings.size() >= MAX_SEASONINGS) return false;
        seasonings.add(key);
        syncVisualState();
        return true;
    }

    public void addSeasoningSilent(String key) {
        if (seasonings.size() < MAX_SEASONINGS) {
            seasonings.add(key);
            syncVisualState();
        }
    }

    public void clearSeasonings() {
        seasonings.clear();
        syncVisualState();
    }

    public ItemStack getFinishedDish() {
        return finishedDish;
    }

    public void setFinishedDish(ItemStack dish) {
        this.finishedDish = dish.copy();
        syncVisualState();
    }

    public ItemStack takeFinishedDish() {
        ItemStack out = this.finishedDish.copy();
        this.finishedDish = ItemStack.EMPTY;
        syncVisualState();
        return out;
    }

    public boolean isCookingActive() {
        return cookingActive;
    }

    public void setCookingActive(boolean active) {
        this.cookingActive = active;
        syncVisualState();
    }

    public int computeBrothType() {
        if (!finishedDish.isEmpty()) {
            return MaggotCookingPotBlock.BROTH_RICH;
        }
        if (seasonings.contains("rot")) {
            return MaggotCookingPotBlock.BROTH_ROT;
        }
        if (seasonings.contains("milk")) {
            return MaggotCookingPotBlock.BROTH_MILK;
        }
        if (seasonings.contains("honey") || seasonings.contains("gold")) {
            return MaggotCookingPotBlock.BROTH_HONEY;
        }
        if (seasonings.contains("gel") || seasonings.contains("sweet") || cookingActive) {
            return MaggotCookingPotBlock.BROTH_RICH;
        }
        return MaggotCookingPotBlock.BROTH_CLEAR;
    }

    public void syncVisualState() {
        setChanged();
        if (level == null) return;
        BlockState cur = level.getBlockState(worldPosition);
        if (cur.getBlock() instanceof MaggotCookingPotBlock) {
            boolean heated = MaggotCookingCompat.isHeatSource(level, worldPosition.below());
            int broth = computeBrothType();
            boolean hasDish = !finishedDish.isEmpty();
            BlockState next = cur
                    .setValue(MaggotCookingPotBlock.HEATED, heated)
                    .setValue(MaggotCookingPotBlock.BROTH, broth)
                    .setValue(MaggotCookingPotBlock.HAS_DISH, hasDish);
            if (!next.equals(cur)) {
                level.setBlock(worldPosition, next, Block.UPDATE_ALL);
            } else if (level instanceof ServerLevel sl) {
                sl.sendBlockUpdated(worldPosition, cur, cur, Block.UPDATE_ALL);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MaggotCookingPotBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        long time = sl.getGameTime();
        if (time % 20 == 0) {
            boolean heated = MaggotCookingCompat.isHeatSource(sl, pos.below());
            if (state.getValue(MaggotCookingPotBlock.HEATED) != heated) {
                be.syncVisualState();
            }
            // 若实体已离开，修正 active 标记
            if (be.cookingActive && MaggotCookingController.findCookingMaggotAt(sl, pos) == null) {
                be.setCookingActive(false);
            }
        }
        if (!state.getValue(MaggotCookingPotBlock.HEATED)) return;

        // 沸腾环境蒸汽与小气泡
        if (time % 14 == 0) {
            sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.56, pos.getZ() + 0.5,
                    2, 0.22, 0.04, 0.22, 0.02);
        }
        if (time % 24 == 0) {
            sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.68, pos.getZ() + 0.5,
                    1, 0.14, 0.06, 0.14, 0.014);
        }
        if (!be.finishedDish.isEmpty() && time % 36 == 0) {
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.72, pos.getZ() + 0.5,
                    1, 0.10, 0.06, 0.10, 0.02);
            sl.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 0.25f, 1.2f);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("CookingActive", cookingActive);
        if (!seasonings.isEmpty()) {
            out.putString("Seasonings", String.join(",", seasonings));
        }
        if (!finishedDish.isEmpty()) {
            out.store("FinishedDish", ItemStack.OPTIONAL_CODEC, finishedDish);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        cookingActive = in.getBooleanOr("CookingActive", false);
        seasonings.clear();
        String s = in.getStringOr("Seasonings", "");
        if (!s.isEmpty()) {
            for (String part : s.split(",")) {
                if (!part.isEmpty()) seasonings.add(part);
            }
        }
        finishedDish = in.read("FinishedDish", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        return out.buildResult();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
