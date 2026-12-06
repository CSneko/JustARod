package org.cneko.justarod.entity;

import lombok.Getter;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.cneko.justarod.Justarod;
import org.cneko.justarod.config.JRConfig;
import org.cneko.justarod.damage.JRDamageTypes;
import org.cneko.justarod.effect.JREffects;
import org.cneko.justarod.item.JRComponents;
import org.cneko.justarod.item.JRItems;
import org.cneko.justarod.item.custom.DiaperItem;
import org.cneko.justarod.item.custom.PantsuItem;
import org.cneko.toneko.common.mod.effects.ToNekoEffects;
import org.cneko.toneko.common.mod.entities.INeko;

import java.util.*;
import java.util.function.Consumer;

/*
这是一个复杂的生理系统的类，添加新功能时，首先要在这里添加对应的方法和静态方法（如果需要的话）
然后，在org.cneko.justarod.mixin.PlayerMixin里添加这个
添加对应命令（org.cneko.justarod.command.PregnantCommand）或属性（org.cneko.justarod.property.JRRegistry）（如果需要同步到客户端的话）
之后，在客户端类org.cneko.justarod.client.screen.JRSyncScreen添加屏幕信息展示
 */
public interface Pregnant{
    List<UUID> FOREVER_BABY = new ArrayList<>();

    // 可以同时为男性或女性

    default boolean isMale() {
        return false;
    }
    default void setMale(boolean male){
    }
    default boolean isFemale(){
        return false;
    }
    default void setFemale(boolean female){
    }

    default void tryPregnant() {
        this.setPregnant(20*60*20 * JRConfig.getPregnancyDurationDays());
        // 是否会葡萄胎
        if (((Entity)this).getRandom().nextFloat() < getHydatidiformMoleProbability()) {
            this.setHydatidiformMole(true);
            return;
        }
        // 是否会宫外孕
        if (((Entity)this).getRandom().nextFloat() < getEctopicPregnancyProbability()) {
            this.setEctopicPregnancy(true);
        }
        // 破处
        this.ruptureHymen("怀孕");

    }
    default boolean canPregnant(){
        boolean noMatingPlz = false;
        if (this instanceof BDSMable bm){
            if (bm.getNoMatingPlz() > 0){
                noMatingPlz = true;
            }
        }

        // 判定月经周期（如果有子宫，必须在排卵期才能怀孕）
        boolean menstruationOk = true;
        if (hasUterus()) {
            menstruationOk = getMenstruationCycle() == MenstruationCycle.OVULATION;
        }

        boolean isSevereUterineCold = getUterineCold() > 20 * 60 * 20 * 2; // 积累超过2天寒气视为严重
        boolean physicalBlock = isImperforateHymen();

        // 血液中总睾酮如果过高（>100），无论男女绝对无法受孕 (HRT 闭经/绝育表现)
        boolean isHormoneSuppressed = this.getTotalT() > 100.0f;

        return menstruationOk && !this.isPregnant() && !this.isSterilization() && this.hasUterus() && !this.isPCOS()
                && !(this.getBrithControlling() > 0 && !(((Entity)this).getRandom().nextFloat() < JRConfig.getBirthControlFailChance())) && !noMatingPlz
                && !isSevereUterineCold && !physicalBlock && this.getCorpusLuteumRupture() <= 0
                && !isHormoneSuppressed; // <--- 新增的激素阻断判定
    }

    default void setPregnant(int time) {
    }

    default int getPregnant() {
        return 0;
    }

    default boolean isPregnant() {
        return getPregnant() > 0;
    }

    default void setChildrenType(EntityType<?> type){}

    default EntityType<?> getChildrenType() {
        throw new RuntimeException("getChildrenType() is not implemented in " + this.getClass().getName());
    }

    default void updatePregnant() {
        if (getPregnant() > 0) {
            setPregnant(getPregnant() - 1);
            if (getPregnant() == 0 && !isEctopicPregnancy() && !isHydatidiformMole()) {
                if (this instanceof Player liv){
                    if (liv instanceof Player plr0) plr0.sendSystemMessage(Component.nullToEmpty("§a分娩完成！"));
                    // 26.x：Entity#hurt 拆分；sendSystemMessage 移到 Player
                    if (liv.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                        liv.hurtServer(sl, liv.damageSources().generic(), JRConfig.getChildbirthDamage());
                    }
                }
                makeBaby();
            }
        }
    }

    default void miscarry() {
        // 流产
        if (this instanceof Player pregnantEntity) {
            pregnantEntity.setHealth(pregnantEntity.getHealth()-JRConfig.getMiscarryDamage());
            if (pregnantEntity instanceof Player plr1) plr1.sendSystemMessage(Component.nullToEmpty("§c你流产了！"));
        }
        setPregnant(0);
    }

    default void makeBaby() {
        makeBaby(false);
    }
    default void makeBaby(boolean pretermBirth) {
        if (this instanceof net.minecraft.server.level.ServerPlayer hostPlayer) {
            org.cneko.justarod.body.BodyWorld.onHostChildbirth(hostPlayer);
        }
        for (int i = 0; i < getBabyCount(); i++) {
            Entity baby = createBaby();
            if (baby != null) {
                if (baby instanceof LivingEntity babyLiving && getParthenogenesisVariance() > 0) {
                    float variance = getParthenogenesisVariance();
                    List<Holder<Attribute>> attributes = new ArrayList<>();

                    // 始终可选的其他属性
                    attributes.add(Attributes.ATTACK_DAMAGE);
                    attributes.add(Attributes.MOVEMENT_SPEED);
                    attributes.add(Attributes.SCALE);

                    // 随机决定额外选择几个属性（0~3个），总变异数为 1~4（因为生命值必选）
                    Random random = new Random();
                    int extraCount = random.nextInt(4); // 0, 1, 2, or 3

                    // 打乱并选取 extraCount 个其他属性
                    Collections.shuffle(attributes, random);
                    List<Holder<Attribute>> selected = new ArrayList<>();
                    selected.add(Attributes.MAX_HEALTH); // 必选
                    selected.addAll(attributes.subList(0, extraCount));

                    // 应用变异
                    for (Holder<Attribute> attr : selected) {
                        applyAttributeVariance(babyLiving, attr, variance);
                    }

                    // 变异后回满血（因为最大生命值可能已变）
                    babyLiving.setHealth(babyLiving.getMaxHealth());
                }
                // 产仔
                baby.level().addFreshEntity(baby);
                if (baby instanceof LivingEntity b && pretermBirth){
                    // 永久性的缓慢
                    b.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Integer.MAX_VALUE, 1));
                    // 1/10几率死亡
                    if (b.getRandom().nextInt(10) == 0) {
                        // 26.x：kill 需要 ServerLevel 参数
                        if (b.level() instanceof net.minecraft.server.level.ServerLevel bsl) {
                            b.kill(bsl);
                        }
                    }
                    // 1/4的概率中毒
                    if (b.getRandom().nextInt(4) == 0) {
                        b.addEffect(new MobEffectInstance(MobEffects.POISON, 20*60, 0));
                    }
                }
                // 受伤
                if (this instanceof LivingEntity pregnantEntity) {
                    if (baby instanceof EnderDragon){
                        // 玩家爆炸
                        pregnantEntity.level().explode(baby, pregnantEntity.getX(), pregnantEntity.getY(), pregnantEntity.getZ(), 10.0F, Level.ExplosionInteraction.MOB);
                        FOREVER_BABY.add(baby.getUUID());
                    }else {
                        if (pregnantEntity.level() instanceof net.minecraft.server.level.ServerLevel sl2) {
                            pregnantEntity.hurtServer(sl2, pregnantEntity.damageSources().generic(), 2.0F);
                        }
                    }
                    // 每次分娩造成巨大的盆底肌损伤（约增加3天到5天的失禁值），生得越多损伤越重
                    int trauma = 20 * 60 * 20 * (3 + pregnantEntity.getRandom().nextInt(3)) * getBabyCount();
                    this.setUrinaryIncontinence(this.getUrinaryIncontinence() + trauma);

                    // 如果是极度难产（比如怀了末影龙），直接造成重度失禁
                    if (getChildrenType() == EntityType.ENDER_DRAGON) {
                        this.setUrinaryIncontinence(this.getUrinaryIncontinence() + 20 * 60 * 20 * 10);
                    }
                }
            }
        }
    }

    default void setMenstruationComfort(int time){
    }
    default int getMenstruationComfort(){
        return 0;
    }


    default void writePregnantToNbt(CompoundTag nbt) {
        nbt.putBoolean("Female", isFemale());
        nbt.putBoolean("Male", isMale());
        nbt.putInt("Pregnant", getPregnant());
        nbt.putString("ChildrenType", EntityType.getKey(getChildrenType()).toString());
        nbt.putInt("MenstruationComfort", getMenstruationComfort());
        nbt.putBoolean("Sterilization", isSterilization());
        nbt.putBoolean("EctopicPregnancy", isEctopicPregnancy());
        nbt.putInt("AIDS", getAids());
        nbt.putBoolean("Immune2AIDS", isImmune2Aids());
        nbt.putBoolean("HydatidiformMole", isHydatidiformMole());
        nbt.putInt("BabyCount", getBabyCount());
        nbt.putInt("HPV", getHPV());
        nbt.putBoolean("Immune2HPV", isImmune2HPV());
        nbt.putBoolean("Uterus",hasUterus());
        nbt.putBoolean("PCOS",isPCOS());
        nbt.putInt("BrithControlling",getBrithControlling());
        nbt.putInt("OvarianCancer",getOvarianCancer());
        nbt.putInt("BreastCancer",getBreastCancer());
        nbt.putInt("Syphilis",getSyphilis());
        nbt.putInt("Excretion",getExcretion());
        nbt.putInt("Urination",getUrination());
        nbt.putBoolean("Amputated",isAmputated());
        nbt.putBoolean("Orchiectomy",isOrchiectomy());
        nbt.putInt("UterineCold", getUterineCold());
        nbt.putInt("Urethritis", getUrethritis());
        nbt.putInt("Prostatitis", getProstatitis());
        nbt.putInt("Hemorrhoids", getHemorrhoids());
        nbt.putFloat("ParthenogenesisVariance", getParthenogenesisVariance());
        nbt.putBoolean("HasHymen", hasHymen());
        nbt.putBoolean("ImperforateHymen", isImperforateHymen());
        nbt.putBoolean("ProtogynyEnabled", isProtogynyEnabled());
        nbt.putBoolean("IsUndergoingProtogyny", isUndergoingProtogyny());
        nbt.putInt("ProtogynyProgress", getProtogynyProgress());
        nbt.putInt("Cataract", getCataract());
        nbt.putInt("Fatigue", getFatigue());
        nbt.putInt("CorpusLuteumRupture", getCorpusLuteumRupture());
        nbt.putBoolean("SevereCorpusLuteumRupture", isSevereCorpusLuteumRupture());
        nbt.putFloat("Milk", getMilk());
        nbt.putInt("Mastitis", getMastitis());
        nbt.putInt("LactationStimulation", getLactationStimulation());
        nbt.putInt("UrinaryIncontinence", getUrinaryIncontinence());
        nbt.putInt("Paronychia", getParonychia());
        nbt.putBoolean("NailRemoved", isNailRemoved());
        nbt.putInt("NailRegrowTime", getNailRegrowTime());


        nbt.putInt("OvarianClock", getOvarianClock());
        nbt.putFloat("UterineThickness", getUterineThickness());
        nbt.putString("CurrentCycle", getCurrentCycle().name());

        nbt.putFloat("EndoE2", getEndoE2());
        nbt.putFloat("EndoP", getEndoP());
        nbt.putFloat("EndoT", getEndoT());

        nbt.putFloat("ExoE2", getExoE2());
        nbt.putFloat("ExoP", getExoP());
        nbt.putFloat("ExoT", getExoT());

        nbt.putFloat("ExoBlocker", getExoBlocker());
        nbt.putInt("HrtMtfProgress", getHrtMtfProgress());
        nbt.putInt("HrtFtmProgress", getHrtFtmProgress());
        nbt.putInt("VaginalAtrophy", getVaginalAtrophy());
        nbt.putInt("Ascaris", getAscaris());
        CompoundTag hosted = getHostedAscarisNbt();
        if (hosted != null && !hosted.isEmpty()) {
            nbt.put("HostedAscaris", hosted.copy());
        }
    }
    default void readPregnantFromNbt(CompoundTag nbt) {
        setFemale(nbt.getBooleanOr("Female", false));
        setMale(nbt.getBooleanOr("Male", false));
        if (nbt.contains("Pregnant")) {
            setPregnant(nbt.getIntOr("Pregnant", 0));
        }
        if (nbt.contains("ChildrenType")) {
            Identifier id = Identifier.tryParse(nbt.getStringOr("ChildrenType", ""));
            if (id != null) {
                EntityType<?> childrenType = BuiltInRegistries.ENTITY_TYPE.getValue(id);
                setChildrenType(childrenType);
            }
        }
        if (nbt.contains("MenstruationComfort")) {
            setMenstruationComfort(nbt.getIntOr("MenstruationComfort", 0));
        }
        if (nbt.contains("Sterilization")) {
            setSterilization(nbt.getBooleanOr("Sterilization", false));
        }
        if (nbt.contains("EctopicPregnancy")) {
            setEctopicPregnancy(nbt.getBooleanOr("EctopicPregnancy", false));
        }
        if (nbt.contains("AIDS")) {
            setAids(nbt.getIntOr("AIDS", 0));
        }
        if (nbt.contains("Immune2AIDS")){
            setImmune2Aids(nbt.getBooleanOr("Immune2AIDS", false));
        }
        if (nbt.contains("HydatidiformMole")) {
            setHydatidiformMole(nbt.getBooleanOr("HydatidiformMole", false));
        }
        if (nbt.contains("BabyCount")) {
            setBabyCount(nbt.getIntOr("BabyCount", 0));
        }
        if (nbt.contains("HPV")) {
            setHPV(nbt.getIntOr("HPV", 0));
        }
        if (nbt.contains("Immune2HPV")){
            setImmune2HPV(nbt.getBooleanOr("Immune2HPV", false));
        }
        if (nbt.contains("Uterus")){
            setHasUterus(nbt.getBooleanOr("Uterus", false));
        }else {
            if (this.isMale()){
                setHasUterus(false);
            }
            if (this.isFemale()){
                setHasUterus(true);
            }
        }
        if (nbt.contains("PCOS")){
            setPCOS(nbt.getBooleanOr("PCOS", false));
        }
        if (nbt.contains("BrithControlling")){
            setBrithControlling(nbt.getIntOr("BrithControlling", 0));
        }
        if (nbt.contains("OvarianCancer")){
            setOvarianCancer(nbt.getIntOr("OvarianCancer", 0));
        }
        if (nbt.contains("BreastCancer")){
            setBreastCancer(nbt.getIntOr("BreastCancer", 0));
        }
        if (nbt.contains("Syphilis")){
            setSyphilis(nbt.getIntOr("Syphilis", 0));
        }
        if (nbt.contains("Excretion")){
            setExcretion(nbt.getIntOr("Excretion", 0));
        }
        if (nbt.contains("Urination")){
            setUrination(nbt.getIntOr("Urination", 0));
        }
        if (nbt.contains("Amputated")){
            setAmputated(nbt.getBooleanOr("Amputated", false));
        }
        if (nbt.contains("Orchiectomy")){
            setOrchiectomy(nbt.getBooleanOr("Orchiectomy", false));
        }
        if (nbt.contains("UterineCold")) {
            setUterineCold(nbt.getIntOr("UterineCold", 0));
        }
        if (nbt.contains("Urethritis")){
            setUrethritis(nbt.getIntOr("Urethritis", 0));
        }
        if (nbt.contains("Prostatitis")){
            setProstatitis(nbt.getIntOr("Prostatitis", 0));
        }
        if (nbt.contains("Hemorrhoids")) {
            setHemorrhoids(nbt.getIntOr("Hemorrhoids", 0));
        }
        if (nbt.contains("ParthenogenesisVariance")) {
            setParthenogenesisVariance(nbt.getFloatOr("ParthenogenesisVariance", 0f));
        }
        if (nbt.contains("HasHymen")) {
            setHasHymen(nbt.getBooleanOr("HasHymen", false));
        } else {
            if (hasUterus()) {
                setHasHymen(true);
            }
        }
        if (nbt.contains("ImperforateHymen")) {
            setImperforateHymen(nbt.getBooleanOr("ImperforateHymen", false));
        }
        if (nbt.contains("ProtogynyEnabled")) {
            setProtogynyEnabled(nbt.getBooleanOr("ProtogynyEnabled", false));
        }
        if (nbt.contains("IsUndergoingProtogyny")) {
            setUndergoingProtogyny(nbt.getBooleanOr("IsUndergoingProtogyny", false));
        }
        if (nbt.contains("ProtogynyProgress")) {
            setProtogynyProgress(nbt.getIntOr("ProtogynyProgress", 0));
        }
        if (nbt.contains("Cataract")) {
            setCataract(nbt.getIntOr("Cataract", 0));
        }
        if (nbt.contains("Fatigue")) {
            setFatigue(nbt.getIntOr("Fatigue", 0));
        }
        if (nbt.contains("CorpusLuteumRupture")) {
            setCorpusLuteumRupture(nbt.getIntOr("CorpusLuteumRupture", 0));
        }
        if (nbt.contains("SevereCorpusLuteumRupture")) {
            setSevereCorpusLuteumRupture(nbt.getBooleanOr("SevereCorpusLuteumRupture", false));
        }
         if (nbt.contains("Milk")) setMilk(nbt.getFloatOr("Milk", 0f));
         if (nbt.contains("Mastitis")) setMastitis(nbt.getIntOr("Mastitis", 0));
         if (nbt.contains("LactationStimulation")) setLactationStimulation(nbt.getIntOr("LactationStimulation", 0));
        if (nbt.contains("UrinaryIncontinence")) {
            setUrinaryIncontinence(nbt.getIntOr("UrinaryIncontinence", 0));
        }
        if (nbt.contains("Paronychia")) setParonychia(nbt.getIntOr("Paronychia", 0));
        if (nbt.contains("NailRemoved")) setNailRemoved(nbt.getBooleanOr("NailRemoved", false));
        if (nbt.contains("NailRegrowTime")) setNailRegrowTime(nbt.getIntOr("NailRegrowTime", 0));

        if (nbt.contains("OvarianClock")) setOvarianClock(nbt.getIntOr("OvarianClock", 0));
        if (nbt.contains("UterineThickness")) setUterineThickness(nbt.getFloatOr("UterineThickness", 0f));
        if (nbt.contains("CurrentCycle")) {
            try { setCurrentCycle(MenstruationCycle.valueOf(nbt.getStringOr("CurrentCycle", ""))); }
            catch (Exception ignored) { setCurrentCycle(MenstruationCycle.NONE); }
        }

        if (nbt.contains("EndoE2")) setEndoE2(nbt.getFloatOr("EndoE2", 0f));
        if (nbt.contains("EndoP"))  setEndoP(nbt.getFloatOr("EndoP", 0f));
        if (nbt.contains("EndoT"))  setEndoT(nbt.getFloatOr("EndoT", 0f));

        if (nbt.contains("ExoE2")) setExoE2(nbt.getFloatOr("ExoE2", 0f));
        if (nbt.contains("ExoP"))  setExoP(nbt.getFloatOr("ExoP", 0f));
        if (nbt.contains("ExoT"))  setExoT(nbt.getFloatOr("ExoT", 0f));

        if (nbt.contains("ExoBlocker")) setExoBlocker(nbt.getFloatOr("ExoBlocker", 0f));
        if (nbt.contains("HrtMtfProgress")) setHrtMtfProgress(nbt.getIntOr("HrtMtfProgress", 0));
        if (nbt.contains("HrtFtmProgress")) setHrtFtmProgress(nbt.getIntOr("HrtFtmProgress", 0));
        if (nbt.contains("VaginalAtrophy")) setVaginalAtrophy(nbt.getIntOr("VaginalAtrophy", 0));
        if (nbt.contains("Ascaris")) setAscaris(nbt.getIntOr("Ascaris", 0));
        if (nbt.contains("HostedAscaris")) {
            setHostedAscarisNbt(nbt.getCompound("HostedAscaris").map(CompoundTag::copy).orElse(null));
        } else {
            setHostedAscarisNbt(null);
        }
    }

    default Entity createBaby() {
        throw new RuntimeException("createBaby() is not implemented in " + this.getClass().getName());
    }

    default void setSterilization(boolean sterilization){}
    // 是否绝育
    default boolean isSterilization(){
        return false;
    }

    default void setHasUterus(boolean uterus){}
    default boolean hasUterus(){
        return false;
    }

    default float getEctopicPregnancyProbability(){
        float probability = JRConfig.getEctopicPregnancyChance();
        if (probability <= 0) {
            // 配置中禁用了宫外孕
            return 0f;
        }
        if (this instanceof LivingEntity entity){
            if (entity.getAttributeValue(Attributes.SCALE) < 1){
                probability += 0.1f;
            }
            if (entity.getActiveEffects().stream().anyMatch(effect -> !effect.getEffect().value().isBeneficial())){
                probability += 0.1f;
            }
            var luck = entity.getAttribute(Attributes.LUCK);
            if (luck != null){
                probability -= (float) (luck.getValue() * 0.01f);
            }

            if (this.isUterineCold()) {
                probability += 0.15f;
            }
        }
        if (this instanceof Mob mob){
            if (mob.isBaby()){
                probability += 0.1f;
            }
        }
        return Math.max(probability, 0.01f);
    }
    default float getHydatidiformMoleProbability(){
        float probability = JRConfig.getHydatidiformMoleChance();
        if (probability <= 0) {
            // 配置中禁用了葡萄胎
            return 0f;
        }
        if (this instanceof LivingEntity entity){
            if (entity.getAttributeValue(Attributes.SCALE) < 1){
                probability += 0.1f;
            }
            if (entity.getActiveEffects().stream().anyMatch(effect -> !effect.getEffect().value().isBeneficial())){
                probability += 0.05f;
            }
        }
        return Math.max(probability, 0.01f);
    }
    default int calculateBabyCount(LivingEntity target){
        // 获取对方目前的体型
        double targetScale = target.getAttributeBaseValue(Attributes.SCALE);
        // 计算对方真实体积
        EntityDimensions targetDimensions = target.getDimensions(target.getPose());
        double targetVolume = targetDimensions.width() * targetDimensions.height() * targetDimensions.height();
        // 真实体积
        double targetRealVolume = targetScale * targetVolume;
        // 获取自己目前的体型
        double selfScale = ((LivingEntity)this).getAttributeValue(Attributes.SCALE);
        // 自己的体型与(对方体积除以4)相除
        double r = selfScale*selfScale*selfScale / (targetRealVolume / 4);
        // 向上取整
        int baseBabyCount = (int)Math.ceil(r);
        // 随机上下2个波动（必须大于等于1）
        int babyCount = baseBabyCount + (int)(Math.random() * 3) - 1;
        return Math.max(babyCount, 1);
    }

    default void setEctopicPregnancy(boolean ectopicPregnancy){
    }

    default boolean isEctopicPregnancy(){
        return false;
    }
    
    default void setAids(int time){
    }
    
    default int getAids(){
        return 0;
    }
    default void updateAids() {
        if (getAids() > 0){
            setAids(getAids()+1);
        }
    }
    default void setImmune2Aids(boolean bl){
    }
    default boolean isImmune2Aids(){
        return false;
    }

    default void setHydatidiformMole(boolean hydatidiformMole){}
    default boolean isHydatidiformMole(){
        return false;
    }

    default void setBabyCount(int count){}
    default int getBabyCount(){
        return 0;
    }

    default void setHPV(int time){}
    default int getHPV(){
        return 0;
    }
    default void updateHPV() {
        if (getHPV() > 0){
            setHPV(getHPV()+1);
        }
    }
    default void setImmune2HPV(boolean bl){
    }
    default boolean isImmune2HPV(){
        return false;
    }
    default void setPCOS(boolean bl){}
    default boolean isPCOS(){
        return false;
    }
    default void setBrithControlling(int time){}
    default int getBrithControlling(){
        return 0;
    }
    default void updateBrithControlling() {
        if (getBrithControlling() > 0){
            setBrithControlling(getBrithControlling()-1);
        }
    }

    default void setOvarianCancer(int time){}
    default int getOvarianCancer(){
        return 0;
    }
    default void updateOvarianCancer() {
        if (getOvarianCancer() > 0){
            setOvarianCancer(getOvarianCancer()+1);
        }
    }

    default void setBreastCancer(int time){}
    default int getBreastCancer(){
        return 0;
    }
    default void updateBreastCancer() {
        if (getBreastCancer() > 0){
            setBreastCancer(getBreastCancer()+1);
        }
    }

    default void setSyphilis(int time){}
    default int getSyphilis(){
        return 0;
    }
    default void updateSyphilis() {
        if (getSyphilis() > 0){
            setSyphilis(getSyphilis()+1);
        }
    }

    default void setUterineCold(int value) {}
    default int getUterineCold() {
        return 0;
    }
    default boolean isUterineCold() {
        return getUterineCold() > 20 * 60 * 10;
    }

