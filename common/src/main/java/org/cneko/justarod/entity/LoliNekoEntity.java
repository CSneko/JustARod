package org.cneko.justarod.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.cneko.toneko.common.mod.api.NekoSkinRegistry;
import org.cneko.toneko.common.mod.entities.INeko;
import org.cneko.toneko.common.mod.entities.NekoEntity;
import org.cneko.toneko.common.mod.entities.ToNekoEntities;
import org.jetbrains.annotations.Nullable;

/*
萝莉控别看了，对，说的就是你！变态一只！
 */

/*
我才不是呢~
 */
public class LoliNekoEntity extends NekoEntity {
    public static final EntityDataAccessor<Integer> SHOWING_AGE =
            SynchedEntityData.defineId(LoliNekoEntity.class, EntityDataSerializers.INT);

    private final EntityType<LoliNekoEntity> type;

    public LoliNekoEntity(EntityType<LoliNekoEntity> type, Level world) {
        super(type, world);
        this.type = type;
    }

    @Override
    @Nullable
    public NekoEntity getBreedOffspring(ServerLevel p0, INeko p1) {
        return new LoliNekoEntity(type, p0);
    }

    public int getShowingAge() {
        return entityData.get(SHOWING_AGE);
    }

    public void setShowingAge(int age) {
        entityData.set(SHOWING_AGE, age);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHOWING_AGE, 18);
    }

    // 26.x：实体存档改为 ValueInput/ValueOutput
    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("showing_age", this.getShowingAge());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setShowingAge(input.getInt("showing_age").orElseGet(() -> random.nextInt(1000) + 18));
    }

    @Override
    public int getAge() {
        return -1;
    }

    @Override
    @Nullable
    public String getRandomSkin() {
        return NekoSkinRegistry.getRandomSkin(ToNekoEntities.ADVENTURER_NEKO);
    }
}