// ----------------- 处女膜 & 闭锁 ------------------------------

    default void setHasHymen(boolean hasHymen) {}
    /**
     * 是否拥有完整的处女膜
     */
    default boolean hasHymen() {
        return false;
    }

    default void setImperforateHymen(boolean imperforate) {}
    /**
     * 是否患有（先天性畸形）
     * 如果为 true，会导致经血无法排出（腹痛）且无法自然受孕
     */
    default boolean isImperforateHymen() {
        return false;
    }

    /**
     * 执行处女膜切开术/修复术 (手术)
     * 用于治疗处女膜闭锁，或者单纯的手术破坏
     */
    default void performHymenotomy() {
        if (isImperforateHymen() || hasHymen()) {
            setImperforateHymen(false);
            setHasHymen(false);
            if (this instanceof Player entity) {
                if (entity instanceof Player plr2) plr2.sendSystemMessage(Component.nullToEmpty("§a手术成功，处女膜闭锁已解除。"));
            }
        }
    }

    /**
     * 破处
     * @return 是否成功破处
     */
    default boolean ruptureHymen(String cause) {
        if (!hasHymen()) return false;

        if (isImperforateHymen()) return false;

        setHasHymen(false);

        if (this instanceof Player entity) {
            // 1. 扣血 (撕裂痛)
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl5) {
                entity.hurtServer(sl5, entity.damageSources().generic(), 2.0f);
            }

            // 2. 负面效果 (疼痛导致的虚弱)
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 30, 0));
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 10, 0));

            if (entity instanceof Player plr3) plr3.sendSystemMessage(Component.nullToEmpty("§c下体感到一阵撕裂般的剧痛... (" + cause + ")"));

            // 3. 弄脏胖次 / 落红逻辑
            ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
            boolean hasPantsu = !legStack.isEmpty() && legStack.getItem() instanceof PantsuItem;

            if (hasPantsu) {
                JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                // 只有干净的时候才染红
                if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                    legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.BLOODY);
                }
            } else {
                // 没穿胖
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10, 0));
            }
        }
        return true;
    }

    // ----------------- HRT 激素替代疗法系统 -----------------

    // 抗雄/抗雌 阻断剂浓度 (Exogenous Blocker)
    default void setExoBlocker(float value) {}
    default float getExoBlocker() { return 0.0f; }

    // 男转女 (MTF) 身体重塑进度 (Tick)
    default void setHrtMtfProgress(int progress) {}
    default int getHrtMtfProgress() { return 0; }

    // 女转男 (FTM) 身体重塑进度 (Tick)
    default void setHrtFtmProgress(int progress) {}
    default int getHrtFtmProgress() { return 0; }

    // 阴道萎缩症病程 (FTM 缺乏雌激素滋养导致)
    default void setVaginalAtrophy(int time) {}
    default int getVaginalAtrophy() { return 0; }

    //  --------------------- MALE --------------------------
    default void setOrchiectomy(boolean orchiectomy){}
    default boolean isOrchiectomy(){
        return false;
    }

    // ----------------------------- PROSTATITIS (前列腺炎) -----------------------------
    default void setProstatitis(int time){}
    default int getProstatitis(){
        return 0;
    }
    default void updateProstatitis() {
        if (getProstatitis() > 0){
            // 熬夜导致免疫力下降，炎症进展加倍
            int inc = getFatigue() > FATIGUE_STAGE_3 ? 2 : 1;
            setProstatitis(getProstatitis()+inc);
        }
    }
    default void cureProstatitis(int amount) {
        int current = getProstatitis();
        if (current > 0) {
            int time = Math.max(0, current - amount);
            setProstatitis(time);

            if (time == 0 && this instanceof Player entity) {
                entity.removeEffect(JREffects.Companion.getPROSTATITIS_EFFECT());
                if (entity instanceof Player plr4) plr4.sendSystemMessage(Component.nullToEmpty("§a你的前列腺不再疼痛了。"));
            }
        }
    }


    // ----------------------------- COMMON -----------------------------
    default void setExcretion(int time){}
    default int getExcretion(){
        return 0;
    }
    default void updateExcretion() {
        if (getExcretion() > 0){
            setExcretion(getExcretion()+1);
        }
    }

    default void setUrination(int time){}
    default int getUrination(){
        return 0;
    }
    default void updateUrination() {
        if (getUrination() >= 0){
            setUrination(getUrination()+1);
        }
    }
    default void setUrinaryIncontinence(int time){}
    default int getUrinaryIncontinence(){
        return 0;
    }

    default void setAmputated(boolean amputated){}
    default boolean isAmputated(){return false;}

    // ----------------------------- URETHRITIS (尿道炎) -----------------------------
    default void setUrethritis(int time){}
    default int getUrethritis(){
        return 0;
    }
    default void updateUrethritis() {
        if (getUrethritis() > 0){
            // 熬夜导致免疫力下降，炎症进展加倍
            int inc = getFatigue() > FATIGUE_STAGE_3 ? 2 : 1;
            setUrethritis(getUrethritis()+inc);
        }
    }

    // ----------------------------- HEMORRHOIDS (痔疮) -----------------------------
    default void setHemorrhoids(int time){}
    default int getHemorrhoids(){
        return 0;
    }

    // ----------------------------- ASCARIS (蛔虫感染 & 体内共生寄宿) -----------------------------
    default void setAscaris(int time){}
    default int getAscaris(){
        return 0;
    }
    default CompoundTag getHostedAscarisNbt() {
        return null;
    }
    default void setHostedAscarisNbt(CompoundTag tag) {}
    default boolean hasHostedAscaris() {
        CompoundTag tag = getHostedAscarisNbt();
        return tag != null && !tag.isEmpty();
    }
    default void setHasHostedAscaris(boolean hosted) {}
    static void ascarisTick(LivingEntity entity) {
        org.cneko.justarod.ascaris.AscarisInfectionController.tickPlayer(entity);
    }

    // ----------------------------- PARONYCHIA (甲沟炎) -----------------------------
    default void setParonychia(int time){}
    default int getParonychia(){ return 0; }
    default void updateParonychia() {
        if (getParonychia() > 0){
            // 熬夜导致免疫力下降，炎症进展加倍
            int inc = getFatigue() > FATIGUE_STAGE_3 ? 2 : 1;
            setParonychia(getParonychia()+inc);
        }
    }
    default void setNailRemoved(boolean removed){}
    default boolean isNailRemoved(){ return false; }
    default void setNailRegrowTime(int time){}
    default int getNailRegrowTime(){ return 0; }

    // 阶段阈值 (tick)
    int PARONYCHIA_STAGE_1 = 20 * 60 * 20 * 2;  // 2天 红肿期
    int PARONYCHIA_STAGE_2 = 20 * 60 * 20 * 5;  // 5天 化脓期
    int PARONYCHIA_STAGE_3 = 20 * 60 * 20 * 8;  // 8天 严重感染
    int PARONYCHIA_STAGE_4 = 20 * 60 * 20 * 12; // 12天 危险期

    /**
     * 🔥 戏剧性核心："磕到"甲沟炎
     * 在受到物理伤害/撞击时调用，触发撕心裂肺的剧痛
     * @param cause 触发原因，用于消息提示
     * @return 是否成功触发"磕到"
     */
    default boolean triggerParonychiaBump(String cause) {
        if (getParonychia() <= 0) return false;
        if (!(this instanceof Player entity)) return false;

        int stage = getParonychia();
        float damage;
        String message;
        int blindDuration;

        if (stage < PARONYCHIA_STAGE_1) {
            damage = 1.0f;
            message = "啊！你不小心碰到了发炎的脚趾...";
            blindDuration = 20 * 2;
        } else if (stage < PARONYCHIA_STAGE_2) {
            damage = 3.0f;
            message = "啊啊——！肿胀的趾头被狠狠撞了一下，脓液在皮肤下剧烈涌动！";
            blindDuration = 20 * 5;
        } else if (stage < PARONYCHIA_STAGE_3) {
            damage = 5.0f;
            message = "你眼前一黑——感染的脚趾撞到了东西，撕心裂肺的剧痛让你几乎晕厥！";
            blindDuration = 20 * 8;
        } else {
            damage = 8.0f;
            message = "咔嚓...你听到了一声轻微的脆响。低头一看，松动的趾甲彻底脱落了，血和脓混合着流了出来...";
            blindDuration = 20 * 10;
            // 趾甲脱落！
            setNailRemoved(true);
            setNailRegrowTime(0); // 启动再生计时
            setParonychia(getParonychia() / 2); // 感染部分引流
        }

        // 使用自定义伤害类型——死亡提示词："666，磕到甲沟炎了"
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl101) { entity.hurtServer(sl101, JRDamageTypes.paronychia(entity), damage); }
        // 痛到失明（眼泪模糊视线）
        entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindDuration, 0));
        // 抱着脚跳（剧痛导致的行动障碍）
        entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 15, 2));
        // 痛到虚脱
        entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 10, 1));
        // 痛到想吐
        entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 5, 0));
        if (entity instanceof Player plr5) plr5.sendSystemMessage(Component.nullToEmpty("§c" + message + " (" + cause + ")"));

        return true;
    }

    /**
     * 轻症自愈判定 & "磕到"概率外露
     * @return 当前阶段"磕到"的触发概率（1/N的N），-1表示无甲沟炎
     */
    default int getParonychiaBumpChance() {
        int p = getParonychia();
        if (p <= 0) return -1;
        if (p < PARONYCHIA_STAGE_1) return 500;
        if (p < PARONYCHIA_STAGE_2) return 100;
        if (p < PARONYCHIA_STAGE_3) return 20;
        return 5;
    }

    /**
     * 🔪 切开引流
     * 使用剪刀切开脓包，剧痛但能大幅减少病程
     */
    default void drainParonychiaAbscess() {
        if (getParonychia() <= 0) return;
        if (!(this instanceof Player entity)) return;

        int current = getParonychia();
        int reduction = current / 2; // 减少一半病程
        float damage = current < PARONYCHIA_STAGE_2 ? 2.0f : 4.0f;

        if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl4) {
            entity.hurtServer(sl4, entity.damageSources().generic(), damage);
        }
        setParonychia(Math.max(0, current - reduction));
        entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 5, 1));
        if (entity instanceof Player plr6) plr6.sendSystemMessage(Component.nullToEmpty("§e你用剪刀切开了肿胀的脓包...剧痛中混合着一种奇异的解脱感，脓液缓缓流出。"));

        // 排出脓液弄脏地面/胖次
        ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
        if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
            JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
            if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);
                if (entity instanceof Player plr7) plr7.sendSystemMessage(Component.nullToEmpty("§c脓液弄脏了胖次..."));
            }
        }

        if (getParonychia() <= 0) {
            if (entity instanceof Player plr8) plr8.sendSystemMessage(Component.nullToEmpty("§a甲沟炎的感染终于被清除了！"));
        }
    }

    /**
     * 🏥 拔甲手术
     * 彻底移除感染的趾甲，一了百了但极其痛苦
     */
    default void removeNail() {
        if (getParonychia() <= 0 && !isNailRemoved()) return;
        if (!(this instanceof Player entity)) return;

        boolean alreadyMissing = isNailRemoved();

        // 巨大的手术痛苦
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl102) { entity.hurtServer(sl102, entity.damageSources().generic(), alreadyMissing ? 2.0f : 8.0f); }
        // 清除感染
        setParonychia(0);
        // 移除趾甲
        setNailRemoved(true);
        setNailRegrowTime(0); // 立即开始再生计时

        if (alreadyMissing) {
            if (entity instanceof Player plr9) plr9.sendSystemMessage(Component.nullToEmpty("§e趾甲已经不在了...你只能等待它慢慢长出来。"));
        } else {
            if (entity instanceof Player plr10) plr10.sendSystemMessage(Component.nullToEmpty("§4眼一闭心一横，你把那颗折磨你许久的趾甲拔了下来！混合着血和脓液的趾甲落在了地上..."));
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 3, 0));
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 20, 2));
            // 掉落一个"奇怪的趾甲"物品
            org.cneko.justarod.JRUtilKt.spawnItemAtLocation(entity, JRItems.Companion.getMOLE());
        }
    }

    // 手动排便时调用此方法检测是否疼痛
    default void doDefecationPain() {
        if (this instanceof Player entity && getHemorrhoids() > 20 * 60 * 20 * 2) { // 严重程度超过2天
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl5) {
                entity.hurtServer(sl5, entity.damageSources().generic(), 2.0f);
            }
            if (entity instanceof Player plr11) plr11.sendSystemMessage(Component.nullToEmpty("§c肛门像撕裂一样疼痛..."));
            // 严重的会有流血效果（缓慢+虚弱）
            if (getHemorrhoids() > 20 * 60 * 20 * 5) {
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 10, 0));
            }
        }
    }

    // ----------------- 雌转雄机制 (Protogyny) -----------------

    // 变性总时长：5分钟 (6000 ticks)
    int PROTOGYNY_TOTAL_DURATION = 20 * 60 * 5;
    // 雄性特征发育时间点：3分钟 (3600 ticks)
    int PROTOGYNY_MALE_DEVELOP_TIME = 20 * 60 * 3;

    /**
     * 该实体是否开启了“雌转雄”能力的开关
     */
    default void setProtogynyEnabled(boolean enabled) {}
    default boolean isProtogynyEnabled() {
        return false;
    }

    /**
     * 是否正在经历变性过程
     */
    default void setUndergoingProtogyny(boolean undergoing) {}
    default boolean isUndergoingProtogyny() {
        return false;
    }

    /**
     * 变性进度 (Tick)
     */
    default void setProtogynyProgress(int progress) {}
    default int getProtogynyProgress() {
        return 0;
    }

    /**
     * 触发变性的体型阈值
     * 默认设定：体型大于 1.2 倍标准大小时尝试触发
     */
    default double getProtogynyScaleThreshold() {
        return 1.2;
    }


    // ----------------- 孤雌生殖 ------------------------------
    default void setParthenogenesisVariance(float variance) {}
    default float getParthenogenesisVariance() {
        return 0.0f;
    }
    private void applyAttributeVariance(LivingEntity entity, Holder<Attribute> attribute, float variance) {
        var instance = entity.getAttribute(attribute);
        if (instance != null) {
            double base = instance.getBaseValue();
            // 生成 -1.0 到 1.0 之间的随机数
            double randomFactor = entity.getRandom().nextDouble() * 2.0 - 1.0;
            // 计算倍率：例如 variance=0.1, random=-0.5 => multiplier = 1.0 + (-0.05) = 0.95
            double multiplier = 1.0 + (randomFactor * variance);
            instance.setBaseValue(base * multiplier);
        }
    }

    // ----------------- 激素系统 (Hormones) -----------------
    Identifier TESTOSTERONE_ID = Identifier.fromNamespaceAndPath(Justarod.MODID,"testosterone");
    Identifier ESTROGEN_ID = Identifier.fromNamespaceAndPath(Justarod.MODID,"estrogen");

    // 卵巢时钟：14个Minecraft天 (14 * 24000 = 336000 ticks)
    int CYCLE_TOTAL_TICKS = 14 * 24000;
    default void setOvarianClock(int ticks) {}
    default int getOvarianClock() { return 0; }

    // 子宫内膜厚度 (0.0 ~ 100.0)
    default void setUterineThickness(float value) {}
    default float getUterineThickness() { return 0.0f; }

    // 当前周期状态缓存
    default void setCurrentCycle(MenstruationCycle cycle) {}
    default MenstruationCycle getCurrentCycle() { return MenstruationCycle.NONE; }

    // --- 内源激素 (身体产生的) ---
    default void setEndoE2(float value) {} // 雌二醇 (pg/mL)
    default float getEndoE2() { return 0.0f; }
    default void setEndoP(float value) {}  // 孕酮 (ng/mL)
    default float getEndoP() { return 0.0f; }
    default void setEndoT(float value) {}  // 睾酮 (ng/mL)
    default float getEndoT() { return 0.0f; }

    // --- 外源激素 (吃药/注射获得的) ---
    default void setExoE2(float value) {}
    default float getExoE2() { return 0.0f; }
    default void setExoP(float value) {}
    default float getExoP() { return 0.0f; }
    default void setExoT(float value) {}
    default float getExoT() { return 0.0f; }

    // --- 获取总激素 (内源 + 外源) ---
    default float getTotalE2() { return getEndoE2() + getExoE2(); }
    default float getTotalP() { return getEndoP() + getExoP(); }
    default float getTotalT() { return getEndoT() + getExoT(); }

    // 对外兼容的老接口
    default float getEstrogen() { return getTotalE2(); }
    default float getProgesterone() { return getTotalP(); }
    default float getTestosterone() { return getTotalT(); }
    default MenstruationCycle getMenstruationCycle() { return getCurrentCycle(); }

    // ----------------- 泌乳系统 (Lactation) -----------------
    default void setMilk(float amount) {}
    default float getMilk() { return 0.0f; }
    default float getMaxMilk() { return 1000.0f; } // 默认最大储奶量

    default void setMastitis(int time) {} // 乳腺炎病程
    default int getMastitis() { return 0; }

    default void setLactationStimulation(int time) {} // 泌乳刺激度（频繁吸吮会增加此值，导致非孕期产奶）
    default int getLactationStimulation() { return 0; }

    /**
     * 排空乳汁 (被吸吮/挤奶)
     * @param amount 尝试吸出的量
     * @return 实际吸出的量
     */
    default float extractMilk(float amount) {
        float currentMilk = getMilk();
        if (currentMilk <= 0) return 0.0f;

        float extracted = Math.min(currentMilk, amount);
        setMilk(currentMilk - extracted);

        // 增加泌乳刺激度 (越吸越多)
        setLactationStimulation(getLactationStimulation() + 20 * 10); // 增加10s的刺激度

        if (this instanceof Player entity) {
            // 如释重负的反馈
            if (getMastitis() > 0) {
                setMastitis(0); // 排空后乳腺炎瞬间缓解
                if (entity instanceof Player plr12) plr12.sendSystemMessage(Component.nullToEmpty("§a淤积的乳汁被排空，胸部的胀痛感消失了..."));
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 5, 0));
            }
            // 移除胀奶导致的缓慢和虚弱
            entity.removeEffect(MobEffects.SLOWNESS);
            entity.removeEffect(MobEffects.WEAKNESS);
        }
        return extracted;
    }


    /**
     * 强制转为雄性
     * 效果：清除女性器官/病症，获得男性特征。
     * 属性判定：如果之前不是男性，属性提升。
     */
    default void forceToMale() {
        boolean wasMale = this.isMale();
        boolean isEntity = this instanceof LivingEntity;

        // 1. 属性变更判定：之前不属于男性 -> 属性上升
        if (isEntity && !wasMale) {
            applySexChangeAttributeModifier((LivingEntity) this, true);
        }

        // 2. 性别设定
        this.setMale(true);
        this.setFemale(false);

        // 3. 移除女性器官与状态
        this.setHasUterus(false);
        this.setHasHymen(false);
        this.setImperforateHymen(false);

        // 4. 重置/赋予男性器官
        this.setOrchiectomy(false); // 恢复睾丸（如果有切除）
        // 前列腺炎归零，代表健康的前列腺
        this.setProstatitis(0);
    }

    /**
     * 强制转为雌性
     * 效果：清除男性器官/病症，获得女性特征。
     * 属性判定：如果之前不是女性，属性下降。
     */
    default void forceToFemale() {
        boolean wasFemale = this.isFemale();
        boolean isEntity = this instanceof LivingEntity;

        // 1. 属性变更判定：之前不属于女性 -> 属性下降
        if (isEntity && !wasFemale) {
            applySexChangeAttributeModifier((LivingEntity) this, false);
        }

        // 2. 性别设定
        this.setMale(false);
        this.setFemale(true);

        // 3. 赋予女性器官
        this.setHasUterus(true);
        // 默认给予完整的处女膜，除非是强制转换通常意味着重塑
        this.setHasHymen(true);
        this.setImperforateHymen(false); // 默认为健康状态

        // 4. 移除男性状态
        this.setProstatitis(0);
        this.setOrchiectomy(true); // 概念上移除睾丸（虽然isMale=false已经屏蔽了逻辑）
    }

    /**
     * 强制转为双性 (扶她/雌雄同体)
     * 效果：同时拥有男性和女性的性征和器官。
     * 属性判定：属于男性 -> 下降；属于女性 -> 上升。
     */
    default void forceToMaleAndFemale() {
        boolean wasMale = this.isMale();
        boolean wasFemale = this.isFemale();
        boolean isEntity = this instanceof LivingEntity;

        // 1. 属性变更判定
        if (isEntity) {
            if (wasMale && !wasFemale) {
                // 属于纯男性 -> 下降
                applySexChangeAttributeModifier((LivingEntity) this, false);
            } else if (!wasMale && wasFemale) {
                // 属于纯女性 -> 上升
                applySexChangeAttributeModifier((LivingEntity) this, true);
            }
            // 既是男又是女，或者都不是 -> 属性不变
        }

        // 2. 性别设定
        this.setMale(true);
        this.setFemale(true);

        // 3. 赋予全套器官
        this.setHasUterus(true);
        if (!this.hasHymen()) this.setHasHymen(true); // 如果没有就给一个
        this.setOrchiectomy(false); // 有睾丸
    }

    /**
     * 强制转为无性别
     * 效果：清除所有性征和器官。
     * 属性判定：属于男性 -> 下降；属于女性 -> 上升。
     */
    default void forceToNoSex() {
        boolean wasMale = this.isMale();
        boolean wasFemale = this.isFemale();
        boolean isEntity = this instanceof LivingEntity;

        // 1. 属性变更判定 (同双性逻辑)
        if (isEntity) {
            if (wasMale && !wasFemale) {
                // 属于纯男性 -> 下降
                applySexChangeAttributeModifier((LivingEntity) this, false);
            } else if (!wasMale && wasFemale) {
                // 属于纯女性 -> 上升
                applySexChangeAttributeModifier((LivingEntity) this, true);
            }
        }

        // 2. 性别设定
        this.setMale(false);
        this.setFemale(false);

        // 3. 清除所有器官和状态
        this.setHasUterus(false);
        this.setHasHymen(false);
        this.setOrchiectomy(true); // 移除
    }

    /**
     * 内部辅助方法：处理属性的提升与下降
     * 提升：生命上限 +4.0 (2心)，攻击力 +1.0
     * 下降：生命上限 -4.0 (2心)，攻击力 -1.0
     */
    private void applySexChangeAttributeModifier(LivingEntity entity, boolean isBonus) {
        // 修改生命上限
        var healthAttr = entity.getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr != null) {
            double currentBase = healthAttr.getBaseValue();
            double modifier = isBonus ? 4.0 : -4.0;
            double newValue = Math.max(1.0, currentBase + modifier); // 此时防止生命值归零
            healthAttr.setBaseValue(newValue);

            // 如果是扣血，需要同步更新当前血量，防止当前血量 > 上限
            if (!isBonus && entity.getHealth() > newValue) {
                entity.setHealth((float) newValue);
            }
        }

        // 修改攻击力
        var attackAttr = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackAttr != null) {
            double currentBase = attackAttr.getBaseValue();
            double modifier = isBonus ? 1.0 : -1.0;
            // 攻击力最低为 0.5
            attackAttr.setBaseValue(Math.max(0.5, currentBase + modifier));
        }
    }

    // ----------------- 白内障 (Cataract) -----------------

    // 严重程度阈值 (Tick)
    int CATARACT_STAGE_1 = 20 * 60 * 20 * 2; // 2天：初期
    int CATARACT_STAGE_2 = 20 * 60 * 20 * 5; // 5天：中期（开始畏光）
    int CATARACT_STAGE_3 = 20 * 60 * 20 * 10; // 10天：晚期（严重白翳）

    default void setCataract(int ticks) {}
    default int getCataract() { return 0; }

    // 手术治疗白内障（换晶状体）
    default void cureCataract() {
        setCataract(0);
        if (this instanceof Player entity) {
            if (entity instanceof Player plr13) plr13.sendSystemMessage(Component.nullToEmpty("§a手术成功，眼前变得清晰了！"));
            // 手术后眼睛敏感，给予短时间畏光（失明/夜视闪烁）
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 5, 0));
        }
    }

    // ----------------- 熬夜与疲劳 (Stay Up Late / Fatigue) -----------------

    // 疲劳程度阈值 (Tick)。一个 vanilla 夜晚约 10000 tick，即熬一个通宵会跨过 STAGE_2
    int FATIGUE_STAGE_1 = 20 * 60 * 4;  // 约4分钟：轻度疲劳（半夜没睡）
    int FATIGUE_STAGE_2 = 20 * 60 * 8;  // 约8分钟：中度疲劳（一整夜没睡）
    int FATIGUE_STAGE_3 = 20 * 60 * 16; // 约16分钟：重度熬夜（连着两夜）
    int FATIGUE_STAGE_4 = 20 * 60 * 28; // 约28分钟：极限疲劳（连续三夜以上）
    int FATIGUE_CAP     = 20 * 60 * 36; // 疲劳值上限

    default void setFatigue(int fatigue) {}
    default int getFatigue() { return 0; }

    /** 回光返照的结束时刻（游戏时间 tick）。瞬态状态，不持久化 */
    default void setLucidSpellUntil(int dayTimeTicks) {}
    default int getLucidSpellUntil() { return 0; }

    /** 当前疲劳等级：0=清醒 1=轻度 2=中度 3=重度 4=极限 */
    static int fatigueStage(int fatigue) {
        if (fatigue >= FATIGUE_STAGE_4) return 4;
        if (fatigue >= FATIGUE_STAGE_3) return 3;
        if (fatigue >= FATIGUE_STAGE_2) return 2;
        if (fatigue >= FATIGUE_STAGE_1) return 1;
        return 0;
    }

    /**
     * 疲劳导致的手抖：远程武器（弓/弩/雪球等所有弹射物）的额外散布。
     * 原版满弦弓的基础散布只有 1.0，熬夜到极限时手能抖出 12.0 的散布。
     */
    static float rangedSpreadBonus(int fatigueStage) {
        return switch (fatigueStage) {
            case 2 -> 3.0f;
            case 3 -> 7.0f;
            case 4 -> 12.0f;
            default -> 0.0f;
        };
    }

    /**
     * 熬夜 Tick：夜间清醒积累疲劳，睡觉恢复；过劳会有各种症状甚至走着走着睡着。
     * 仅在 fatigue.enabled 开启时生效。
     */
    static <T extends LivingEntity & Pregnant> void stayUpLateTick(T entity) {
        if (!JRConfig.isStayUpLateEnabled()) return;
        Level world = entity.level();
        int oldStage = fatigueStage(entity.getFatigue());

        if (entity.isSleeping()) {
            // 睡觉时快速恢复（完整的一夜由 SleepEvents 醒来时直接清零）
            int current = entity.getFatigue();
            if (current > 0) {
                entity.setFatigue(Math.max(0, current - 40));
            }
            return;
        }

        // 是否处于"该睡觉而没睡觉"的状态：主世界看昼夜，无昼夜的维度（下界/末地）视为一直熬夜
        // 26.x：DimensionType#natural 与 Level#isNight 移除，改用时钟判断
        boolean nightTime = !world.dimensionType().hasFixedTime()
                ? (world.getOverworldClockTime() % 24000L >= 13000L && world.getOverworldClockTime() % 24000L <= 23000L)
                : true;

        if (nightTime) {
            int stageNow = fatigueStage(entity.getFatigue());
            boolean lucid = world.getOverworldClockTime() < entity.getLucidSpellUntil();

            // 昼夜节律：困意不是均匀的，午夜前后最难熬
            int gain = circadianGain(world);
            // 孕妇更容易累
            if (entity.isFemale() && entity.isPregnant()) {
                gain += Math.max(0, JRConfig.getPregnantFatigueMultiplier() - 1);
            }
            // 猫娘是夜行性动物：夜里反而精神（toNeko 联动）
            if (entity instanceof INeko neko && neko.isNeko()) {
                gain = Math.max(1, gain / 2);
            }
            // 强壮效果（肾宝）提神：概率性抵消本次积累
            var strongHolder = JREffects.Companion.getSTRONG_EFFECT();
            if (gain > 0 && entity.hasEffect(strongHolder) && entity.getRandom().nextInt(2) == 0) {
                gain--;
            }
            // 回光返照期间积累×3——虚假的清醒是要还的
            if (lucid) {
                gain *= 3;
            }
            if (gain > 0) {
                accumulateFatigue(entity, gain);
            }

            // 回光返照判定：深夜时段、重度以上疲劳，偶尔突然"清醒"
            long tod = world.getOverworldClockTime() % 24000L;
            if (!lucid && stageNow >= 3 && tod >= 17000 && tod < 21000
                    && entity.getRandom().nextInt(3600) == 0) {
                entity.setLucidSpellUntil((int) (world.getOverworldClockTime() + 20 * 30));
                if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendSystemMessage(Component.nullToEmpty("§b奇怪……突然一点都不困了？！（回光返照）"));
                    sp.sendSystemMessage(Component.nullToEmpty("§8（但这只是大脑在透支最后的精力……）"));
                }
            }
        } else {
            // 白天清醒：极缓慢的自然恢复
            int current = entity.getFatigue();
            if (current > 0 && entity.getRandom().nextInt(50) == 0) {
                entity.setFatigue(current - 1);
            }
        }

        applyFatigueSymptoms(entity);

        int newStage = fatigueStage(entity.getFatigue());
        // 升级提示 & 成就触发
        if (newStage > oldStage && newStage >= 1) {
            notifyStageUp(entity, newStage);
        }
    }

    /** 积累疲劳并处理上限 */
    private static <T extends LivingEntity & Pregnant> void accumulateFatigue(T entity, int gain) {
        int current = entity.getFatigue();
        if (current >= FATIGUE_CAP) return;
        entity.setFatigue(Math.min(FATIGUE_CAP, current + gain));
    }

    /**
     * 昼夜节律：困意随时刻波动。
     * 游戏时间 18000 前后是午夜，最难熬（积累×2）；刚入夜和凌晨次之；白天不调用此方法。
     */
    private static int circadianGain(Level world) {
        long t = world.getOverworldClockTime() % 24000L;
        if (world.dimensionType().hasFixedTime()) return 1;      // 无昼夜维度
        if (t >= 16000 && t < 19000) return 2;               // 午夜前后：最难熬
        return 1;                                            // 入夜/凌晨/黎明前
    }

    /** 阶段提升时的提示与成就 */
    private static <T extends LivingEntity & Pregnant> void notifyStageUp(T entity, int stage) {
        if (!(entity instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        switch (stage) {
            case 1 -> sp.sendSystemMessage(Component.nullToEmpty("§7你打了个长长的哈欠，有点困了……（轻度疲劳）"));
            case 2 -> sp.sendSystemMessage(Component.nullToEmpty("§e眼皮越来越重，注意力开始涣散了……（中度疲劳）"));
            case 3 -> sp.sendSystemMessage(Component.nullToEmpty("§c你已经很久没有睡觉了，身体开始发出警告！（重度疲劳）"));
            case 4 -> {
                sp.sendSystemMessage(Component.nullToEmpty("§4眼前阵阵发黑，再不睡觉就要猝倒了！！（极度疲劳）"));
                org.cneko.justarod.JRCriteria.NIGHT_OWL_CRITERION.trigger(sp);
            }
        }
    }

    /** 按疲劳等级施加症状效果（微睡、虚弱等），每 tick 调用 */
    static <T extends LivingEntity & Pregnant> void applyFatigueSymptoms(T entity) {
        int stage = fatigueStage(entity.getFatigue());
        if (stage <= 0) return;
        Level world = entity.level();

        // 回光返照期间：虚假的清醒，压制一切困倦症状
        if (world.getOverworldClockTime() < entity.getLucidSpellUntil()) return;

        var fatigueHolder = JREffects.Companion.getFATIGUE_EFFECT();
        // 常驻疲劳效果（短时长持续刷新，等级随阶段加深）
        if (entity.getRandom().nextInt(20) == 0) {
            entity.addEffect(new MobEffectInstance(fatigueHolder, 20 * 6, stage - 1, false, false, true));
        }

        // --- 夜宵：熬夜饿得特别快（真实到令人发指） ---
        if (entity instanceof Player player) {
            if (player.getFoodData().getFoodLevel() > 0) {
                player.getFoodData().addExhaustion(stage >= 4 ? 0.008f : 0.004f);
            }
            if (player.getRandom().nextInt(4800) == 0) {
                player.sendSystemMessage(Component.nullToEmpty("§7肚子咕咕叫了……好想吃夜宵啊……"));
            }
        }

        // --- 中度及以上：偶尔的困倦表现 ---
        if (stage >= 2 && entity.getRandom().nextInt(600) == 0) {
            entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 8, 0));
            if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendSystemMessage(Component.nullToEmpty("§7困得手都抬不起来了……"));
            }
        }

        // --- 中度及以上：手脚冰凉（末梢循环变差），有子宫的还会加重宫寒 ---
        if (stage >= 2 && entity.getRandom().nextInt(1800) == 0) {
            boolean warm = world.getBlockStatesIfLoaded(entity.getBoundingBox().inflate(2.0)).anyMatch(state ->
                    state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.LAVA) ||
                            state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.MAGMA_BLOCK));
            if (!warm) {
                if (entity instanceof Player plr14) plr14.sendSystemMessage(Component.nullToEmpty("§b感觉手脚冰凉，怎么都暖不起来……"));
                entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 5, 0));
                if (entity.hasUterus()) {
                    entity.setUterineCold(entity.getUterineCold() + 20 * 30); // 宫寒推进30秒
                }
            }
        }

        // --- 重度及以上：反胃、眼前发黑、微睡风险、心悸 ---
        if (stage >= 3) {
            if (entity.getRandom().nextInt(1200) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 8, 0));
            }
            if (entity.getRandom().nextInt(1600) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 3, 0));
                if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendSystemMessage(Component.nullToEmpty("§8你的眼前一黑……"));
                }
            }
            // 心悸：极限时越来越频繁，是猝死的前兆
            if (entity.getRandom().nextInt(stage >= 4 ? 900 : 2400) == 0) {
                entity.playSound(net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 1.2f, 1f);
                if (stage >= 4) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl103) { entity.hurtServer(sl103, entity.damageSources().magic(), 0.5f); }
                    if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                        sp.sendSystemMessage(Component.nullToEmpty("§c心脏狂跳，胸口发闷……这是危险的信号！"));
                    }
                } else if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendSystemMessage(Component.nullToEmpty("§7心跳莫名加快了几拍……"));
                }
            }
            // 幻觉：极度疲惫的大脑会听见各种不存在的东西
            long todN = world.getOverworldClockTime() % 24000L;
            if (world.dimensionType().hasFixedTime() || (todN >= 13000L && todN <= 23000L)) {
                int interval = (stage >= 4) ? 1500 : 3000;
                if (entity.getRandom().nextInt(interval) == 0) {
                    playHallucination(entity);
                }
                // 真正的幻影：极少数时候，那不是幻觉
                if (entity.getRandom().nextInt(9000) == 0) {
                    // 26.x：create 需要 EntitySpawnReason
                    Phantom phantom = EntityType.PHANTOM.create(world, EntitySpawnReason.EVENT);
                    if (phantom != null) {
                        double angle = entity.getRandom().nextDouble() * Math.PI * 2;
                        // 26.x：moveTo(x,y,z,yaw,pitch) 移除
                        phantom.setPos(entity.getX() + Math.cos(angle) * 8, entity.getY() + 14, entity.getZ() + Math.sin(angle) * 8);
                        world.addFreshEntity(phantom);
                    }
                    if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                        sp.sendSystemMessage(Component.nullToEmpty("§5极度的疲惫让你出现了幻觉……又或者，那不是幻觉？"));
                    }
                }
            }
            // 月经紊乱：内分泌失调最直接的表现
            if (entity.isFemale() && entity.hasUterus() && entity.getRandom().nextInt(24000) == 0) {
                int direction = entity.getRandom().nextBoolean() ? 1 : -1;
                int delta = direction * (6000 + entity.getRandom().nextInt(12000)); // ±0.25~0.75 个周期日
                entity.setOvarianClock(Math.max(0, entity.getOvarianClock() + delta));
                if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendSystemMessage(Component.nullToEmpty("§d最近总是熬夜，感觉生理期要乱了……"));
                }
            }
            // 微睡判定：每隔一小段时间掷一次骰子
            int interval = (stage >= 4) ? 300 : 600;
            if (entity.getRandom().nextInt(interval) == 0
                    && entity.getRandom().nextFloat() < JRConfig.getMicrosleepChance()) {
                microsleep(entity);
            }
            // 孕期过劳并发症：小概率流产（与黄体破裂致流产同款逻辑）
            if (entity.isPregnant() && entity.getRandom().nextInt(24000) == 0) {
                if (entity instanceof Player plr15) plr15.sendSystemMessage(Component.nullToEmpty("§c过度疲劳让腹中的孩子遇到了危险……"));
                entity.miscarry();
            }
        }
    }

    /** 微睡：走着走着突然睡着（复用晕倒效果的睡眠姿势）。极限疲劳时可能直接猝死 */
    private static <T extends LivingEntity & Pregnant> void microsleep(T entity) {
        // 猝死判定：连续熬到极限还硬撑，心脏可能会骤停
        if (fatigueStage(entity.getFatigue()) >= 4
                && entity.getRandom().nextFloat() < JRConfig.getSuddenDeathChance()) {
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl104) { entity.hurtServer(sl104, JRDamageTypes.of(entity.level(), JRDamageTypes.SLEEP_DEPRIVATION), 1000.0f); }
            return;
        }
        var faintHolder = JREffects.Companion.getFAINT_EFFECT();
        entity.addEffect(new MobEffectInstance(faintHolder, 100, 0, false, false, true));
        if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.sendSystemMessage(Component.nullToEmpty("§d你困得眼睛都睁不开了，原地睡了过去……（微睡）"));
        }
    }

    // ----------------- 疲劳幻觉：声音库 -----------------
    // 动物、怪物、环境……困到极点时大脑什么都能给你编出来。声音与提示一一对应
    // 26.x：WOLF_GROWL/CAT_AMBIENT/COW_AMBIENT 随生物音效变体系统移除；
    // 环境音保留，狼/猫/牛的叫声用相近的现存音效代替，统一以 Holder<SoundEvent> 存储。
    @SuppressWarnings("unchecked")
    net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>[] FATIGUE_HALLUCINATION_SOUNDS = new net.minecraft.core.Holder[]{
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.WOLF_SHAKE),      // 狼的抖毛声（咆哮音效已移除）
            net.minecraft.sounds.SoundEvents.CAT_PURR_BABY,                     // 猫叫（猫叫已改为变体音效）
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.COW_MILK), // 牛叫（牛叫已改为变体音效）
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.SHEEP_AMBIENT),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.SPIDER_AMBIENT),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.ZOMBIE_AMBIENT),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.SKELETON_AMBIENT),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.ENDERMAN_AMBIENT),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.CHEST_OPEN),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.GRAVEL_STEP),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.BAT_TAKEOFF),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.PHANTOM_FLAP),
            net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.CREEPER_PRIMED)
    };

    String[] FATIGUE_HALLUCINATION_MESSAGES = {
            "§8你听到不远处传来低沉的咆哮……可这里哪来的狼？",
            "§8喵……？好像有猫在叫，又好像没有。",
            "§8远处似乎有牛在哞哞叫。",
            "§8咩——迷迷糊糊好像听到了羊叫（你在数羊吗？）",
            "§8窸窸窣窣……像是什么东西在地上爬。",
            "§8呃啊啊……是僵尸吗？！还是幻听？",
            "§8咔啦咔啦……骨头碰撞的声音。",
            "§8一阵扭曲的低语从耳边掠过……",
            "§8咔哒——好像有门被打开了。家里进人了？",
            "§8窸窸窣窣……有什么东西翻动了箱子。",
            "§8身后传来了脚步声。",
            "§8扑棱棱——！蝙蝠？还是别的什么？",
            "§8扑棱棱——头顶好像有什么东西飞过……",
            "嘶嘶嘶——！你猛地回头，身后空无一物。"
    };

    /**
     * 播放一次疲劳幻听：声音从玩家"身后"随机距离处传来，带随机音调偏移。
     */
    private static <T extends LivingEntity & Pregnant> void playHallucination(T entity) {
        int i = entity.getRandom().nextInt(FATIGUE_HALLUCINATION_SOUNDS.length);
        net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound = FATIGUE_HALLUCINATION_SOUNDS[i];
        String message = FATIGUE_HALLUCINATION_MESSAGES[i];

        // 从背后传来的声音才吓人
        double yawRad = Math.toRadians(entity.getYRot());
        double distance = 3.0 + entity.getRandom().nextDouble() * 5.0;
        double sx = entity.getX() + Math.sin(yawRad) * distance;
        double sz = entity.getZ() - Math.cos(yawRad) * distance;

        entity.level().playSound(null, sx, entity.getY(), sz, sound,
                net.minecraft.sounds.SoundSource.AMBIENT, 0.9f,
                0.85f + entity.getRandom().nextFloat() * 0.3f);

        if (entity instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.sendSystemMessage(Component.nullToEmpty(message));
        }
    }

    // ----------------------------- CORPUS LUTEUM RUPTURE (黄体破裂) -----------------------------
    default void setCorpusLuteumRupture(int time) {}
    default int getCorpusLuteumRupture() {
        return 0;
    }

    default void setSevereCorpusLuteumRupture(boolean severe) {}
    default boolean isSevereCorpusLuteumRupture() {
        return false;
    }

    /**
     * 触发黄体破裂
     * @param cause 破裂原因（用于文本提示）
     */
    default boolean ruptureCorpusLuteum(String cause) {
        if (!isFemale() || !hasUterus()) return false;

        // 只有在黄体期才容易发生黄体破裂
        if (getMenstruationCycle() != MenstruationCycle.LUTEINIZATION) return false;
        // 如果已经破裂了则不重复触发
        if (getCorpusLuteumRupture() > 0) return false;

        // 随机判定是否为重症 (例如 20% 概率是大血管破裂的重症)
        boolean severe = ((Entity)this).getRandom().nextFloat() < JRConfig.getCorpusLuteumSevereChance();
        setSevereCorpusLuteumRupture(severe);
        setCorpusLuteumRupture(20 * 60 * 3); // 启动计时器

        if (this instanceof Player entity) {
            // 瞬间的高额伤害 (重症 6点/3心，轻症 4点/2心)
            if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl105) { entity.hurtServer(sl105, entity.damageSources().generic(), severe ? 6.0f : 4.0f); }

            // 痛得无法动弹
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 15, 2));
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 15, 1));

            if (entity instanceof Player plr16) plr16.sendSystemMessage(Component.nullToEmpty("§c你的下腹部突然传来一阵撕裂般的剧痛... (" + cause + ")"));
        }
        return true;
    }

    /**
     * 手术/药物 治愈黄体破裂
     */
    default void cureCorpusLuteumRupture() {
        if (getCorpusLuteumRupture() > 0) {
            setCorpusLuteumRupture(0);
            setSevereCorpusLuteumRupture(false);
            if (this instanceof Player entity) {
                if (entity instanceof Player plr17) plr17.sendSystemMessage(Component.nullToEmpty("§a经过及时治疗，腹腔内的出血停止了。"));
                entity.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 0));
            }
        }
    }

    // ----------------- 百合 (Yuri) 系统 -----------------

    /**
     * 判断当前实体是否为百合。
     */
    default boolean isYuri() {
        return false;
    }

    /**
     * 触发百合孤雌受孕（供外部物品/交互调用）
     * @return 是否成功怀上
     */
    default boolean tryYuriPregnant() {
        if (!this.isYuri() || !this.canPregnant()) {
            return false;
        }

        // 1. 设置怀上的实体类型
        this.setChildrenType(JREntities.SEEEEEX_NEKO);

        // 2. 提高孤雌生殖的基因变异率 (0.5f 代表出生时属性有 ±50% 的随机极高浮动)
        this.setParthenogenesisVariance(0.5f);

        // 3. 调用原本的完美怀孕判定逻辑（包含破处、宫外孕判定等）
        this.tryPregnant();

        // 计算胎儿数量
        if (this instanceof Player entity) {
            int babyCount = calculateBabyCount(entity);
            this.setBabyCount(babyCount);
        }

        if (this instanceof Player entity) {
            if (entity instanceof Player plr18) plr18.sendSystemMessage(Component.nullToEmpty("§d纯洁的羁绊创造了奇迹..."));
        }
        return true;
    }




    static <T extends LivingEntity&Pregnant> void pregnantTick(T pregnant) {
        pregnant.updateBrithControlling();
        if (!pregnant.hasUterus()){
            // 清除怀孕效果（如果有的话）
            pregnant.setEctopicPregnancy(false);
            pregnant.setHydatidiformMole(false);
            pregnant.removeEffect(JREffects.Companion.getPREGNANT_EFFECT());
            return;
        }
        pregnant.updatePregnant();
        if (!pregnant.isPregnant()) {
            // 清除怀孕效果（如果有的话）
            pregnant.setEctopicPregnancy(false);
            pregnant.setHydatidiformMole(false);
            pregnant.removeEffect(JREffects.Companion.getPREGNANT_EFFECT());
        }else {
            // 设置怀孕效果
            if (!pregnant.hasEffect(JREffects.Companion.getPREGNANT_EFFECT())) {
                pregnant.addEffect(new MobEffectInstance(
                        JREffects.Companion.getPREGNANT_EFFECT(),
                        pregnant.getPregnant(),
                        0,
                        false,
                        false,
                        true
                ));
            }
            if (pregnant.isHydatidiformMole()) {
                // 1/200的概率随机掉1~3血
                if (pregnant.getRandom().nextInt(200) == 0) {
                    if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl106) { pregnant.hurtServer(sl106, pregnant.damageSources().generic(), pregnant.getRandom().nextInt(3) + 1); }
                }
                // 1/400的概率反胃
                if (pregnant.getRandom().nextInt(400) == 0) {
                    pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*20, 0));
                }
                // 1/600的概率掉落奇怪物品
                if (pregnant.getRandom().nextInt(600) == 0) {
                    org.cneko.justarod.JRUtilKt.spawnItemAtLocation(pregnant, JRItems.Companion.getMOLE());
                }
            }
            if (pregnant.isEctopicPregnancy()) {
                int time = pregnant.getPregnant();
                if (20 * 60 * 20 * 8 > time && time > 20 * 60 * 20 * 7) {
                    // 怀孕2~3天时1/1000概率掉血
                    if (pregnant.getRandom().nextInt(1000) == 0) {
                        if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl107) { pregnant.hurtServer(sl107, pregnant.damageSources().generic(), 1.0F); }
                    }
                    // 1/2000概率反胃
                    if (pregnant.getRandom().nextInt(2000) == 0) {
                        pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*10, 0));
                    }
                }else if (20 * 60 * 20 * 7 > time && time > 20 * 60 * 20 * 6){
                    // 怀孕3~4天时1/200概率掉血
                    if (pregnant.getRandom().nextInt(200) == 0) {
                        if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl108) { pregnant.hurtServer(sl108, pregnant.damageSources().generic(), 2.0F); }
                    }
                } else if (20 * 60 * 20 * 6 > time) {
                    // 怀孕4~5天时1/50概率掉血
                    if (pregnant.getRandom().nextInt(50) == 0) {
                        if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl109) { pregnant.hurtServer(sl109, pregnant.damageSources().generic(), 6.0F); }
                    }
                    // 1/400概率昏迷
                    if (pregnant.getRandom().nextInt(400) == 0) {
                        pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getFAINT_EFFECT(), 20*60, 0));
                    }
                }
            }
            if (pregnant.hasEffect(JREffects.Companion.getVAGINITIS_EFFECT()) && pregnant.getPregnant() < 20*60*20*3){
                // 阴道炎&小于3天，有几率早产
                pregnant.setPregnant(pregnant.getPregnant() + 1);
                if (pregnant.getRandom().nextInt(500) == 0) {
                    pregnant.setPregnant(0);
                    pregnant.makeBaby(true);
                }
            }
        }
    }
    
    static <T extends LivingEntity&Pregnant> void aidsTick(T pregnant) {
        if (pregnant.isImmune2Aids()) {
            // 如果免疫，且身上有AIDS计数，将其清零（治愈）
            if (pregnant.getAids() > 0) {
                pregnant.setAids(0);
                // 顺便移除已有的药水效果
                pregnant.removeEffect(JREffects.Companion.getAIDS_EFFECT());
            }
            return; // 直接返回，不执行后续 AIDS 逻辑
        }
        pregnant.updateAids();
        int aids = pregnant.getAids();
        if (aids > 0){
            // 给予效果
            pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getAIDS_EFFECT(), pregnant.getAids(), 0));
            if (aids < 20 * 60 * 20){
                // 1~2天内1/500反胃，缓慢，失明，虚弱
                if (pregnant.getRandom().nextInt(500) == 0) {
                    pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*10, 0));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*10, 0));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20*10, 0));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20*10, 0));
                }
            }
            if (aids > 20*60*20*10){
                // 大于10天后1/20随机凋零，缓慢，失明，虚弱，剧毒，反胃
                if (pregnant.getRandom().nextInt(20) == 0) {
                    pregnant.addEffect(new MobEffectInstance(MobEffects.WITHER, 20*10, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*10, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20*10, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20*10, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.POISON, 20*10, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*10, 2));
                }
            }
        }
    }

    static <T extends LivingEntity&Pregnant> void HPVTick(T pregnant) {
        if (!pregnant.isFemale()) return;
        if (!pregnant.hasUterus()){
            pregnant.setHPV(0);
            return;
        }
        pregnant.updateHPV();
        int hpv = pregnant.getHPV();
        if (20 * 60 * 20 * 3 <= hpv){
            // 设置效果
            pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getHPV_EFFECT(), hpv, 0));
        }
        if (20 * 60 * 20 * 3 <= hpv && hpv < 20 * 60 * 20 * 6){
            // 4~6天内1/40低级挖掘疲劳
            if (pregnant.getRandom().nextInt(40) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20*10, 0));
            }
        }else if (hpv >= 20 * 60 * 20 * 6 && hpv < 20 * 60 * 20 * 10){
            // 7~10天内1/80低级挖掘疲劳+掉血
            if (pregnant.getRandom().nextInt(80) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20*20, 0));
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl110) { pregnant.hurtServer(sl110, pregnant.damageSources().generic(), 1); }
            }
        }else if (hpv >= 20 * 60 * 20 * 10){
            // 10~12天内1/10高级挖掘疲劳+缓慢
            if (pregnant.getRandom().nextInt(10) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20*20, 1));
                pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*20, 1));
            }
            // 1/400晕倒
            if (pregnant.getRandom().nextInt(400) == 0) {
                pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getFAINT_EFFECT(), 20*30, 0));
            }
            // 1/40掉血
            if (pregnant.getRandom().nextInt(40) == 0) {
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl111) { pregnant.hurtServer(sl111, pregnant.damageSources().magic(), 1.0F); }
            }
            // 大于12天直接死亡
            if (hpv > 20 * 60 *20 *12){
                // 26.x：kill 需要 ServerLevel
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel slkill) {
                    pregnant.kill(slkill);
                }
            }
        }
    }

    static <T extends LivingEntity&Pregnant> void ovarianCancerTick(T pregnant){
        if (!pregnant.isFemale()) return;
        if (!pregnant.hasUterus()){
            pregnant.setOvarianCancer(0);
        }
        pregnant.updateOvarianCancer();
        int oc = pregnant.getOvarianCancer();
        if (oc <= 0){
            pregnant.removeEffect(JREffects.Companion.getOVARIAN_CANCER_EFFECT());
        }
        if (oc > 20*60*20*2){
            pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getOVARIAN_CANCER_EFFECT(), oc, 0));
        }
        if (oc >20*60*20*2 && oc <20*60*20*4){
            // 2～4天1/200出现恶心
            if (pregnant.getRandom().nextInt(200) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*30));
            }
            // 1/200扣血0.1
            if (pregnant.getRandom().nextInt(200) == 0) {
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl112) { pregnant.hurtServer(sl112, pregnant.damageSources().magic(), 0.1f); }
            }
            // 1/200挖掘疲劳
            if (pregnant.getRandom().nextInt(200) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20*30));
            }
        }else if (oc >= 20 * 60 * 20 *4){
            // 1/100恶心
            if (pregnant.getRandom().nextInt(100) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10));
            }
            // 1/2呼吸困难
            if (pregnant.getRandom().nextBoolean()) {
                int air = pregnant.getAirSupply();
                if (air > 9) {
                    pregnant.setAirSupply(air - 9);
                }
            }
        }
    }

    static <T extends LivingEntity&Pregnant> void breastCancerTick(T pregnant){
        if (!pregnant.isFemale()) return;
        pregnant.updateBreastCancer();
        int bc = pregnant.getBreastCancer();
        if (bc>20*60*20*2 && bc<20*60*20*4){
            // 1/200分泌物
            if (pregnant.getRandom().nextInt(200) == 0) {
                org.cneko.justarod.JRUtilKt.spawnItemAtLocation(pregnant, JRItems.Companion.getMOLE().getDefaultInstance());
            }
        }else if (bc>=20*60*20*4){
            // 1/100缓慢
            if (pregnant.getRandom().nextInt(100) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*30));
            }
            // 1/2呼吸困难
            if (pregnant.getRandom().nextBoolean()) {
                int air = pregnant.getAirSupply();
                if (air > 9) {
                    pregnant.setAirSupply(air - 9);
                }
            }
            // 1/100挖掘疲劳
            if (pregnant.getRandom().nextInt(100) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20*30));
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void syphilisTick(T pregnant) {
        pregnant.updateSyphilis();
        int syphilis = pregnant.getSyphilis();

        // 中期阈值（4 小时 tick 数）
        int midStage = 20 * 60 * 20 * 4;
        // 晚期阈值（8 小时 tick 数）
        int lateStage = 20 * 60 * 20 * 8;

        if (syphilis > 0){
            // 给予效果
            pregnant.addEffect(new MobEffectInstance(JREffects.Companion.getSYPHILIS_EFFECT(), syphilis, 0));
        }else {
            // 移除效果
            pregnant.removeEffect(JREffects.Companion.getSYPHILIS_EFFECT());
        }
        if (syphilis > midStage) {
            // 中期及以上：每隔一段时间轻微伤害
            if (pregnant.getRandom().nextInt(200) == 0) { // 大约每10秒触发一次
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl113) { pregnant.hurtServer(sl113, pregnant.damageSources().magic(), 1.0F); }
            }
        }

        if (syphilis > lateStage) {
            // 晚期：持续掉血
            if (pregnant.getRandom().nextInt(40) == 0) { // 每2秒掉一次
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl114) { pregnant.hurtServer(sl114, pregnant.damageSources().magic(), 1.0F); }
            }

            // 晚期并怀孕，有小概率流产
            if (pregnant.isPregnant() && pregnant.getRandom().nextInt(1000) == 0) {
                pregnant.miscarry();
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void excretionTick(T pregnant) {
        pregnant.updateExcretion();
        int excretion = pregnant.getExcretion();
        if (excretion > 20*60*20*2){
            // 开始缓慢...
            pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*10, 0, false, false, true));
            if (pregnant.getRandom().nextInt(300) == 0) {
                if (pregnant instanceof Player plrA) plrA.sendSystemMessage(MutableComponent.create(new PlainTextContents.LiteralContents("§a提示：按下")).append(Component.keybind("key.justarod.excrement"))
                        .append(Component.nullToEmpty("§a可以排便哦！")));
            }
        }
        if (excretion > 20*60*20*5){
            // 开始不适...
            if (pregnant.getRandom().nextInt(100) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*10, 0));
            }
        }
        if (excretion > 20*60*20*8){
            // 开始剧烈不适...
            if (pregnant.getRandom().nextInt(50) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20*20, 1));
            }
            if (pregnant.getRandom().nextInt(200) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20*20, 1));
            }
        }
        if (excretion > 20*60*20*12){
            // 掉血
            if (pregnant.getRandom().nextInt(100) == 0) {
                if (pregnant.level() instanceof net.minecraft.server.level.ServerLevel sl115) { pregnant.hurtServer(sl115, pregnant.damageSources().magic(), 1.0F); }
            }
            // 掉粑粑
            if (pregnant.getRandom().nextInt(200) == 0) {
                pregnant.doDefecationPain();
                // 检查是否穿着胖次
                ItemStack legStack = pregnant.getItemBySlot(EquipmentSlot.LEGS);
                boolean hasPantsu = !legStack.isEmpty() && legStack.getItem() instanceof PantsuItem;

                if (hasPantsu) {
                    // 如果有胖次，不会掉落物品，而是弄脏胖次
                    legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);

                    if (pregnant instanceof Player plr19) plr19.sendSystemMessage(Component.nullToEmpty("§c糟糕，把胖次弄脏了..."));
                    // 给予更严重的恶心/缓慢效果因为身上有脏东西
                    pregnant.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 60, 2));
                    pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 60, 2));
                } else {
                    // 没有胖次，正常掉落
                    org.cneko.justarod.JRUtilKt.spawnItemAtLocation(pregnant, JRItems.Companion.getEXCREMENT());
                }
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void urinationTick(T pregnant) {
        // 基础更新
        pregnant.updateUrination();

        // 怀孕加速产生: 基础每tick+1，孕妇有50%几率额外+1，平均速率为1.5倍
        if (pregnant.isPregnant() && pregnant.getRandom().nextBoolean()) {
            pregnant.setUrination(pregnant.getUrination() + 1);
        }

        int urination = pregnant.getUrination();
        int day = 20 * 60 * 20; // 1个Minecraft天

        // 阶段 1: 轻微尿意 (0.5天) -> 提示
        if (urination > day * 0.5) {
            // 5. 需要提示
            if (pregnant.getRandom().nextInt(300) == 0) {
                if (pregnant instanceof Player plrB) plrB.sendSystemMessage(MutableComponent.create(new PlainTextContents.LiteralContents("§e提示：按下"))
                        .append(Component.keybind("key.justarod.urinate")) // 对应按键
                        .append(Component.nullToEmpty("§e可以排尿哦！")));
            }
        }

        // 阶段 2: 憋不住了 (0.8天) -> 负面效果: 缓慢 & 跳跃降低
        if (urination > day * 0.8) {
            // 缓慢 I
            pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 10, 0, false, false, true));
            // 2. 跳跃能力降低 (JUMP_NERF)
            pregnant.addEffect(new MobEffectInstance(
                    JREffects.Companion.getJUMP_NERF_EFFECT(),
                    20 * 10,
                    0,
                    false,
                    false,
                    true
            ));
        }

        // 阶段 3: 极度憋尿 (1.2天) -> 负面效果: 强力缓慢 & 中毒
        if (urination > day * 1.2) {
            // 剧烈不适，加大缓慢等级
            if (pregnant.getRandom().nextInt(50) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 20, 1));
            }
            // 2. 只有毒效果符合尿毒症/膀胱受损的设定
            if (pregnant.getRandom().nextInt(200) == 0) {
                pregnant.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 20, 0));
            }
        }

        // 阶段 4: 失禁 (1.5天)
        if (urination > day * 1.5) {
            if (pregnant.getRandom().nextInt(100) == 0) {
                if (pregnant instanceof Player plr20) plr20.sendSystemMessage(Component.nullToEmpty("§c你失禁了..."));

                // 检查胖次
                ItemStack legStack = pregnant.getItemBySlot(EquipmentSlot.LEGS);
                if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                    // 如果还没脏，就变成湿的；如果已经脏了，保持脏的状态（假设脏优先级更高）
                    JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                    if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                        legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.WET);
                        if (pregnant instanceof Player plr21) plr21.sendSystemMessage(Component.nullToEmpty("§c胖次湿透了..."));
                    }
                }
                pregnant.addEffect(new MobEffectInstance(
                        JREffects.Companion.getSMEARY_EFFECT(),
                        20 * 60 * 5,
                        0, false, false, true
                ));

                // 排空膀胱并联动体内维度触发强力失禁冲刷！
                if (pregnant instanceof net.minecraft.server.level.ServerPlayer sp) {
                    org.cneko.justarod.body.BodyWorld.onHostUrinationStart(sp, urination, true);
                }
                pregnant.setUrination(0);
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void uterineColdTick(T entity) {
        if (!entity.hasUterus()) {
            entity.setUterineCold(0);
            return;
        }

        int currentCold = entity.getUterineCold();
        Level world = entity.level();
        net.minecraft.core.BlockPos pos = entity.blockPosition();

        // 1. 寒气积累逻辑 (每 Tick 更新)
        boolean isEnvironmentCold = false;

        // 环境判断：寒冷群系 或 水中
        if (world.getBiome(pos).value().coldEnoughToSnow(pos, world.getHeight()) || entity.isUnderWater()) {
            isEnvironmentCold = true;
            // 基础增加
            if (entity.getRandom().nextInt(2) == 0) { // 减缓一下增长速度
                currentCold++;
            }
        }
        // 胖次保暖逻辑
        if (isEnvironmentCold) {
            ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
            if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                // 如果穿着胖次，有几率抵消这次寒气增加
                if (entity.getRandom().nextInt(4) != 0) {
                    isEnvironmentCold = false; // 视为不冷
                }
            }
        }

        // 接触判断：脚下是冰、雪、雪块
        net.minecraft.world.level.block.Block blockBelow = world.getBlockState(pos.below()).getBlock();
        if (blockBelow == net.minecraft.world.level.block.Blocks.ICE ||
                blockBelow == net.minecraft.world.level.block.Blocks.PACKED_ICE ||
                blockBelow == net.minecraft.world.level.block.Blocks.BLUE_ICE ||
                blockBelow == net.minecraft.world.level.block.Blocks.SNOW_BLOCK ||
                blockBelow == net.minecraft.world.level.block.Blocks.SNOW ||
                blockBelow == net.minecraft.world.level.block.Blocks.POWDER_SNOW) {
            isEnvironmentCold = true;
            currentCold += 2; // 接触寒冷源增加更快
        }

        // 2. 暖宫/恢复逻辑
        // 搜索周围小范围是否有热源 (火、岩浆、营火)
        boolean isWarm = false;
        if (world.getBlockStatesIfLoaded(entity.getBoundingBox().inflate(2.0)).anyMatch(state ->
                state.is(net.minecraft.world.level.block.Blocks.FIRE) ||
                        state.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE) ||
                        state.is(net.minecraft.world.level.block.Blocks.LAVA) ||
                        state.is(net.minecraft.world.level.block.Blocks.CAMPFIRE) ||
                        state.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE) ||
                        state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
        )) {
            isWarm = true;
            currentCold -= 5; // 恢复速度快于积累速度
        }

        // 自然代谢：如果环境不冷，身体会慢慢自我调节（很慢）
        if (!isEnvironmentCold && !isWarm && currentCold > 0) {
            if (entity.getRandom().nextInt(20) == 0) {
                currentCold--;
            }
        }

        // 限制范围
        if (currentCold < 0) currentCold = 0;
        // 限制最大值 (积累上限为5天)
        if (currentCold > 20 * 60 * 20 * 5) currentCold = 20 * 60 * 20 * 5;

        entity.setUterineCold(currentCold);

        // 3. 状态效果逻辑
        // 如果寒气值超过阈值（积累了1天），给予宫寒效果
        if (entity.isUterineCold()) {
            entity.addEffect(new MobEffectInstance(
                    JREffects.Companion.getUTERINE_COLD_EFFECT(),
                    20 * 5, // 持续时间短，保持刷新
                    0,
                    false,
                    false,
                    true // 显示图标
            ));

            // 如果寒气非常严重（超过3天），加深效果等级
            if (currentCold > 20 * 60 * 20 * 3) {
                entity.addEffect(new MobEffectInstance(
                        JREffects.Companion.getUTERINE_COLD_EFFECT(),
                        20 * 5,
                        1,
                        false,
                        false,
                        true
                ));
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void urethritisTick(T entity) {
        entity.updateUrethritis();
        int time = entity.getUrethritis();
        if (time <= 0) return;

        // 阶段定义
        int stage1 = 20 * 60 * 20 * 2; // 2天：潜伏期结束，开始有轻微症状
        int stage2 = 20 * 60 * 20 * 5; // 5天：症状加重，开始有分泌物
        int stage3 = 20 * 60 * 20 * 8; // 8天：严重感染，伴随疼痛

        // --- 症状 1: 尿频/尿急 (加速 Urination 增长) ---
        if (time > stage1) {
            // 基础概率：每tick有 1/10 概率额外增加1点尿意值
            // 这会让尿意积累速度变成原来的约 1.5 倍到 2 倍
            if (entity.getRandom().nextInt(10) == 0) {
                entity.setUrination(entity.getUrination() + 1);
            }
            entity.addEffect(
                    new MobEffectInstance(
                            JREffects.Companion.getURETHRITIS_EFFECT(),
                            time,
                            0,
                            false,
                            false,
                            true
                    )
            );
        }

        // --- 症状 2: 异常分泌物 (弄脏胖次 / 粘腻效果) ---
        if (time > stage2) {
            // 每 5~10 分钟一次判定
            if (entity.getRandom().nextInt(20 * 10 * 5) == 0) {
                ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                boolean hasPantsu = !legStack.isEmpty() && legStack.getItem() instanceof PantsuItem;

                if (hasPantsu) {
                    // 如果穿着胖次，直接弄脏（模拟脓性分泌物）
                    JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                    // 只有当胖次是干净的时候才弄脏，避免覆盖更严重的脏污状态
                    if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                        legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);
                    }
                } else {
                    // 没穿胖次，分泌物留在大腿上 -> 给予 SMEARY (粘腻) 效果
                    entity.addEffect(new MobEffectInstance(
                            JREffects.Companion.getSMEARY_EFFECT(),
                            20 * 60 * 5, // 持续5分钟
                            0, false, false, true
                    ));
                    if (entity instanceof Player plr22) plr22.sendSystemMessage(Component.nullToEmpty("§e流出了奇怪的脓液..."));
                }
            }
        }

        // --- 症状 3: 尿痛 (烧灼感) & 男性额外惩罚 ---
        if (time > stage3) {
            // 1. 尿痛：基于当前尿意值判定的疼痛
            // 尿意越浓，炎症刺激越痛
            if (entity.getUrination() > 20 * 60 * 10) { // 憋了一点尿的时候
                if (entity.getRandom().nextInt(200) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl116) { entity.hurtServer(sl116, entity.damageSources().magic(), 1.0f); }
                    // 偶尔伴随缓慢（痛得走不动）
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 5, 0));
                }
            }

            // 2. 男性专属惩罚
            if (entity.isMale()) {
                if (entity.getProstatitis() == 0) {
                    // 平均每分钟检测一次
                    if (entity.getRandom().nextInt(1200) == 0) {
                        entity.setProstatitis(1); // 激活前列腺炎
                        if (entity instanceof Player plr23) plr23.sendSystemMessage(Component.nullToEmpty("§c你感觉会阴深处传来一阵坠胀感，炎症似乎蔓延了..."));
                    }
                }

                // 受到额外伤害 (男性尿道更长，炎症不仅痛苦且难以痊愈)
                if (entity.getRandom().nextInt(100) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl117) { entity.hurtServer(sl117, entity.damageSources().generic(), 1.0f); }
                }
            }
            if (entity.isFemale()){
                // 女性虽然也有痛感，但通常比男性轻微一点点
                // 仅仅是偶尔的刺痛
                if (entity.getRandom().nextInt(300) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl118) { entity.hurtServer(sl118, entity.damageSources().magic(), 0.5f); }
                }
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void prostatitisTick(T entity) {
        // 只有男性会得前列腺炎
        if (!entity.isMale()) {
            if (entity.getProstatitis() > 0) entity.setProstatitis(0);
            return;
        }

        entity.updateProstatitis();
        int time = entity.getProstatitis();

        if (time <= 0) return;

        entity.addEffect(new MobEffectInstance(
                JREffects.Companion.getPROSTATITIS_EFFECT(),
                time,
                0,
                false,
                false,
                true
        ));

        // 物理治疗 (温水坐浴) ---
        // 判定条件：身体在水中 (SubmergedInWater) 或者下半身在水中
        if (entity.isUnderWater() || entity.isInWater()) {
            // 加速恢复：每 tick 额外减少 5 点病程
            // 正常情况下病程是增加的 (updateProstatitis)，这里减去更多就能实现“慢慢治愈”
            entity.setProstatitis(Math.max(0, entity.getProstatitis() - 5));

            // 给予舒适提示 (偶尔)
            if (entity.getRandom().nextInt(600) == 0) {
                if (entity instanceof Player plr24) plr24.sendSystemMessage(Component.nullToEmpty("§a温水缓解了你的下半身胀痛..."));
            }
            return;
        }

        // ---------------- 1. 尿频逻辑 (Urination Acceleration) ----------------
        // 前列腺炎会导致尿意频繁
        // 基础 tick 增加 1，这里额外增加
        if (entity.getRandom().nextInt(3) == 0) {
            // 约增加 33% 的尿意积累速度
            entity.setUrination(entity.getUrination() + 1);
        }

        // ---------------- 2. 疼痛逻辑 (Pain) ----------------
        // 只要膀胱里有尿，前列腺充血就会导致疼痛
        // 即使尿意不高，也会有不适感
        if (entity.getUrination() > 20 * 60 * 5) { // 稍微有一点尿意时
            if (entity.getRandom().nextInt(400) == 0) { // 偶尔刺痛
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl119) { entity.hurtServer(sl119, entity.damageSources().magic(), 1.0f); }
                // 痛得缩了一下 (瞬间缓慢)
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 2, 1, false, false, false));
            }
        }

        // ---------------- 3. Debuffs (挖掘疲劳 & 虚弱) ----------------
        // 随着患病时间增加，症状加重

        // 阶段 1: 早期 (1天后) - 出现腰酸背痛 (挖掘疲劳)
        if (time > 20 * 60 * 20) {
            // 持续给予挖掘疲劳 I
            entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 20, 0, false, false, true));
        }

        // 阶段 2: 慢性期 (3天后) - 精神萎靡、身体虚弱 (虚弱)
        if (time > 20 * 60 * 20 * 3) {
            // 持续给予虚弱 I
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 20, 0, false, false, true));

            // 加重挖掘疲劳到 II 级
            entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 20, 1, false, false, true));
        }

        // 阶段 3: 长期未愈 (7天后) - 严重影响生活
        if (time > 20 * 60 * 20 * 7) {
            // 精神衰弱，偶尔反胃
            if (entity.getRandom().nextInt(600) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10, 0));
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void hemorrhoidsTick(T entity) {
        int current = entity.getHemorrhoids();
        boolean isSitting = entity.isPassenger(); // 检查是否坐在载具上（矿车、船、椅子模组等）

        // 1. 诱因机制：久坐 & 高排便值 & 怀孕压迫
        int increaseRate = 0;

        // 如果正在坐着，必然增加进度
        if (isSitting) {
            increaseRate += 1;
        }

        // 如果便意很浓 (超过1天)，增加患病风险
        if (entity.getExcretion() > 20 * 60 * 20) {
            // 1/10 概率增加（模拟便秘压力）
            if (entity.getRandom().nextInt(10) == 0) increaseRate += 1;
        }

        // 怀孕压迫：如果是孕晚期
        if (entity.isPregnant() && entity.getPregnant() < 20 * 60 * 20 * 2) {
            if (entity.getRandom().nextInt(5) == 0) increaseRate += 1;
        }

        // 只有在有诱因时才增加，否则缓慢自然恢复（极慢）
        if (increaseRate > 0) {
            // 熬夜导致免疫力下降，痔疮进展加倍
            if (entity.getFatigue() > FATIGUE_STAGE_3) increaseRate *= 2;
            entity.setHemorrhoids(current + increaseRate);
        } else if (current > 0) {
            // 没有诱因时，非常缓慢的自愈 (每秒减1tick，几乎不可自愈，必须手术)
            if (entity.getRandom().nextInt(20) == 0) {
                entity.setHemorrhoids(current - 1);
            }
        }

        // 更新当前值用于症状判断
        current = entity.getHemorrhoids();
        if (current <= 0) return;

        // 2. 症状机制

        // 阶段 A: 轻微 (积累 > 1天)
        // 没什么明显症状，偶尔瘙痒
        if (current > 20 * 60 * 20 && current < 20 * 60 * 20 * 3) {
            if (entity.getRandom().nextInt(2400*5) == 0) { // 约10分钟一次
                if (entity instanceof Player plr25) plr25.sendSystemMessage(Component.nullToEmpty("§7感觉后面有些瘙痒..."));
            }
        }

        // 阶段 B: 严重 (积累 > 3天) - 坐姿不适
        if (current >= 20 * 60 * 20 * 3) {
            // 如果坐着，持续不适
            if (isSitting) {
                // 每60秒一次刺痛
                if (entity.getRandom().nextInt(1200) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl120) { entity.hurtServer(sl120, entity.damageSources().generic(), 1.0f); }
                    if (entity instanceof Player plr26) plr26.sendSystemMessage(Component.nullToEmpty("§c坐得太久了，下面好痛！"));
                    // 站起来的冲动（给予反胃）
                    entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10, 0));
                }
            }
        }

        // 阶段 C: 极度严重 (积累 > 5天) - 出血 & 持续痛苦
        if (current >= 20 * 60 * 20 * 5) {
            // 偶尔弄脏胖次 (出血)
            if (entity.getRandom().nextInt(3000) == 0) { // 约2.5分钟
                ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                    // 弄脏胖次
                    legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);
                    if (entity instanceof Player plr27) plr27.sendSystemMessage(Component.nullToEmpty("§c糟糕，痔疮破裂出血弄脏了胖次..."));
                } else {
                    if (entity instanceof Player plr28) plr28.sendSystemMessage(Component.nullToEmpty("§c感觉后面流血了..."));
                }
                // 虚弱效果
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 30, 0));
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void amputatedTick(T entity) {
        if (entity.isAmputated()){
            entity.addEffect(
                    new MobEffectInstance(
                            JREffects.Companion.getJUMP_NERF_EFFECT(),
                            20,
                            10, // 1秒刷新一次
                            true,
                            false
                    )
            );
            entity.addEffect(
                    new MobEffectInstance(
                            MobEffects.SLOWNESS,
                            20,
                            10,
                            true,
                            false
                    )
            );
        }
    }

    /**
     * 处理处女膜在剧烈运动下的自然破裂逻辑
     */
    static <T extends LivingEntity & Pregnant> void hymenTick(T entity) {
        if (!entity.hasHymen() || !entity.hasUterus()) return;

        // 如果是闭锁状态，通常组织非常厚韧，一般的运动不会导致破裂，必须手术
        if (entity.isImperforateHymen()) return;

        // 1. 骑乘判定 (骑马、矿车等颠簸)
        if (entity.isPassenger()) {
            // 骑乘时极低概率破裂 (1/10000 每tic)
            if (entity.getRandom().nextInt(10000) == 0) {
                entity.ruptureHymen("剧烈颠簸");
            }
        }

        // 2. 疾跑判定 (剧烈拉伸)
        if (entity.isSprinting()) {
            // 疾跑时极低概率 (1/8000)
            if (entity.getRandom().nextInt(8000) == 0) {
                entity.ruptureHymen("剧烈运动");
            }
        }

        // 3. 跳跃/摔落判定
        if (entity.fallDistance > 5.0f) {
            // 落地受击时有概率
            if (entity.getRandom().nextInt(100) == 0) { // 落地时1%概率
                entity.ruptureHymen("高处坠落冲击");
            }
        }
    }
    /**
     * 处理处女膜闭锁导致的病理状态
     * 核心逻辑：月经期经血无法排出 -> 经血潴留 -> 腹痛、伤害、负面效果
     */
    static <T extends LivingEntity & Pregnant> void imperforateHymenTick(T entity) {
        if (!entity.isFemale() || !entity.hasUterus() || !entity.isImperforateHymen()) return;

        // 只有在月经期才会出现严重症状
        if (entity.getMenstruationCycle() == MenstruationCycle.MENSTRUATION) {

            // 1. 阻断经血排出带来的“舒适度”或清洁逻辑
            // (这里不需要写代码，只是逻辑上说明：因为闭锁，胖次不会脏，但人会废掉)

            // 2. 周期性剧痛 (每 30秒 - 1分钟)
            if (entity.getRandom().nextInt(600) == 0) {
                // 魔法伤害（无视护甲，模拟内脏疼痛）
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl121) { entity.hurtServer(sl121, entity.damageSources().magic(), 2.0f); }
                if (entity instanceof Player plr29) plr29.sendSystemMessage(Component.nullToEmpty("§c下腹部因经血无法排出而肿胀剧痛！"));

                // 3. 伴随效果
                // 反胃 (疼痛引起)
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 20, 0));
                // 缓慢 (痛得走不动)
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 30, 2));
                // 虚弱
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 30, 1));
            }

            // 4. 极度严重情况 (如果不治疗，可能导致持续掉血)
            // 模拟“处女膜闭锁导致的阴道积血/子宫积血”
            if (entity.getRandom().nextInt(100) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl122) { entity.hurtServer(sl122, entity.damageSources().magic(), 0.5f); }
            }
        }
    }

    /**
     * 雌转雄核心逻辑 Tick
     */
    static <T extends LivingEntity & Pregnant> void protogynyTick(T entity) {
        // 1. 全局开关检查
        if (!entity.isProtogynyEnabled()) return;

        // 2. 触发检测 (如果尚未开始)
        if (!entity.isUndergoingProtogyny()) {
            // 必须是雌性才能转雄
            if (!entity.isFemale()) return;
            // 怀孕中严禁变性
            if (entity.isPregnant()) return;

            // 检测 Scale 属性
            double currentScale = entity.getAttributeValue(Attributes.SCALE);
            if (currentScale >= entity.getProtogynyScaleThreshold()) {
                // 触发变性！
                entity.setUndergoingProtogyny(true);
                if (entity instanceof Player plr30) plr30.sendSystemMessage(Component.nullToEmpty("§c你感觉到体内燥热难耐，似乎正在发生某种剧变..."));

                // 特殊情况处理：如果已经是双性 (Male=true, Female=true)
                // 直接快进到 3分钟 阶段，跳过单纯雌性阶段
                if (entity.isMale()) {
                    entity.setProtogynyProgress(PROTOGYNY_MALE_DEVELOP_TIME);
                } else {
                    entity.setProtogynyProgress(0);
                }
            }
        }
        // 3. 进行中逻辑
        else {
            // 安全检查：如果中途怀孕了（虽然不应该发生），强制终止变性
            if (entity.isPregnant()) {
                entity.setUndergoingProtogyny(false);
                entity.setProtogynyProgress(0);
                if (entity instanceof Player plr31) plr31.sendSystemMessage(Component.nullToEmpty("§c由于受孕，身体的重塑停止了。"));
                return;
            }

            int progress = entity.getProtogynyProgress();
            entity.setProtogynyProgress(progress + 1);

            // 伴随效果：变性消耗大量能量，给予饥饿感
            if (entity.getRandom().nextInt(100) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 10, 0));
            }

            // --- 阶段 A: 0 ~ 3分钟 (纯雌性阶段，但在积累雄激素) ---
            if (progress < PROTOGYNY_MALE_DEVELOP_TIME) { // 0 ~ 3600 tick
                // 偶尔给予微弱力量提示 (模拟雄激素逐渐起效)
                if (entity.getRandom().nextInt(600) == 0) {
                    if(entity.level() instanceof ServerLevel sw){
                        sw.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                entity.getX(), entity.getY() + 1.0, entity.getZ(),
                                5,
                                0.3, 0.5, 0.3,
                                0.1);
                    }
                    if (entity instanceof Player plr32) plr32.sendSystemMessage(Component.nullToEmpty("§e你感觉体内有股力量在涌动..."));
                }
            }

            // --- 阶段 B: 达到 3分钟 (开启雄性，进入间性期) ---
            if (progress == PROTOGYNY_MALE_DEVELOP_TIME) { // 3600 tick
                if (!entity.isMale()) {
                    entity.setMale(true);
                    if (entity instanceof Player plr33) plr33.sendSystemMessage(Component.nullToEmpty("§6你的身体生长出了雄性特征..."));
                    // 给予瞬间治疗，模拟激素激增
                    entity.addEffect(new MobEffectInstance(MobEffects.INSTANT_HEALTH, 1, 0));
                    // 给予力量 I，因为有了雄激素
                    entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, PROTOGYNY_TOTAL_DURATION - progress, 0));
                    if(entity.level() instanceof ServerLevel sw){
                        // 生成粒子
                        sw.sendParticles(ParticleTypes.HEART,
                                entity.getX(), entity.getY() + 1.0, entity.getZ(),
                                20,
                                0.5, 1.0, 0.5,
                                0.2);
                    }
                }
            }

            // --- 阶段 C: 达到 5分钟 (关闭雌性，变性完成) ---
            if (progress >= PROTOGYNY_TOTAL_DURATION) { // 6000 tick
                // 1. 关闭雌性特征
                entity.setFemale(false);

                // 2. 移除相关器官
                // 变性完成后，子宫退化消失
                if (entity.hasUterus()) {
                    entity.setHasUterus(false);
                    // 处女膜随子宫结构改变而消失
                    entity.setHasHymen(false);
                    entity.setImperforateHymen(false);
                }

                // 3. 疾病清理
                entity.removeEffect(JREffects.Companion.getUTERINE_COLD_EFFECT());
                entity.removeEffect(JREffects.Companion.getOVARIAN_CANCER_EFFECT());

                // 4. 重置变性状态
                entity.setUndergoingProtogyny(false);
                entity.setProtogynyProgress(0);

                // 5. 最终结算与奖励
                if (entity instanceof Player plr34) plr34.sendSystemMessage(Component.nullToEmpty("§b彻底的转变完成了！你现在是雄性了。"));

                // 奖励：体型略微再增大一点
                var scaleAttr = entity.getAttribute(Attributes.SCALE);
                if (scaleAttr != null) {
                    // 永久性增加 10% 体型作为“阿尔法雄性”的标志
                    // 注意：需要使用 AttributeModifier 防止重复叠加，这里简化处理直接改Base
                    scaleAttr.setBaseValue(scaleAttr.getBaseValue() * 1.05);
                }

                // 奖励：生命上限提升
                var healthAttr = entity.getAttribute(Attributes.MAX_HEALTH);
                if (healthAttr != null) {
                    healthAttr.setBaseValue(healthAttr.getBaseValue() + 4.0); // +2心
                    entity.setHealth(entity.getMaxHealth()); // 回满血
                }

                // 奖励：获得 2分钟 力量 II
                entity.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 20 * 60 * 2, 1));
            }
        }
    }

    /**
     * 激素与生理周期主循环 (SlowTick: 每 10 Tick 调用一次)
     */
    static <T extends LivingEntity & Pregnant> void hormoneAndCycleSlowTick(T entity) {

        // ---------------------------------------------------------
        // 1. 外源激素代谢 (自然衰减)
        // ---------------------------------------------------------
        if (entity.getExoE2() > 0) entity.setExoE2(Math.max(0, entity.getExoE2() - 0.05f));
        if (entity.getExoP() > 0)  entity.setExoP(Math.max(0,  entity.getExoP() - 0.01f));
        if (entity.getExoT() > 0)  entity.setExoT(Math.max(0,  entity.getExoT() - 0.05f));
        if (entity.getExoBlocker() > 0) entity.setExoBlocker(Math.max(0, entity.getExoBlocker() - 0.02f));

        // ---------------------------------------------------------
        // 2. 卵巢/睾丸时钟推进与内源激素压制计算
        // ---------------------------------------------------------
        float endoE2 = 20.0f, endoP = 0.5f, endoT = 5.0f; // 默认基底值（如绝经、切除双侧性腺者）

        // 使用 hasUterus() 作为原生生物学性别的底层依据（贴合现实解剖）
        boolean biologicallyFemale = entity.hasUterus();

        if (!biologicallyFemale && !entity.isOrchiectomy()) {
            // 原生男性 (MTF 的起始状态)
            endoT = 600.0f;
            endoE2 = 15.0f;
            endoP = 0.5f;

            if (entity.getProstatitis() > 20 * 60 * 20 * 5) endoT *= 0.8f;

            // MTF HRT 压制逻辑：如果有阻断剂，或极高雌激素，睾丸停止工作
            if (entity.getExoBlocker() > 2.0f || entity.getExoE2() > 200.0f) {
                endoT = 30.0f; // 压制到女性水平
            }
        }
        else if (biologicallyFemale) {
            // 原生女性 (FTM 的起始状态)
            boolean isFTMSuppressed = entity.getExoT() > 100.0f; // 雄激素霸道，不需要阻断剂即可关闭卵巢

            if (entity.isPregnant()) {
                endoE2 = 300.0f; endoP = 100.0f; endoT = 0.5f;
            }
            else if (entity.isPCOS()) {
                endoE2 = 50.0f; endoP = 0.5f; endoT = 60.0f;
            }
            else if (isFTMSuppressed) {
                // FTM 跨性别激素干预：卵巢完全休眠，彻底停经
                endoE2 = 20.0f; endoP = 0.5f; endoT = 20.0f;
                // 时钟被冻结，不推进
            }
            else {
                // 正常女性的卵巢时钟
                int clock = entity.getOvarianClock();

                if (entity.getExoP() > 5.0f || entity.getExoE2() > 200.0f || entity.getExoBlocker() > 2.0f) {
                    // 避孕药或阻断剂休眠期
                } else {
                    clock = (clock + 10) % CYCLE_TOTAL_TICKS;
                    entity.setOvarianClock(clock);
                }

                float dayProgress = (float) clock / 24000.0f;
                if (dayProgress < 3.0f) {
                    endoE2 = 30.0f; endoP = 0.5f; endoT = 0.3f;
                } else if (dayProgress < 7.0f) {
                    float t = (dayProgress - 3.0f) / 4.0f;
                    endoE2 = 30.0f + t * 170.0f; endoP = 0.5f; endoT = 0.3f + t * 0.2f;
                } else if (dayProgress < 8.0f) {
                    float t = (dayProgress - 7.0f);
                    endoE2 = (t < 0.5f) ? 200.0f + t * 2 * 300.0f : 500.0f - (t - 0.5f) * 2 * 300.0f;
                    endoP = 0.5f + t * 2.5f; endoT = 0.8f;
                } else if (dayProgress < 12.0f) {
                    float t = (dayProgress - 8.0f) / 4.0f;
                    endoE2 = 150.0f + (float)Math.sin(t * Math.PI) * 100.0f;
                    endoP = 3.0f + (float)Math.sin(t * Math.PI) * 17.0f; endoT = 0.5f;
                } else {
                    float t = (dayProgress - 12.0f) / 2.0f;
                    endoE2 = 150.0f - t * 120.0f; endoP = 3.0f - t * 2.5f; endoT = 0.3f;
                }
            }
        }

        entity.setEndoE2(endoE2);
        entity.setEndoP(endoP);
        entity.setEndoT(endoT);

        // ---------------------------------------------------------
        // 3. 获取总激素并处理副作用
        // ---------------------------------------------------------
        float totalE2 = entity.getTotalE2();
        float totalP  = entity.getTotalP();
        float totalT  = entity.getTotalT();

        applyHormoneModifiers(entity, totalT, totalE2);
        applyHormoneSideEffects(entity, totalT, totalE2);

        // ---------------------------------------------------------
        // 4. HRT 变性进度推进与不可逆性征改变
        // ---------------------------------------------------------
        int HRT_FLIP_THRESHOLD = 20 * 60 * 20 * JRConfig.getHrtFlipDays(); // 现实中几年，游戏内设为持续服药若干个游戏天（可配置）

        // MTF (男转女) 进度
        if (!biologicallyFemale) {
            if (totalE2 > 100.0f && totalT < 50.0f) {
                // 处于女性化黄金区间，进度增加
                entity.setHrtMtfProgress(entity.getHrtMtfProgress() + 10);
            }
            if (entity.getHrtMtfProgress() >= HRT_FLIP_THRESHOLD && entity.isMale()) {
                // 完成社会性别/外观重塑
                entity.setMale(false);
                entity.setFemale(true);
                // 注意：绝对不给子宫，保留生物学限制
                if (entity instanceof Player plr35) plr35.sendSystemMessage(Component.nullToEmpty("§d长期的雌激素重塑了你的身体外观，你获得了女性的特征。"));
            }
        }

        // FTM (女转男) 进度
        if (biologicallyFemale) {
            if (totalT > 200.0f && totalE2 < 60.0f) {
                // 处于男性化黄金区间，进度增加
                entity.setHrtFtmProgress(entity.getHrtFtmProgress() + 10);
            }
            if (entity.getHrtFtmProgress() >= HRT_FLIP_THRESHOLD && entity.isFemale()) {
                // 完成社会性别/外观重塑
                entity.setFemale(false);
                entity.setMale(true);
                // 注意：子宫被保留，但由于高 T，它处于休眠状态
                if (entity instanceof Player plr36) plr36.sendSystemMessage(Component.nullToEmpty("§b长期的雄激素重塑了你的身体，声带增厚，你获得了男性的特征。"));
            }

            // FTM 专属病理：雌激素极度缺乏导致的阴道/子宫萎缩症 (Vaginal Atrophy)
            if (totalE2 < 30.0f) {
                entity.setVaginalAtrophy(entity.getVaginalAtrophy() + 10);
            } else if (entity.getVaginalAtrophy() > 0) {
                // 停药后，雌激素恢复，萎缩会缓慢自愈
                entity.setVaginalAtrophy(Math.max(0, entity.getVaginalAtrophy() - 10));
            }

            // 萎缩症的惩罚：剧痛
            if (entity.getVaginalAtrophy() > 20 * 60 * 20 * 5) { // 持续萎缩 5 天以上
                if ((entity.isSprinting() || entity.isPassenger()) && entity.getRandom().nextInt(1200) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl123) { entity.hurtServer(sl123, entity.damageSources().magic(), 1.0f); }
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 5, 0));
                    if (entity instanceof Player plr37) plr37.sendSystemMessage(Component.nullToEmpty("§c由于长期缺乏雌激素，萎缩的生殖道在剧烈运动中传来了撕裂般的刺痛..."));
                }
            }

            // 孕期误服大量雄激素 -> 强制流产
            if (entity.isPregnant() && totalT > 150.0f) {
                if (entity.getRandom().nextInt(500) == 0) { // 极高概率
                    if (entity instanceof Player plr38) plr38.sendSystemMessage(Component.nullToEmpty("§4高浓度的雄激素导致了严重的胎儿畸形与宫缩，你流产了..."));
                    entity.miscarry();
                }
            }
        }

        // ---------------------------------------------------------
        // 5. 子宫内膜状态机与生理周期判定 (保持原有核心逻辑，适应 HRT)
        // ---------------------------------------------------------
        if (!entity.hasUterus()) { // MTF 或切除子宫者无周期
            entity.setCurrentCycle(MenstruationCycle.NONE);
            entity.setUterineThickness(0);
            return;
        }

        float thickness = entity.getUterineThickness();
        MenstruationCycle cycle = MenstruationCycle.NONE;

        boolean isHormoneWithdrawal = (totalE2 < 60.0f && totalP < 1.5f);
        boolean isMenstruating = (entity.getCurrentCycle() == MenstruationCycle.MENSTRUATION);

        if ((isHormoneWithdrawal && thickness > 15.0f) || (isMenstruating && thickness > 0.0f)) {
            cycle = MenstruationCycle.MENSTRUATION;
            thickness -= 0.01f;
            if (thickness < 0) thickness = 0;

            boolean isHemorrhage = (thickness > 80.0f);
            if (isHemorrhage) {
                if (entity.getRandom().nextInt(20) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl124) { entity.hurtServer(sl124, entity.damageSources().magic(), 2.0f); }
                    entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 10, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 5, 0));
                    if (entity.getRandom().nextInt(5) == 0) {
                        if (entity instanceof Player plr39) plr39.sendSystemMessage(Component.nullToEmpty("§4由于内膜过度增生，发生了极其严重的撤退性血崩..."));
                    }
                    ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                    if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                        JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                        if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                            legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.BLOODY);
                        }
                    }
                }
            } else {
                if (entity.getRandom().nextInt(100) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl125) { entity.hurtServer(sl125, entity.damageSources().magic(), 1.0f); }
                    ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                    if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                        JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                        if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                            legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.BLOODY);
                        }
                    }
                }
            }
        }
        else {
            if (totalE2 > 50.0f) thickness += totalE2 * 0.0002f;
            if (totalP > 2.0f)   thickness += totalP * 0.002f;
            if (thickness > 100.0f) thickness = 100.0f;

            if (entity.isPregnant()) {
                cycle = MenstruationCycle.NONE;
            }
            else if (totalP > 5.0f) {
                cycle = MenstruationCycle.LUTEINIZATION;
                if (entity.getRandom().nextInt(300) == 0) {
                    entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20*60, 0));
                }
            }
            else if (totalE2 > 150.0f && totalP >= 1.0f && totalP <= 5.0f) {
                cycle = MenstruationCycle.OVULATION;
                if (entity.getRandom().nextInt(300) == 0) {
                    entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20*60, 0));
                }
            }
            else if (totalE2 > 50.0f && totalP < 1.0f) {
                cycle = MenstruationCycle.FOLLICLE;
            }
        }

        // FTM 在高 T 下子宫厚度被抑制为 0 (停经表现)
        if (totalT > 100.0f) {
            cycle = MenstruationCycle.NONE;
        }

        entity.setUterineThickness(thickness);
        entity.setCurrentCycle(cycle);
    }

    /**
     * 过量激素的生理危机判定 (Side Effects)
     */
    private static <T extends LivingEntity & Pregnant> void applyHormoneSideEffects(T entity, float tLevel, float eLevel) {

        // ------------------------------------
        // 睾酮 (Testosterone) 严重超标危机 (> 1200.0)
        // ------------------------------------
        if (tLevel > JRConfig.getTOverdoseThreshold()) {
            // 1. 通用：代谢过载与严重心血管负担
            if (entity.getRandom().nextInt(100) == 0) { // 暴怒饥饿
                entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 15, 2));
            }
            if (entity.getRandom().nextInt(200) == 0) { // 心脏抽痛
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl126) { entity.hurtServer(sl126, entity.damageSources().magic(), 3.0f); }
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 5, 0));
                if (entity instanceof Player plr40) plr40.sendSystemMessage(Component.nullToEmpty("§c心脏因为药物负荷传来一阵危险的抽痛..."));
            }
            if (entity.getRandom().nextInt(800) == 0) { // 高血压晕厥
                entity.addEffect(new MobEffectInstance(JREffects.Companion.getFAINT_EFFECT(), 20 * 10, 0));
                if (entity instanceof Player plr41) plr41.sendSystemMessage(Component.nullToEmpty("§c过高的激素引发了高血压，你眼前一黑..."));
            }

            // 2. 男性专属：毁灭性的前列腺刺激
            if (entity.isMale()) {
                if (entity.getRandom().nextInt(20) == 0) {
                    // 每次增加 1 分钟病程，极快恶化
                    entity.setProstatitis(entity.getProstatitis() + 20 * 60);
                }
            }
            // 3. 女性专属：多囊卵巢与不可逆的男性化
            if (entity.isFemale() && !entity.isPCOS()) {
                entity.setPCOS(true);
                if (entity instanceof Player plr42) plr42.sendSystemMessage(Component.nullToEmpty("§c严重过量的雄激素彻底破坏了你的卵巢功能..."));
            }
        }

        // ------------------------------------
        // 雌激素 (Estrogen) 严重超标危机 (> 800.0)
        // ------------------------------------
        if (eLevel > JRConfig.getEOverdoseThreshold()) {
            // 1. 通用：激素中毒与神经刺激
            if (entity.getRandom().nextInt(100) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 15, 1));
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 15, 0));
            }
            // 2. 通用：严重水肿与深静脉血栓风险
            if (entity.getRandom().nextInt(150) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 20, 1));
            }
            if (entity.getRandom().nextInt(1200) == 0) { // 血栓脱落（致命危险）
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl127) { entity.hurtServer(sl127, entity.damageSources().generic(), 6.0f); }
                entity.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 5, 1));
                if (entity instanceof Player plr43) plr43.sendSystemMessage(Component.nullToEmpty("§4胸口一阵剧痛，极高雌激素引发的血栓脱落了！"));
            }

            // 3. 女性专属：生殖系统病变
            if (entity.isFemale()) {
                // 极高概率催化乳腺癌与卵巢癌
                if (entity.getRandom().nextInt(20) == 0) {
                    entity.setBreastCancer(entity.getBreastCancer() + 20 * 60);
                    if (entity.hasUterus()) {
                        entity.setOvarianCancer(entity.getOvarianCancer() + 20 * 60);
                    }
                }
                // 乳腺过度受激胀痛（不论是否怀孕）
                if (entity.getRandom().nextInt(40) == 0) {
                    entity.setMastitis(entity.getMastitis() + 20 * 60);
                }
            }
        }
    }

    /**
     * 应用属性修正 (带增益上限)
     * T -> 攻击力, 血量
     * E -> 速度, 幸运
     */
    private static void applyHormoneModifiers(LivingEntity entity, float tLevel, float eLevel) {
        // --- 睾酮修正 (Testosterone) ---
        double tBonusDamage = 0.0;
        double tBonusHealth = 0.0;

        if (tLevel > 20.0f) {
            float effectiveT = tLevel - 20.0f;
            // 增益计算，并使用 Math.min 设置硬上限：最高增加 3 点攻击力，最高增加 20 点生命上限
            tBonusDamage = Math.min(3.0, effectiveT * 0.001);
            tBonusHealth = Math.min(20.0, effectiveT * 0.01);
        }

        // 应用攻击力
        var damageAttr = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damageAttr != null) {
            damageAttr.removeModifier(TESTOSTERONE_ID);
            if (tBonusDamage > 0) {
                damageAttr.addTransientModifier(new AttributeModifier(
                        TESTOSTERONE_ID,  tBonusDamage, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        // 应用血量
        var healthAttr = entity.getAttribute(Attributes.MAX_HEALTH);
        if (healthAttr != null) {
            healthAttr.removeModifier(TESTOSTERONE_ID);
            if (tBonusHealth > 0) {
                healthAttr.addTransientModifier(new AttributeModifier(
                        TESTOSTERONE_ID, tBonusHealth, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        // --- 雌激素修正 (Estrogen) ---
        double eBonusSpeed = 0.0;
        double eBonusLuck = 0.0;

        if (eLevel > 40.0f) {
            float effectiveE = eLevel - 40.0f;
            // 增益计算，并设置硬上限：最高增加 0.05 移速，最高增加 5 点幸运
            eBonusSpeed = Math.min(0.05, effectiveE * 0.0001);
            eBonusLuck = Math.min(5.0, effectiveE * 0.01);
        }

        // 应用速度
        var speedAttr = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr != null) {
            speedAttr.removeModifier(ESTROGEN_ID);
            if (eBonusSpeed > 0) {
                speedAttr.addTransientModifier(new AttributeModifier(
                        ESTROGEN_ID,  eBonusSpeed, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        // 应用幸运
        var luckAttr = entity.getAttribute(Attributes.LUCK);
        if (luckAttr != null) {
            luckAttr.removeModifier(ESTROGEN_ID);
            if (eBonusLuck > 0) {
                luckAttr.addTransientModifier(new AttributeModifier(
                        ESTROGEN_ID, eBonusLuck, AttributeModifier.Operation.ADD_VALUE));
            }
        }
    }

    /**
     * 计算当前实体的总吸引力评分 (0 ~ 100+)
     */
    default float getAttractionScore() {
        float score = 0.0f;

        // 1. 激素基础分
        // 无论是极高的雄激素还是极高的雌激素，都是性吸引力的来源
        score += Math.max(getTestosterone(), getEstrogen()) * 0.5f;

        // 2. 排卵期加成 (费洛蒙爆发)
        if (getMenstruationCycle() == MenstruationCycle.OVULATION) {
            score += 30.0f;
        }

        // 3. PCOS 惩罚 (吸引力降低，但因为上面T高加了攻击力，这里做平衡)
        if (isPCOS()) {
            score -= 20.0f;
        }

        // 4. 卫生状况影响 (费洛蒙 vs 恶臭)
        // 只有轻微的尿意/便意可能是某种特殊的"费洛蒙" (癖好加成)
        // 但如果已经失禁 (SOILED/WET)，则大幅扣分
        if (this instanceof LivingEntity living) {
            if (living.hasEffect(JREffects.Companion.getSMEARY_EFFECT()) ||
                    living.hasEffect(JREffects.Companion.getAIDS_EFFECT()) ||
                    living.hasEffect(JREffects.Companion.getSYPHILIS_EFFECT())) {
                score -= 50.0f; // 有病或脏了，没人喜欢
            } else {
                // 轻微味道加成
                if (getUrination() > 20*60*20*0.5 && getUrination() < 20*60*20*1.5) {
                    score += 10.0f;
                }
            }
        }

        return Math.max(0, score);
    }

    /**
     * 处理吸引力逻辑：吸引周围的 INeko
     */
    private static <T extends LivingEntity & Pregnant> void handleAttractionSlowTick(T entity) {

        float myScore = entity.getAttractionScore();
        if (myScore < 40.0f) return; // 魅力太低，没人理

        // 扫描周围 16 格的生物
        Level world = entity.level();
        List<Mob> nearbyEntities = world.getEntitiesOfClass(
                Mob.class,
                entity.getBoundingBox().inflate(16.0),
                e -> e != entity && e instanceof INeko
        );

        for (Mob target : nearbyEntities) {
            // 只要是 Neko 就被吸引
            if (target instanceof INeko) {
                // 让 Neko看向你
                target.lookAt(EntityAnchorArgument.Anchor.EYES, entity.getEyePosition());

                // 如果吸引力极高 (排卵期/高激素)，让它们靠近
                if (myScore > 80.0f) {
                    target.getNavigation().moveTo(entity, 0.3); // 以正常速度靠近

                    // 极低概率发出爱心 (1/10)
                    if (entity.getRandom().nextInt(10) == 0 && world instanceof ServerLevel sw) {
                        sw.sendParticles(ParticleTypes.HEART,
                                target.getX(), target.getY() + 1.0, target.getZ(),
                                1, 0.5, 0.5, 0.5, 0.1);
                    }
                }
            }
        }
    }

    static <T extends LivingEntity & Pregnant> void cataractTick(T entity) {
        int current = entity.getCataract();
        int increase = 0;
        Level world = entity.level();
        net.minecraft.core.BlockPos pos = entity.blockPosition();

        // --- 1. 紫外线诱因 (光照) ---
        // 判定：白天 + 露天 + 亮度高
        // 26.x：Level#isDay/getBrightness(LightLayer) 移除，改用时钟与 MaxLocalRawBrightness
        if ((world.getOverworldClockTime() % 24000L) < 12000L
                && world.getMaxLocalRawBrightness(pos) >= 14 && world.canSeeSky(pos)) {
            // 检查是否有头部装备 (视为墨镜/帽子)
            ItemStack headStack = entity.getItemBySlot(EquipmentSlot.HEAD);
            if (headStack.isEmpty()) {
                // 无保护，UV 伤害积累
                if (entity.getRandom().nextInt(100) == 0) increase++;
            }
        }

        // --- 2. 并发症诱因 ---
        if (entity.isPCOS()) {
            if (entity.getRandom().nextInt(300) == 0) increase++;
        }

        // --- 3. 年龄/自然老化诱因 ---
        // 极其缓慢的自然增长
        if (entity.getRandom().nextInt(1000) == 0) {
            increase++;
        }

        // --- 3.5 熬夜诱因（用眼过度） ---
        if (entity.getFatigue() > FATIGUE_STAGE_2 && entity.getRandom().nextInt(150) == 0) {
            increase++;
        }

        // --- 4. 高亮度眩光惩罚 (逻辑层) ---
        // 如果到了中期(Stage 2)，且直视阳光或高亮环境，偶尔给予反胃
        if (current > CATARACT_STAGE_2) {
            if (world.getMaxLocalRawBrightness(pos) > 12) {
                if (entity.getRandom().nextInt(1200) == 0) { // 1分钟一次
                    entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 5));
                }
            }
        }

        if (increase > 0) {
            entity.setCataract(current + increase);
        }
    }

    /**
     * 黄体破裂诱因检测 Tick
     * 负责检测实体的高危行为（疾跑、坠落、骑乘）并掷骰子触发破裂
     */
    static <T extends LivingEntity & Pregnant> void corpusLuteumTriggerTick(T entity) {
        if (entity.getCorpusLuteumRupture() > 0) return; // 已经破裂就不检测了
        if (!entity.isFemale() || !entity.hasUterus()) return;
        if (entity.getMenstruationCycle() != MenstruationCycle.LUTEINIZATION) return;

        // 1. 高处坠落冲击判定
        if (entity.fallDistance > 3.0f) {
            if (entity.getRandom().nextInt(150) == 0) { // 概率较高
                entity.ruptureCorpusLuteum("高处坠落冲击");
            }
        }
        // 2. 剧烈运动判定 (疾跑)
        if (entity.isSprinting()) {
            if (entity.getRandom().nextInt(8000) == 0) {
                entity.ruptureCorpusLuteum("剧烈运动");
            }
        }
        // 3. 颠簸判定 (骑乘)
        if (entity.isPassenger()) {
            if (entity.getRandom().nextInt(5000) == 0) {
                entity.ruptureCorpusLuteum("剧烈颠簸");
            }
        }
    }

    /**
     * 黄体破裂症状演变 Tick
     * 负责处理内出血积累、休克、以及轻症的自愈逻辑
     */
    static <T extends LivingEntity & Pregnant> void corpusLuteumRuptureTick(T entity) {
        int current = entity.getCorpusLuteumRupture();
        if (current <= 0) return;

        boolean isSevere = entity.isSevereCorpusLuteumRupture();
        // 判定是否处于静养状态（睡觉、潜行，或速度极慢且没疾跑没骑乘）
        boolean isResting = entity.isSleeping() || entity.isShiftKeyDown() ||
                (!entity.isSprinting() && !entity.isPassenger() && entity.getDeltaMovement().lengthSqr() < 0.01);

        // 1. 出血量变化逻辑
        int delta = 1; // 默认每 tick 出血量增加 1
        if (!isSevere && isResting) {
            delta = -2; // 轻症且静养，身体自我吸收（数值下降，加速愈合）
        } else if (entity.isSprinting() || entity.isPassenger()) {
            delta = 3;  // 不管轻重症，剧烈运动都会加速出血
        }

        current += delta;

        // 轻症自愈判定
        if (current <= 0) {
            entity.setCorpusLuteumRupture(0);
            entity.setSevereCorpusLuteumRupture(false);
            if (entity instanceof Player plr44) plr44.sendSystemMessage(Component.nullToEmpty("§a经过休息，腹部的隐痛逐渐消失了...（黄体破裂已自愈）"));
            return;
        }

        entity.setCorpusLuteumRupture(current);

        // 2. 并发症：引发流产
        // 现实中黄体主要维持早孕，黄体破裂极易导致流产
        if (entity.isPregnant() && entity.getRandom().nextInt(2000) == 0) {
            if (entity instanceof Player plr45) plr45.sendSystemMessage(Component.nullToEmpty("§c内出血与黄体受损导致了流产..."));
            entity.miscarry();
        }

        // 3. 并发症：直肠刺激征（血液流入道格拉斯窝）
        // 给玩家造成强烈的虚假便意（肛门坠胀感）
        if (entity.getRandom().nextInt(800) == 0) {
            entity.setExcretion(entity.getExcretion() + 20 * 60); // 强行增加1分钟的便意值
            if (entity instanceof Player plr46) plr46.sendSystemMessage(Component.nullToEmpty("§e腹腔积血压迫直肠，传来强烈的坠胀感..."));
        }

        // 4. 症状表现
        if (!isSevere) {
            // 【轻症症状】
            // 偶尔隐痛
            if (entity.getRandom().nextInt(1200) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl128) { entity.hurtServer(sl128, entity.damageSources().magic(), 0.5f); }
                entity.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 20 * 5, 0));
            }

            // 轻症作死惩罚：积血多且剧烈活动，有概率恶化为重症
            if (current > 20 * 60 * 3 && (entity.isSprinting() || entity.fallDistance > 2.0f)) {
                if (entity.getRandom().nextInt(200) == 0) {
                    entity.setSevereCorpusLuteumRupture(true);
                    if (entity instanceof Player plr47) plr47.sendSystemMessage(Component.nullToEmpty("§c糟糕！剧烈活动导致黄体破裂口扩大，转为大出血！"));
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl5) {
                entity.hurtServer(sl5, entity.damageSources().generic(), 2.0f);
            }
                    entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 10, 0));
                }
            }
        } else {
            // 【重症症状】
            // 频繁的内出血伤害
            if (entity.getRandom().nextInt(200) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl129) { entity.hurtServer(sl129, entity.damageSources().magic(), 1.0f); }
            }

            // 阶段 A: 失血 3 分钟以上 -> 头晕目眩
            if (current > 20 * 60 * 3) {
                if (entity.getRandom().nextInt(400) == 0) {
                    entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 15, 0));
                    entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 5, 0));
                }
            }

            // 阶段 B: 失血 8 分钟以上 -> 休克昏迷，濒死
            if (current > 20 * 60 * 8) {
                if (entity.getRandom().nextInt(400) == 0) {
                    entity.addEffect(new MobEffectInstance(JREffects.Companion.getFAINT_EFFECT(), 20 * 30, 0));
                    if (entity instanceof Player plr48) plr48.sendSystemMessage(Component.nullToEmpty("§c由于大量内出血，你陷入了失血性休克..."));
                }
                // 不治疗有极高致死率
                if (entity.getRandom().nextInt(600) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl130) { entity.hurtServer(sl130, entity.damageSources().generic(), 4.0f); }
                }
            }
        }
    }


    /**
     * 百合系统核心 Tick
     */
    static <T extends LivingEntity & Pregnant> void yuriSlowTick(T entity) {
        // 1. 基础拦截
        if (!entity.isYuri()) return;

        // 2. 降频执行：外部虽然 10 tick 调用一次，但这里加入 1/10 概率
        // 意味着核心扫描逻辑平均每 100 tick (5秒) 才会真正执行一次，极大节省服务器性能
        if (entity.getRandom().nextInt(10) != 0) return;

        Level world = entity.level();
        if (world.isClientSide()) return; // 只在服务端执行逻辑

        // 3. 雷达扫描：寻找半径 8 格内的“贴贴”对象
        List<LivingEntity> partners = world.getEntitiesOfClass(
                LivingEntity.class,
                entity.getBoundingBox().inflate(8.0),
                e -> e != entity && e instanceof Pregnant p && p.isYuri()
        );

        if (partners.isEmpty()) return;

        // 获取最近的百合伴侣
        LivingEntity partnerEntity = partners.getFirst();
        Pregnant partner = (Pregnant) partnerEntity;

        // 4. 卫生与气氛审核 (Dirty Check)
        // 阈值设定：1.2天的尿意或0.8天的便意视为破坏气氛
        int criticalUrination = (int) (20 * 60 * 20 * 1.2);
        int criticalExcretion = (int) (20 * 60 * 20 * 0.8);

        boolean entityDirty = entity.hasEffect(JREffects.Companion.getSMEARY_EFFECT()) ||
                entity.hasEffect(JREffects.Companion.getAIDS_EFFECT()) ||
                entity.hasEffect(JREffects.Companion.getSYPHILIS_EFFECT()) ||
                entity.getUrination() > criticalUrination ||
                entity.getExcretion() > criticalExcretion;

        boolean partnerDirty = partnerEntity.hasEffect(JREffects.Companion.getSMEARY_EFFECT()) ||
                partnerEntity.hasEffect(JREffects.Companion.getAIDS_EFFECT()) ||
                partnerEntity.hasEffect(JREffects.Companion.getSYPHILIS_EFFECT()) ||
                partner.getUrination() > criticalUrination ||
                partner.getExcretion() > criticalExcretion;

        // 5. 百合花香 (Lily Pheromone) 状态赋予
        if (!entityDirty && !partnerDirty) {
            // 只要双方干净健康，每次扫描到就赋予 200 tick (10秒) 的百合花香效果
            // 这样只要贴在一起，Buff 就会不断刷新
            entity.addEffect(new MobEffectInstance(
                    JREffects.Companion.getLILY_PHEROMONE_EFFECT(),
                    200,
                    0,
                    false,
                    true,
                    true
            ));
        }
    }

    static <T extends LivingEntity & Pregnant> void lactationTick(T entity) {
        // 1. 判断是否具备产奶条件 (孕晚期 / 雌激素过高 / 受到频繁刺激)
        boolean isLatePregnancy = entity.isPregnant() && entity.getPregnant() < 20 * 60 * 20 * 3;
        boolean hasHighEstrogen = entity.getEstrogen() > 60.0f;
        boolean isStimulated = entity.getLactationStimulation() > 0;

        // 如果是男性且雌激素不高，且没有被刺激，则不产奶
        if (entity.isMale() && !entity.isFemale() && !hasHighEstrogen && !isStimulated) {
            // 激素消退后慢慢回奶
            if (entity.getMilk() > 0) entity.setMilk(Math.max(0, entity.getMilk() - 0.5f));
            return;
        }

        if (!isLatePregnancy && !hasHighEstrogen && !isStimulated) {
            // 自然回奶
            if (entity.getMilk() > 0) entity.setMilk(Math.max(0, entity.getMilk() - 0.1f));
            return;
        }

        // 2. 计算产奶速度
        float productionRate = 0.5f;
        if (hasHighEstrogen) productionRate += 0.5f;
        if (isStimulated) productionRate += 1.0f;

        float currentMilk = entity.getMilk();
        float maxMilk = entity.getMaxMilk();

        // 3. 产奶过程与消耗
        if (currentMilk < maxMilk) {
            entity.setMilk(currentMilk + productionRate);

            // 产奶消耗身体能量，给予饥饿效果
            if (entity.getRandom().nextInt(800) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, 20 * 10, 0));
            }
        }
        // 4. 胀奶与溢乳惩罚
        else {
            entity.setMastitis(entity.getMastitis() + 1);
            int mastitis = entity.getMastitis();

            // 阶段 A: 溢乳 (弄湿衣服)
            if (entity.getRandom().nextInt(1200) == 0) {
                entity.setMilk(maxMilk * 0.9f); // 溢出一点点
                if (entity instanceof Player plr49) plr49.sendSystemMessage(Component.nullToEmpty("§e胸前湿透了...乳汁不受控制地溢了出来..."));

                // 弄湿胖次 (复用你的排泄弄脏逻辑)
                ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                    JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                    if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                        legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.WET);
                    }
                }
            }

            // 阶段 B: 严重胀痛
            if (mastitis > 20 * 60 * 5) { // 憋奶 5 分钟
                if (entity.getRandom().nextInt(400) == 0) {
                    entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 15, 0));
                    if (entity instanceof Player plr50) plr50.sendSystemMessage(Component.nullToEmpty("§c由于严重胀奶，胸部感到沉甸甸的痛楚，急需排空..."));
                }
            }

            // 阶段 C: 乳腺炎发烧
            if (mastitis > 20 * 60 * 10) { // 憋奶 10 分钟
                if (entity.getRandom().nextInt(200) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl131) { entity.hurtServer(sl131, entity.damageSources().magic(), 1.0f); } // 持续掉血
                    entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 20, 1));
                    entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 5, 0)); // 发烧反胃
                }
            }
        }

        // 刺激度随时间缓慢下降
        if (entity.getLactationStimulation() > 0) {
            entity.setLactationStimulation(entity.getLactationStimulation() - 5);
        }
    }

    static <T extends LivingEntity & Pregnant> void urinaryIncontinenceTick(T entity) {
        int incontinence = entity.getUrinaryIncontinence();

        // --- 1. 损伤积累与恢复机制 ---
        if (entity.isPregnant() && entity.getPregnant() < 20 * 60 * 20 * 3) {
            // 孕晚期压迫：沉重的胎儿压迫盆底肌，缓慢增加失禁值
            if (entity.getRandom().nextInt(20) == 0) incontinence++;
        } else {
            // 自然恢复与凯格尔运动：只要不处于孕晚期，盆底肌会慢慢自我修复
            if (incontinence > 0) {
                // 极其缓慢的自然恢复 (现实中产后需几个月)
                if (entity.getRandom().nextInt(10) == 0) incontinence--;

                // 凯格尔运动：如果玩家在潜行（蹲起），模拟锻炼盆底肌，恢复速度提升 10 倍！
                if (entity.isShiftKeyDown() && entity.getRandom().nextInt(2) == 0) {
                    incontinence -= 2;
                    // 偶尔给一点正反馈
                    if (entity.getRandom().nextInt(1000) == 0) {
                        if (entity instanceof Player plr51) plr51.sendSystemMessage(Component.nullToEmpty("§a随着不断的收缩锻炼，你感觉盆底肌肉逐渐恢复了力量..."));
                    }
                }
            }
        }

        entity.setUrinaryIncontinence(Math.max(0, incontinence));
        if (incontinence <= 0) return;

        // --- 2. 状态判定预备 ---
        int stage1 = 20 * 60 * 20 * 2;  // 轻度：积累 > 2天
        int stage2 = 20 * 60 * 20 * 6;  // 中度：积累 > 6天
        int stage3 = 20 * 60 * 20 * 12; // 重度：积累 > 12天

        int currentUrine = entity.getUrination();
        ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
        boolean hasDiaper = !legStack.isEmpty() && legStack.getItem() instanceof DiaperItem;
        boolean hasPantsu = !legStack.isEmpty() && legStack.getItem() instanceof PantsuItem;

        // 统一漏尿处理函数 (Lambda)
        Consumer<Integer> doLeak = (leakAmount) -> {
            if (currentUrine <= 0) return;
            entity.setUrination(Math.max(0, currentUrine - leakAmount));

            if (hasDiaper) {
                // 漏进尿布
                legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);
                if (entity instanceof Player plr52) plr52.sendSystemMessage(Component.nullToEmpty("§e啊...尿布湿透了..."));
            } else if (hasPantsu) {
                // 弄湿胖次
                JRComponents.PantsuState currentState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                if (currentState == null || currentState == JRComponents.PantsuState.CLEAN) {
                    legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.WET);
                    if (entity instanceof Player plr53) plr53.sendSystemMessage(Component.nullToEmpty("§e没忍住...漏出来把胖次弄湿了..."));
                }
            } else {
                // 光着身子漏尿，流到腿上
                entity.addEffect(new MobEffectInstance(
                        JREffects.Companion.getSMEARY_EFFECT(),
                        20 * 60 * 2, 0, false, false, true
                ));
            }
        };

        // --- 3. 症状表现 ---

        // 【重度：完全失禁】(括约肌瘫痪)
        if (incontinence > stage3) {
            // 只要存了一丁点尿（比如几分钟的量），就会不受控制地流出
            if (currentUrine > 20 * 60 * 2) {
                doLeak.accept(currentUrine);
            }
            return; // 已经是重度了，不需要再判定轻度/中度的诱因
        }

        // 【中度：急迫性尿失禁】(膀胱极度敏感)
        if (incontinence > stage2) {
            // 原本能憋 1.5 天，现在只要达到 0.4 天，随时可能失控全尿出来
            if (currentUrine > 20 * 60 * 20 * 0.4) {
                if (entity.getRandom().nextInt(600) == 0) {
                    if (entity instanceof Player plr54) plr54.sendSystemMessage(Component.nullToEmpty("§c一阵强烈的尿意突然袭来，括约肌彻底失守了！"));
                    doLeak.accept(currentUrine); // 全部漏光
                }
            }
        }

        // 【轻度：压力性尿失禁】(腹压增大导致漏尿)
        if (incontinence > stage1) {
            // 只有膀胱里有一定量（憋尿超过 0.1 天）才会漏
            if (currentUrine > 20 * 60 * 20 * 0.1) {
                boolean pressureEvent = false;
                String cause = "";

                // 受到伤害（比如被打、摔伤）
                if (entity.hurtTime == entity.hurtDuration && entity.hurtDuration > 0) {
                    if (entity.getRandom().nextInt(3) == 0) { pressureEvent = true; cause = "遭到猛烈撞击"; }
                }
                // 从高处坠落落地瞬间
                else if (entity.fallDistance > 3.0f && entity.onGround()) {
                    if (entity.getRandom().nextInt(2) == 0) { pressureEvent = true; cause = "落地冲击"; }
                }
                // 疾跑拉扯盆底肌
                else if (entity.isSprinting()) {
                    if (entity.getRandom().nextInt(400) == 0) { pressureEvent = true; cause = "剧烈运动"; }
                }

                if (pressureEvent) {
                    // 漏出部分尿液 (大约 10 分钟的量)
                    doLeak.accept(20 * 60 * 10);
                    if (!hasDiaper) {
                        if (entity instanceof Player plr55) plr55.sendSystemMessage(Component.nullToEmpty("§7因为" + cause + "，腹部一紧，不小心漏出了一点尿..."));
                    }
                }
            }
        }
    }


    // ==================== PARONYCHIA TICK (甲沟炎主循环) ====================

    static <T extends LivingEntity & Pregnant> void paronychiaTick(T entity) {
        entity.updateParonychia();
        int current = entity.getParonychia();
        boolean nailRemoved = entity.isNailRemoved();

        // --- 0. 趾甲再生逻辑 ---
        if (nailRemoved && entity.getNailRegrowTime() <= 0) {
            // 启动再生计时：7个Minecraft天
            entity.setNailRegrowTime(20 * 60 * 20 * 7);
        }
        if (nailRemoved && entity.getNailRegrowTime() > 0) {
            int regrow = entity.getNailRegrowTime() - 1;
            entity.setNailRegrowTime(regrow);
            if (regrow <= 0) {
                entity.setNailRemoved(false);
                if (entity instanceof Player plr56) plr56.sendSystemMessage(Component.nullToEmpty("§a经过了漫长的等待，你的趾甲终于重新长好了！"));
            }
        }

        // --- 1. 无活动感染时的诱因检测 ---
        if (current <= 0) {
            entity.removeEffect(JREffects.Companion.getPARONYCHIA_EFFECT());
            // 如果趾甲缺失，甲床仍然脆弱，但没有活动感染时就是健康的
            return;
        }

        // --- 2. 给予甲沟炎状态效果图标 ---
        entity.addEffect(new MobEffectInstance(
                JREffects.Companion.getPARONYCHIA_EFFECT(),
                current, 0, false, false, true
        ));

        // --- 3. 环境加速因子 ---
        int envAccel = 0;

        // A. 赤脚在粗糙地面上 → 加速感染
        ItemStack footStack = entity.getItemBySlot(EquipmentSlot.FEET);
        boolean isBarefoot = footStack.isEmpty();
        if (isBarefoot && entity.onGround()) {
            BlockPos pos = entity.blockPosition();
            net.minecraft.world.level.block.Block blockBelow = entity.level().getBlockState(pos.below()).getBlock();
            boolean isRough = blockBelow == Blocks.STONE || blockBelow == Blocks.COBBLESTONE
                    || blockBelow == Blocks.GRAVEL || blockBelow == Blocks.DIRT_PATH
                    || blockBelow == Blocks.ANDESITE || blockBelow == Blocks.GRANITE
                    || blockBelow == Blocks.DIORITE || blockBelow == Blocks.DEEPSLATE
                    || blockBelow == Blocks.NETHERRACK || blockBelow == Blocks.END_STONE
                    || blockBelow == Blocks.TUFF || blockBelow == Blocks.BASALT
                    || blockBelow == Blocks.BLACKSTONE;
            if (isRough) {
                if (entity.getRandom().nextInt(200) == 0) envAccel++;
                if (entity.isSprinting() && entity.getRandom().nextInt(100) == 0) envAccel++;
            }
        }

        // B. 潮湿环境 → 细菌滋生
        if (entity.isInWater() || entity.isUnderWater()) {
            if (entity.getRandom().nextInt(300) == 0) envAccel++;
        }

        // C. 免疫力低下 → 更难自愈
        boolean lowImmunity = entity.getAids() > 0
                || entity.getSyphilis() > 20 * 60 * 20 * 4
                || (entity.isPregnant() && entity.getPregnant() < 20 * 60 * 20 * 5);

        if (envAccel > 0) {
            entity.setParonychia(current + envAccel);
            current += envAccel;
        }

        // --- 4. 温水浸泡治疗 ---
        boolean isInWarmWater = false;
        if (entity.isUnderWater() || entity.isInWater()) {
            // 检测附近是否有热源
            Level world = entity.level();
            boolean nearHeat = world.getBlockStatesIfLoaded(entity.getBoundingBox().inflate(3.0)).anyMatch(state ->
                    state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                            || state.is(Blocks.LAVA) || state.is(Blocks.CAMPFIRE)
                            || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.MAGMA_BLOCK)
                            || state.is(Blocks.TORCH) || state.is(Blocks.SOUL_TORCH)
                            || state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)
            );
            if (nearHeat) {
                isInWarmWater = true;
                // 温水加速治疗：每tick减少5点病程
                entity.setParonychia(Math.max(0, current - 5));
                current = entity.getParonychia();
                if (entity.getRandom().nextInt(3000) == 0) {
                    if (entity instanceof Player plr57) plr57.sendSystemMessage(Component.nullToEmpty("§a温水缓解了脚趾的胀痛..."));
                }
            }
        }

        // 自然代谢：没有环境加速也没有治疗时，免疫系统缓慢对抗
        if (!isInWarmWater && envAccel == 0 && current > 0 && !lowImmunity) {
            if (entity.getRandom().nextInt(40) == 0) {
                entity.setParonychia(Math.max(0, current - 1));
                current = entity.getParonychia();
            }
        }

        if (current <= 0) {
            entity.removeEffect(JREffects.Companion.getPARONYCHIA_EFFECT());
            if (entity instanceof Player plr58) plr58.sendSystemMessage(Component.nullToEmpty("§a你的甲沟炎终于痊愈了！脚趾不再疼痛。"));
            return;
        }

        // --- 5. 各阶段症状表现 ---

        // === 第一阶段：红肿期 (0-2天) ===
        if (current < entity.PARONYCHIA_STAGE_1) {
            // 赤脚走路偶尔磕到
            if (isBarefoot && entity.onGround() && entity.getRandom().nextInt(1200) == 0) {
                entity.triggerParonychiaBump("走路时脚趾蹭到了地面");
            }
            // 疾跑更容易踢到东西
            if (entity.isSprinting() && entity.onGround() && entity.getRandom().nextInt(800) == 0) {
                entity.triggerParonychiaBump("疾跑时狠狠踢到了石头");
            }
        }

        // === 第二阶段：化脓期 (2-5天) ===
        if (current >= entity.PARONYCHIA_STAGE_1 && current < entity.PARONYCHIA_STAGE_2) {
            // 走路很容易磕到
            if (entity.onGround() && entity.getRandom().nextInt(800) == 0) {
                entity.triggerParonychiaBump("走路时不小心磕到了发炎的脚趾");
            }
            // 疾跑更加危险
            if (entity.isSprinting() && entity.onGround() && entity.getRandom().nextInt(400) == 0) {
                entity.triggerParonychiaBump("疾跑中脚趾狠狠撞上了地面");
            }
            // 穿鞋挤压
            if (!isBarefoot && entity.onGround() && entity.getRandom().nextInt(600) == 0) {
                entity.triggerParonychiaBump("靴子挤压到了肿胀的趾头");
            }
        }

        // === 第三阶段：严重感染 (5-8天) ===
        if (current >= entity.PARONYCHIA_STAGE_2 && current < entity.PARONYCHIA_STAGE_3) {
            // 持续缓慢效果
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 10, 0, false, false, true));
            // 走路就是赌博
            if (entity.onGround() && entity.getRandom().nextInt(400) == 0) {
                entity.triggerParonychiaBump("走路的每一步都在蹂躏着感染的脚趾");
            }
            // 疾跑非常危险
            if (entity.isSprinting() && entity.onGround() && entity.getRandom().nextInt(150) == 0) {
                entity.triggerParonychiaBump("疾跑的冲击让感染的趾头几乎炸开");
            }
            // 全身感染症状（极少突袭）
            if (entity.getRandom().nextInt(4000) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 20, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 5, 0));
            }
            // 自发性脓肿破裂（极少，不提示）
            if (entity.getRandom().nextInt(4000) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl5) {
                entity.hurtServer(sl5, entity.damageSources().generic(), 2.0f);
            }
                // 弄脏胖次
                ItemStack legStack = entity.getItemBySlot(EquipmentSlot.LEGS);
                if (!legStack.isEmpty() && legStack.getItem() instanceof PantsuItem) {
                    JRComponents.PantsuState pantsuState = legStack.get(JRComponents.Companion.getPANTSU_STATE());
                    if (pantsuState == null || pantsuState == JRComponents.PantsuState.CLEAN) {
                        legStack.set(JRComponents.Companion.getPANTSU_STATE(), JRComponents.PantsuState.SOILED);
                    }
                }
                // 脓液排出稍微减轻病程
                entity.setParonychia(current - 20 * 60 * 20);
            }
        }

        // === 第四阶段：危险期 (8天+) ===
        if (current >= entity.PARONYCHIA_STAGE_3) {
            // 持续 debuff
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20 * 10, 0, false, false, true));
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 10, 1, false, false, true));
            // 败血症风险（极少但致命）
            if (entity.getRandom().nextInt(6000) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl132) { entity.hurtServer(sl132, entity.damageSources().generic(), 6.0f); }
                entity.addEffect(new MobEffectInstance(MobEffects.POISON, 20 * 30, 1));
                entity.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 20 * 30, 2));
            }
            // 走路就是在玩命
            if (entity.onGround() && entity.getRandom().nextInt(250) == 0) {
                entity.triggerParonychiaBump("每一步都像踩在刀尖上");
            }
            // 疾跑 = 自杀
            if (entity.isSprinting() && entity.onGround() && entity.getRandom().nextInt(100) == 0) {
                entity.triggerParonychiaBump("疾跑让感染的脚趾彻底崩溃");
            }
            // 趾甲自发脱落（极少）
            if (!nailRemoved && entity.getRandom().nextInt(12000) == 0) {
                if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl133) { entity.hurtServer(sl133, entity.damageSources().generic(), 6.0f); }
                entity.setNailRemoved(true);
                entity.setNailRegrowTime(0);
                entity.setParonychia(current - 20 * 60 * 20 * 3);
                org.cneko.justarod.JRUtilKt.spawnItemAtLocation(entity, JRItems.Companion.getMOLE());
            }

            // 感染超过12天有致命风险
            if (current >= entity.PARONYCHIA_STAGE_4) {
                if (entity.getRandom().nextInt(8000) == 0) {
                    if (entity.level() instanceof net.minecraft.server.level.ServerLevel sl134) { entity.hurtServer(sl134, JRDamageTypes.paronychia(entity), 10.0f); }
                }
                // 走路几乎必磕
                if (entity.onGround() && entity.getRandom().nextInt(120) == 0) {
                    entity.triggerParonychiaBump("腐烂的脚趾再也经不起任何触碰");
                }
            }
        }

        // --- 6. 趾甲缺失时的额外敏感 ---
        if (nailRemoved && current > 0) {
            // 裸露的甲床极为敏感
            if (isBarefoot && entity.onGround() && entity.getRandom().nextInt(600) == 0) {
                entity.triggerParonychiaBump("裸露的甲床直接摩擦着地面");
            }
        }

        // --- 7. 限制最大值 ---
        if (current > 20 * 60 * 20 * 20) {
            entity.setParonychia(20 * 60 * 20 * 20); // 最长20天
        }
    }

    /**
     * 外部诱因：尝试触发甲沟炎感染
     * 可在受到外伤/赤脚摔落等场景调用
     * @param probability 基础触发概率 (0.0 ~ 1.0)
     */
    default void tryInfectParonychia(float probability) {
        if (getParonychia() > 0) return; // 已经感染了

        // 免疫力低下增大感染概率
        float effectiveProb = probability;
        if (getAids() > 0) effectiveProb *= 3.0f;
        if (isPregnant()) effectiveProb *= 1.5f;
        if (isNailRemoved()) effectiveProb *= 2.0f; // 趾甲缺失 → 甲床暴露

        if (((Entity)this).getRandom().nextFloat() < effectiveProb) {
            setParonychia(1);
            if (this instanceof Player entity) {
                if (entity instanceof Player plr59) plr59.sendSystemMessage(Component.nullToEmpty("§c你的脚趾甲边缘感到一阵灼热和红肿...怕是甲沟炎来了。"));
            }
        }
    }

    @Getter
    enum MenstruationCycle{
        NONE(0,"无"), //  无
        MENSTRUATION(20*60*20*2,"月经期"), // 月经期
        FOLLICLE(20*60*20*5,"卵泡期"), // 卵泡期
        OVULATION(20*60*2,"排卵期"), // 排卵期
        LUTEINIZATION(20*60*20*3,"黄体期") // 黄体期
        ;

        private final int duration;
        public final String text;
        MenstruationCycle(int duration,String name) {
            this.duration = duration;
            this.text = name;
        }

    }


}
