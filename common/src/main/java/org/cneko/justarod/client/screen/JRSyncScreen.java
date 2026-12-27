package org.cneko.justarod.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.cneko.justarod.entity.BDSMable;
import org.cneko.justarod.entity.Powerable;
import org.cneko.justarod.entity.Pregnant;
import org.cneko.justarod.packet.BodyStatsEditPayload;
import org.cneko.justarod.packet.BodyStatsOpenPayload;
import org.cneko.justarod.packet.BodyStatsRequestPayload;
import org.cneko.justarod.property.JRBoolProperty;
import org.cneko.justarod.property.JRProperty;
import org.cneko.justarod.property.JRPropertyCategory;
import org.cneko.justarod.property.JRRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * 升级版身体状态监控与可视化编辑面板：
 * - 普通玩家：按分类折叠 + 搜索 + 异常筛选的实时状态监控面板
 * - 管理员 / 有权限玩家：直接解锁编辑模式，支持人性化单位（天/分/秒）输入、布尔一键切换、
 *   快捷清零/步进、一键预设操作（痊愈/解绑/排空/重置）以及切换查看/修改其他实体。
 */
public class JRSyncScreen extends Screen {

    // == 配色常量（与 JRConfigScreen 保持一致的粉色系风格） ==
    private static final int COLOR_PINK_ACCENT = 0xFFFF69B4;
    private static final int COLOR_PINK_SOFT = 0xFFFFB6C1;
    private static final int COLOR_LIST_BG = 0x70000000;
    private static final int COLOR_LIST_BORDER = 0xFFFF69B4;
    private static final int COLOR_ROW_ALT = 0x12FFFFFF;
    private static final int COLOR_ROW_HOVER = 0x1EFFFFFF;
    private static final int COLOR_ROW_DIRTY = 0x22FFAA00;
    private static final int COLOR_ROW_INVALID = 0x28FF4444;

    private int targetEntityId;
    private String targetName;
    private boolean canEdit;
    private boolean supportsBdsm;
    private boolean supportsPower;
    private boolean editMode;

    private List<Object> serverValues = new ArrayList<>();
    private final Map<Integer, Object> pendingChanges = new LinkedHashMap<>();
    private final Set<Integer> invalidIndices = new HashSet<>();
    private final EnumSet<JRPropertyCategory> collapsedCategories = EnumSet.noneOf(JRPropertyCategory.class);

    private String searchQuery = "";
    private boolean onlyAbnormal = false;
    private boolean allCollapsed = false;
    private int resetConfirmTicks = 0;

    // 控件引用
    private EditBox searchBox;
    private Button abnormalBtn;
    private Button collapseBtn;
    private Button modeBtn;
    private Button targetBtn;
    private Button resetBtn;
    private Button revertBtn;
    private Button applyBtn;
    private StatsListWidget listWidget;

    private int panelX;
    private int panelWidth;
    private int tickCounter = 0;
    private int crosshairCandidateId = -1;
    private String crosshairCandidateName = null;

    /**
     * 通过服务端下发的权威快照打开面板（推荐入口）。
     */
    public JRSyncScreen(BodyStatsOpenPayload payload) {
        super(Component.literal("身体状态面板"));
        this.targetEntityId = payload.targetEntityId();
        this.targetName = payload.targetName();
        this.canEdit = payload.canEdit();
        this.supportsBdsm = payload.supportsBdsm();
        this.supportsPower = payload.supportsPower();
        this.editMode = payload.canEdit();
        this.serverValues = new ArrayList<>(payload.values());
    }

    /**
     * 兼容旧调用方式的构造方法：先展示本地数据，并立即向服务端请求权威快照。
     */
    @SuppressWarnings("unchecked")
    public JRSyncScreen(Player player) {
        super(Component.literal("身体状态面板"));
        this.targetEntityId = player != null ? player.getId() : -1;
        this.targetName = player != null ? player.getDisplayName().getString() : "";
        this.canEdit = false;
        this.supportsBdsm = player instanceof BDSMable;
        this.supportsPower = player instanceof Powerable;
        this.editMode = false;
        this.serverValues = new ArrayList<>();
        if (player instanceof Pregnant pregnant) {
            for (JRProperty<?> prop : JRRegistry.INSTANCE.getPROPERTIES()) {
                this.serverValues.add(((JRProperty<Object>) prop).getGetter().invoke(pregnant));
            }
        }
        ClientPlayNetworking.send(new BodyStatsRequestPayload(-1, false));
    }

    @Override
    public boolean isPauseScreen() {
        // 保持服务端运行，确保单人模式下实时刷新与点击应用立即生效
        return false;
    }

    /**
     * 接收服务端新快照并无感刷新（保留用户当前滚动条与正在编辑中的输入内容）。
     */
    public void applySnapshot(BodyStatsOpenPayload payload) {
        boolean targetChanged = (this.targetEntityId != payload.targetEntityId());
        boolean editPermChanged = (this.canEdit != payload.canEdit());
        boolean capsChanged = (this.supportsBdsm != payload.supportsBdsm() || this.supportsPower != payload.supportsPower());

        this.targetEntityId = payload.targetEntityId();
        this.targetName = payload.targetName();
        this.canEdit = payload.canEdit();
        this.supportsBdsm = payload.supportsBdsm();
        this.supportsPower = payload.supportsPower();
        this.serverValues = new ArrayList<>(payload.values());

        if (!this.canEdit) {
            this.editMode = false;
        }

        if (targetChanged) {
            this.pendingChanges.clear();
            this.invalidIndices.clear();
            if (this.canEdit) {
                this.editMode = true;
            }
            if (this.minecraft != null) {
                this.rebuildWidgets();
            }
            return;
        }

        // 清理已与服务端一致的待提交项
        Iterator<Map.Entry<Integer, Object>> it = pendingChanges.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Object> entry = it.next();
            int idx = entry.getKey();
            if (idx >= 0 && idx < serverValues.size() && Objects.equals(serverValues.get(idx), entry.getValue())) {
                it.remove();
            }
        }

        if (editPermChanged || capsChanged) {
            if (this.minecraft != null) {
                this.rebuildWidgets();
            }
            return;
        }

        // 仅刷新列表内未修改且未聚焦的行，不打断用户输入
        if (this.listWidget != null) {
            this.listWidget.refreshLiveValues();
        }
        updateActionButtons();
    }

    @Override
    protected void init() {
        super.init();
        detectCrosshairCandidate();

        this.panelWidth = Mth.clamp((int) (this.width * 0.86), 340, 560);
        this.panelX = (this.width - this.panelWidth) / 2;

        // ===== 第 1 行工具栏：搜索 + 筛选 + 折叠 + 模式/目标切换 =====
        int row1Y = 26;
        int gap = 4;

        int rightUsed = 0;
        int targetBtnW = (canEdit && shouldShowTargetButton()) ? 64 : 0;
        int modeBtnW = canEdit ? 58 : 0;
        int collapseBtnW = 54;
        int abnormalBtnW = 58;

        rightUsed += abnormalBtnW + gap + collapseBtnW;
        if (modeBtnW > 0) rightUsed += gap + modeBtnW;
        if (targetBtnW > 0) rightUsed += gap + targetBtnW;

        int searchW = Math.max(90, this.panelWidth - rightUsed - gap);
        int curX = this.panelX;

        this.searchBox = new EditBox(this.font, curX, row1Y, searchW, 20, Component.literal("搜索属性"));
        this.searchBox.setMaxLength(40);
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setHint(Component.literal("搜索名称或英文键...").withStyle(ChatFormatting.DARK_GRAY));
        this.searchBox.setResponder(text -> {
            if (!Objects.equals(this.searchQuery, text)) {
                this.searchQuery = text;
                rebuildList();
            }
        });
        addRenderableWidget(this.searchBox);
        curX += searchW + gap;

        this.abnormalBtn = Button.builder(getAbnormalBtnText(), btn -> {
            this.onlyAbnormal = !this.onlyAbnormal;
            btn.setMessage(getAbnormalBtnText());
            rebuildList();
        }).bounds(curX, row1Y, abnormalBtnW, 20).build();
        addRenderableWidget(this.abnormalBtn);
        curX += abnormalBtnW + gap;

        this.collapseBtn = Button.builder(getCollapseBtnText(), btn -> {
            this.allCollapsed = !this.allCollapsed;
            this.collapsedCategories.clear();
            if (this.allCollapsed) {
                this.collapsedCategories.addAll(Arrays.asList(JRPropertyCategory.values()));
            }
            btn.setMessage(getCollapseBtnText());
            rebuildList();
        }).bounds(curX, row1Y, collapseBtnW, 20).build();
        addRenderableWidget(this.collapseBtn);
        curX += collapseBtnW + gap;

        if (canEdit) {
            this.modeBtn = Button.builder(getModeBtnText(), btn -> {
                this.editMode = !this.editMode;
                this.resetConfirmTicks = 0;
                this.rebuildWidgets();
            }).bounds(curX, row1Y, modeBtnW, 20).build();
            addRenderableWidget(this.modeBtn);
            curX += modeBtnW + gap;

            if (targetBtnW > 0) {
                boolean viewingSelf = isViewingSelf();
                Component tText = viewingSelf
                        ? Component.literal("改准星目标").withStyle(ChatFormatting.AQUA)
                        : Component.literal("切回自己").withStyle(ChatFormatting.GREEN);
                this.targetBtn = Button.builder(tText, btn -> {
                    if (isViewingSelf() && crosshairCandidateId > 0) {
                        ClientPlayNetworking.send(new BodyStatsRequestPayload(crosshairCandidateId, false));
                    } else {
                        ClientPlayNetworking.send(new BodyStatsRequestPayload(-1, false));
                    }
                }).bounds(curX, row1Y, targetBtnW, 20).build();
                addRenderableWidget(this.targetBtn);
            }
        }

        // ===== 第 2 行工具栏（仅编辑模式）：一键预设快捷区 =====
        int listY;
        if (this.editMode && this.canEdit) {
            int row2Y = 50;
            int presetCount = 4;
            int presetW = (this.panelWidth - gap * (presetCount - 1)) / presetCount;
            int px = this.panelX;

            addRenderableWidget(Button.builder(
                    Component.literal("一键痊愈").withStyle(ChatFormatting.GREEN),
                    btn -> sendPreset(BodyStatsEditPayload.ActionType.CURE_ALL_DISEASES)
            ).bounds(px, row2Y, presetW, 18).build());
            px += presetW + gap;

            Button clearBdsmBtn = Button.builder(
                    Component.literal("解除束缚").withStyle(ChatFormatting.AQUA),
                    btn -> sendPreset(BodyStatsEditPayload.ActionType.CLEAR_BDSM)
            ).bounds(px, row2Y, presetW, 18).build();
            clearBdsmBtn.active = this.supportsBdsm;
            addRenderableWidget(clearBdsmBtn);
            px += presetW + gap;

            addRenderableWidget(Button.builder(
                    Component.literal("一键排空").withStyle(ChatFormatting.YELLOW),
                    btn -> sendPreset(BodyStatsEditPayload.ActionType.RELIEF_ALL)
            ).bounds(px, row2Y, presetW, 18).build());
            px += presetW + gap;

            int lastW = (this.panelX + this.panelWidth) - px;
            this.resetBtn = Button.builder(getResetBtnText(), btn -> {
                if (this.resetConfirmTicks > 0) {
                    this.resetConfirmTicks = 0;
                    btn.setMessage(getResetBtnText());
                    sendPreset(BodyStatsEditPayload.ActionType.RESET_PHYSIOLOGY);
                } else {
                    this.resetConfirmTicks = 60; // 3 秒内再点一次确认
                    btn.setMessage(getResetBtnText());
                }
            }).bounds(px, row2Y, lastW, 18).build();
            addRenderableWidget(this.resetBtn);

            listY = 72;
        } else {
            this.resetBtn = null;
            listY = 51;
        }

        // ===== 中间主列表 =====
        int bottomBarY = this.height - 26;
        int listHeight = Math.max(60, bottomBarY - listY - 6);
        this.listWidget = new StatsListWidget(this.panelX, listY, this.panelWidth, listHeight);
        addRenderableWidget(this.listWidget);
        rebuildList();

        // ===== 底部按钮栏 =====
        int closeW = 58;
        int closeX = this.panelX + this.panelWidth - closeW;
        addRenderableWidget(Button.builder(Component.literal("关闭"), btn -> onClose())
                .bounds(closeX, bottomBarY, closeW, 20).build());

        if (this.editMode && this.canEdit) {
            int applyW = 82;
            int revertW = 58;
            int applyX = closeX - gap - applyW;
            int revertX = applyX - gap - revertW;

            this.revertBtn = Button.builder(Component.literal("撤销"), btn -> {
                this.pendingChanges.clear();
                this.invalidIndices.clear();
                rebuildList();
                updateActionButtons();
            }).bounds(revertX, bottomBarY, revertW, 20).build();
            addRenderableWidget(this.revertBtn);

            this.applyBtn = Button.builder(Component.literal("应用修改").withStyle(ChatFormatting.GREEN), btn -> applyPendingChanges())
                    .bounds(applyX, bottomBarY, applyW, 20).build();
            addRenderableWidget(this.applyBtn);
        } else {
            this.revertBtn = null;
            this.applyBtn = null;
        }

        updateActionButtons();
    }

    private void detectCrosshairCandidate() {
        this.crosshairCandidateId = -1;
        this.crosshairCandidateName = null;
        if (this.minecraft == null || this.minecraft.player == null) return;
        Entity hit = this.minecraft.crosshairPickEntity;
        if (hit instanceof Pregnant && hit.getId() != this.minecraft.player.getId()) {
            this.crosshairCandidateId = hit.getId();
            this.crosshairCandidateName = hit.getDisplayName().getString();
        }
    }

    private boolean isViewingSelf() {
        return this.minecraft == null || this.minecraft.player == null
                || this.targetEntityId <= 0
                || this.targetEntityId == this.minecraft.player.getId();
    }

    private boolean shouldShowTargetButton() {
        return !isViewingSelf() || this.crosshairCandidateId > 0;
    }

    private Component getAbnormalBtnText() {
        return this.onlyAbnormal
                ? Component.literal("异常:开").withStyle(ChatFormatting.RED)
                : Component.literal("全部项").withStyle(ChatFormatting.GRAY);
    }

    private Component getCollapseBtnText() {
        return Component.literal(this.allCollapsed ? "全展开" : "全折叠");
    }

    private Component getModeBtnText() {
        return this.editMode
                ? Component.literal("编辑中").withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.literal("仅查看").withStyle(ChatFormatting.GRAY);
    }

    private Component getResetBtnText() {
        return this.resetConfirmTicks > 0
                ? Component.literal("再点确认!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : Component.literal("重置全部").withStyle(ChatFormatting.RED);
    }

    private void sendPreset(BodyStatsEditPayload.ActionType action) {
        this.pendingChanges.clear();
        this.invalidIndices.clear();
        ClientPlayNetworking.send(new BodyStatsEditPayload(this.targetEntityId, action, List.of()));
        updateActionButtons();
    }

    private void applyPendingChanges() {
        if (this.pendingChanges.isEmpty() || !this.invalidIndices.isEmpty()) return;
        List<BodyStatsEditPayload.PropertyChange> list = new ArrayList<>(this.pendingChanges.size());
        for (Map.Entry<Integer, Object> entry : this.pendingChanges.entrySet()) {
            list.add(new BodyStatsEditPayload.PropertyChange(entry.getKey(), entry.getValue()));
        }
        ClientPlayNetworking.send(new BodyStatsEditPayload(
                this.targetEntityId,
                BodyStatsEditPayload.ActionType.APPLY_CHANGES,
                list
        ));
    }

    private void updateActionButtons() {
        if (this.revertBtn != null) {
            this.revertBtn.active = !this.pendingChanges.isEmpty() || !this.invalidIndices.isEmpty();
        }
        if (this.applyBtn != null) {
            boolean canApply = !this.pendingChanges.isEmpty() && this.invalidIndices.isEmpty();
            this.applyBtn.active = canApply;
            this.applyBtn.setMessage(canApply
                    ? Component.literal("应用(" + this.pendingChanges.size() + ")").withStyle(ChatFormatting.GREEN)
                    : Component.literal("应用修改").withStyle(ChatFormatting.GRAY));
        }
    }

    @SuppressWarnings("unchecked")
    private Object getEffectiveValue(int propIndex) {
        if (pendingChanges.containsKey(propIndex)) {
            return pendingChanges.get(propIndex);
        }
        if (propIndex >= 0 && propIndex < serverValues.size()) {
            return serverValues.get(propIndex);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private void rebuildList() {
        if (this.listWidget == null) return;
        double oldScroll = this.listWidget.getScrollAmount();
        this.listWidget.clearEntries();

        List<JRProperty<?>> allProps = JRRegistry.INSTANCE.getPROPERTIES();
        String query = this.searchQuery.trim().toLowerCase(Locale.ROOT);
        boolean searching = !query.isEmpty();

        // 按分类收集符合条件的属性索引
        Map<JRPropertyCategory, List<Integer>> grouped = new EnumMap<>(JRPropertyCategory.class);
        for (JRPropertyCategory cat : JRPropertyCategory.values()) {
            if (cat.getRequiresBdsm() && !this.supportsBdsm) continue;
            grouped.put(cat, new ArrayList<>());
        }

        for (int i = 0; i < allProps.size(); i++) {
            JRProperty<Object> prop = (JRProperty<Object>) allProps.get(i);
            if (prop.getRequiresBdsm() && !this.supportsBdsm) continue;
            if (prop.getRequiresPower() && !this.supportsPower) continue;

            Object val = getEffectiveValue(i);
            if (val == null) continue;

            if (this.onlyAbnormal && !prop.isAbnormal(val) && !pendingChanges.containsKey(i)) {
                continue;
            }

            if (searching) {
                boolean match = prop.getDisplayName().toLowerCase(Locale.ROOT).contains(query)
                        || prop.getName().toLowerCase(Locale.ROOT).contains(query)
                        || prop.getCategory().getDisplayName().toLowerCase(Locale.ROOT).contains(query)
                        || prop.getDescription().toLowerCase(Locale.ROOT).contains(query);
                if (!match) continue;
            }

            List<Integer> list = grouped.get(prop.getCategory());
            if (list != null) {
                list.add(i);
            }
        }

        int totalShown = 0;
        for (Map.Entry<JRPropertyCategory, List<Integer>> entry : grouped.entrySet()) {
            JRPropertyCategory cat = entry.getKey();
            List<Integer> indices = entry.getValue();
            if (indices.isEmpty()) continue;

            boolean collapsed = !searching && collapsedCategories.contains(cat);
            this.listWidget.addEntry(new CategoryHeaderEntry(
                    cat, indices, collapsed, this.listWidget.width,
                    () -> {
                        if (collapsedCategories.contains(cat)) {
                            collapsedCategories.remove(cat);
                        } else {
                            collapsedCategories.add(cat);
                        }
                        rebuildList();
                    }
            ));

            if (!collapsed) {
                int rowIndex = 0;
                for (int idx : indices) {
                    JRProperty<Object> prop = (JRProperty<Object>) allProps.get(idx);
                    this.listWidget.addEntry(new PropertyEntry(idx, prop, rowIndex++, this.listWidget.width));
                    totalShown++;
                }
            }
        }

        if (this.listWidget.entries.isEmpty()) {
            this.listWidget.addEntry(new EmptyHintEntry(
                    this.onlyAbnormal ? "太棒了，当前没有任何异常状态~" : "没有匹配的属性项",
                    this.listWidget.width
            ));
        }

        this.listWidget.setScrollAmount(oldScroll);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.resetConfirmTicks > 0) {
            this.resetConfirmTicks--;
            if (this.resetConfirmTicks == 0 && this.resetBtn != null) {
                this.resetBtn.setMessage(getResetBtnText());
            }
        }

        this.tickCounter++;
        // 每 20 tick (1 秒) 向服务端请求一次实时数值刷新
        if (this.tickCounter >= 20) {
            this.tickCounter = 0;
            ClientPlayNetworking.send(new BodyStatsRequestPayload(this.targetEntityId, false));
        }
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 标题与目标信息
        MutableComponent header = Component.literal(this.editMode ? "身体数值编辑面板" : "身体状态监控面板")
                .withStyle(ChatFormatting.BOLD, ChatFormatting.LIGHT_PURPLE);
        if (this.targetName != null && !this.targetName.isEmpty()) {
            header.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal(this.targetName).withStyle(isViewingSelf() ? ChatFormatting.WHITE : ChatFormatting.AQUA));
        }
        guiGraphics.centeredText(this.font, header, this.width / 2, 10, 0xFFFFFFFF);

        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);

        // 底部左侧状态提示
        int statusY = this.height - 20;
        Component statusText;
        if (!this.invalidIndices.isEmpty()) {
            statusText = Component.literal("⚠ 有 " + this.invalidIndices.size() + " 项输入格式无效")
                    .withStyle(ChatFormatting.RED);
        } else if (!this.pendingChanges.isEmpty()) {
            statusText = Component.literal("● 待应用修改: " + this.pendingChanges.size() + " 项")
                    .withStyle(ChatFormatting.GOLD);
        } else if (this.editMode) {
            statusText = Component.literal("已同步 · 支持直接输入数值或后缀 s/m/d/t")
                    .withStyle(ChatFormatting.GRAY);
        } else {
            statusText = Component.literal("实时监控中 · 仅查看模式")
                    .withStyle(ChatFormatting.GRAY);
        }
        guiGraphics.text(this.font, statusText, this.panelX + 2, statusY, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x();
        double my = event.y();

        // 若点击搜索框，清掉列表焦点
        if (this.searchBox != null && this.searchBox.isMouseOver(mx, my)) {
            if (this.listWidget != null) {
                this.listWidget.clearAllFocus();
            }
            if (this.searchBox.mouseClicked(event, doubled)) {
                this.setFocused(this.searchBox);
                this.searchBox.setFocused(true);
                return true;
            }
        } else if (this.searchBox != null) {
            this.searchBox.setFocused(false);
        }

        if (super.mouseClicked(event, doubled)) {
            for (GuiEventListener child : this.children()) {
                if (child.isMouseOver(mx, my)) {
                    this.setFocused(child);
                    break;
                }
            }
            return true;
        }
        this.setFocused(null);
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // 先允许 ESC 关闭界面
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (this.searchBox.keyPressed(event)) return true;
        }
        if (this.listWidget != null && this.listWidget.keyPressed(event)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (this.searchBox.charTyped(event)) return true;
        }
        if (this.listWidget != null && this.listWidget.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    // ================== 滚动列表组件 ==================

    private class StatsListWidget extends AbstractContainerWidget {
        private final List<ListEntry> entries = new ArrayList<>();
        private boolean isDraggingScrollbar = false;
        private final int width;
        private final int height;

        public StatsListWidget(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(),
                    net.minecraft.client.gui.components.AbstractScrollArea.defaultSettings(height));
            this.width = width;
            this.height = height;
        }

        @Override
        protected int contentHeight() {
            return getContentHeight();
        }

        private int getContentHeight() {
            int sum = 6;
            for (ListEntry e : entries) sum += e.getHeight();
            return sum;
        }

        public void addEntry(ListEntry entry) {
            entries.add(entry);
        }

        public void clearEntries() {
            entries.clear();
            this.setFocused(null);
        }

        public void clearAllFocus() {
            for (ListEntry entry : entries) {
                entry.setFocused(false);
            }
            this.setFocused(null);
        }

        public void refreshLiveValues() {
            for (ListEntry entry : entries) {
                entry.onLiveRefresh();
            }
        }

        public double getScrollAmount() {
            return super.scrollAmount();
        }

        @Override
        public void setScrollAmount(double amount) {
            super.setScrollAmount(Mth.clamp(amount, 0, Math.max(0, getContentHeight() - this.height)));
        }

        @Override
        public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
            guiGraphics.fill(getX(), getY(), getX() + width, getY() + height, COLOR_LIST_BG);
            guiGraphics.fill(getX() - 1, getY() - 1, getX() + width + 1, getY(), COLOR_LIST_BORDER);
            guiGraphics.fill(getX() - 1, getY() + height, getX() + width + 1, getY() + height + 1, COLOR_LIST_BORDER);
            guiGraphics.fill(getX() - 1, getY(), getX(), getY() + height, COLOR_LIST_BORDER);
            guiGraphics.fill(getX() + width, getY(), getX() + width + 1, getY() + height, COLOR_LIST_BORDER);

            guiGraphics.enableScissor(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1);

            List<Component> tooltip = null;
            int currentY = getY() - (int) scrollAmount() + 3;
            boolean mouseInBounds = mouseX >= getX() && mouseX <= getX() + width
                    && mouseY >= getY() && mouseY <= getY() + height;

            for (ListEntry entry : entries) {
                if (currentY + entry.getHeight() > getY() && currentY < getY() + height) {
                    entry.render(guiGraphics, getX(), currentY, mouseX, mouseY, partialTick);
                    if (mouseInBounds) {
                        List<Component> t = entry.getTooltip(getX(), currentY, mouseX, mouseY);
                        if (t != null) tooltip = t;
                    }
                }
                currentY += entry.getHeight();
            }

            guiGraphics.disableScissor();

            if (tooltip != null) {
                guiGraphics.setTooltipForNextFrame(Minecraft.getInstance().font, tooltip, Optional.empty(), mouseX, mouseY);
            }

            int contentHeight = getContentHeight();
            if (contentHeight > height) {
                int scrollbarWidth = 4;
                int scrollbarX = getX() + width - scrollbarWidth - 3;
                int barHeight = Math.max(20, (int) ((float) height / contentHeight * height));
                int maxScroll = Math.max(1, contentHeight - height);
                int barY = getY() + (int) ((float) scrollAmount() / maxScroll * (height - barHeight));

                int color = isDraggingScrollbar ? COLOR_PINK_ACCENT : COLOR_PINK_SOFT;
                guiGraphics.fill(scrollbarX, barY, scrollbarX + scrollbarWidth, barY + barHeight, color | 0xFF000000);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
            double mouseX = event.x();
            double mouseY = event.y();
            int button = event.button();

            int contentHeight = getContentHeight();
            if (contentHeight > height && isMouseOver(mouseX, mouseY)) {
                int scrollbarX = getX() + width - 10;
                if (mouseX >= scrollbarX && mouseX <= getX() + width) {
                    isDraggingScrollbar = true;
                    return true;
                }
            }

            if (isMouseOver(mouseX, mouseY)) {
                double localY = mouseY - getY() + scrollAmount() - 3;
                int currentY = 0;

                for (ListEntry entry : entries) {
                    entry.setFocused(false);
                }

                for (ListEntry entry : entries) {
                    if (localY >= currentY && localY < currentY + entry.getHeight()) {
                        if (entry.mouseClicked(mouseX, mouseY, button)) {
                            this.setFocused(entry);
                            entry.setFocused(true);
                            return true;
                        }
                    }
                    currentY += entry.getHeight();
                }
            }

            this.setFocused(null);
            return false;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            GuiEventListener focused = getFocused();
            if (focused != null && focused.keyPressed(event)) {
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public boolean charTyped(CharacterEvent event) {
            GuiEventListener focused = getFocused();
            if (focused != null && focused.charTyped(event)) {
                return true;
            }
            return super.charTyped(event);
        }

        @Override
        public boolean mouseReleased(MouseButtonEvent event) {
            isDraggingScrollbar = false;
            return super.mouseReleased(event);
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
            if (isDraggingScrollbar && getContentHeight() > height) {
                double ratio = (double) getContentHeight() / height;
                setScrollAmount(scrollAmount() + dragY * ratio);
                return true;
            }
            return super.mouseDragged(event, dragX, dragY);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (getContentHeight() > height) {
                setScrollAmount(scrollAmount() - scrollY * 22);
                return true;
            }
            return false;
        }

        @Override
        public @NotNull List<? extends GuiEventListener> children() {
            List<GuiEventListener> all = new ArrayList<>();
            for (ListEntry e : entries) all.addAll(e.children());
            return all;
        }

        @Override
        protected void updateWidgetNarration(@NotNull NarrationElementOutput narrationElementOutput) {}
    }

    // ================== 列表条目基类与子类 ==================

    private abstract static class ListEntry implements GuiEventListener {
        public abstract void render(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, float partialTick);
        public abstract int getHeight();
        public abstract List<? extends GuiEventListener> children();
        public abstract void setFocused(boolean focused);
        public boolean mouseClicked(double mouseX, double mouseY, int button) { return false; }
        public void onLiveRefresh() {}
        @Nullable
        public List<Component> getTooltip(int x, int y, double mouseX, double mouseY) { return null; }
    }

    private static class EmptyHintEntry extends ListEntry {
        private final String message;
        private final int rowWidth;

        public EmptyHintEntry(String message, int rowWidth) {
            this.message = message;
            this.rowWidth = rowWidth;
        }

        @Override
        public void render(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, float partialTick) {
            guiGraphics.centeredText(Minecraft.getInstance().font,
                    Component.literal(message).withStyle(ChatFormatting.GRAY),
                    x + rowWidth / 2, y + 14, 0xFFAAAAAA);
        }

        @Override public int getHeight() { return 40; }
        @Override public List<? extends GuiEventListener> children() { return List.of(); }
        @Override public boolean isFocused() { return false; }
        @Override public void setFocused(boolean focused) {}
    }

    private class CategoryHeaderEntry extends ListEntry {
        private final JRPropertyCategory category;
        private final List<Integer> propIndices;
        private final boolean collapsed;
        private final int rowWidth;
        private final Runnable onToggle;

        public CategoryHeaderEntry(
                JRPropertyCategory category,
                List<Integer> propIndices,
                boolean collapsed,
                int rowWidth,
                Runnable onToggle
        ) {
            this.category = category;
            this.propIndices = propIndices;
            this.collapsed = collapsed;
            this.rowWidth = rowWidth;
            this.onToggle = onToggle;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void render(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, float partialTick) {
            if (mouseY >= y && mouseY < y + getHeight() && mouseX >= x && mouseX <= x + rowWidth) {
                guiGraphics.fill(x + 2, y, x + rowWidth - 10, y + getHeight(), COLOR_ROW_HOVER);
            }

            List<JRProperty<?>> allProps = JRRegistry.INSTANCE.getPROPERTIES();
            int abnormalCount = 0;
            int dirtyCount = 0;
            for (int idx : propIndices) {
                JRProperty<Object> prop = (JRProperty<Object>) allProps.get(idx);
                Object val = getEffectiveValue(idx);
                if (val != null && prop.isAbnormal(val)) abnormalCount++;
                if (pendingChanges.containsKey(idx)) dirtyCount++;
            }

            String arrow = collapsed ? "▶ " : "▼ ";
            MutableComponent text = Component.literal(arrow).withStyle(ChatFormatting.LIGHT_PURPLE)
                    .append(Component.literal(category.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                    .append(Component.literal(" (" + propIndices.size() + "项)").withStyle(ChatFormatting.GRAY));
            if (abnormalCount > 0) {
                text.append(Component.literal("  [" + abnormalCount + "异常]").withStyle(ChatFormatting.RED));
            }
            if (dirtyCount > 0) {
                text.append(Component.literal("  [" + dirtyCount + "待保存]").withStyle(ChatFormatting.YELLOW));
            }

            guiGraphics.text(Minecraft.getInstance().font, text, x + 6, y + 6, 0xFFFFFFFF, false);
            guiGraphics.fill(x + 6, y + getHeight() - 1, x + rowWidth - 12, y + getHeight(), 0x45FF69B4);
        }

        @Override
        public List<Component> getTooltip(int x, int y, double mouseX, double mouseY) {
            if (mouseX >= x && mouseX <= x + rowWidth - 10 && mouseY >= y && mouseY < y + getHeight()) {
                return List.of(
                        Component.literal(category.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal(category.getDescription()).withStyle(ChatFormatting.LIGHT_PURPLE),
                        Component.literal("点击展开或折叠该分组").withStyle(ChatFormatting.GRAY)
                );
            }
            return null;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            onToggle.run();
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }

        @Override public int getHeight() { return 22; }
        @Override public List<? extends GuiEventListener> children() { return List.of(); }
        @Override public boolean isFocused() { return false; }
        @Override public void setFocused(boolean focused) {}
    }

    private class PropertyEntry extends ListEntry {
        private final int propIndex;
        private final JRProperty<Object> prop;
        private final int rowIndex;
        private final int rowWidth;
        private final List<AbstractWidget> widgets = new ArrayList<>();

        @Nullable private Button boolBtn;
        @Nullable private EditBox editBox;
        @Nullable private Button zeroBtn;
        @Nullable private Button stepBtn;
        private boolean suppressResponder = false;

        public PropertyEntry(int propIndex, JRProperty<Object> prop, int rowIndex, int rowWidth) {
            this.propIndex = propIndex;
            this.prop = prop;
            this.rowIndex = rowIndex;
            this.rowWidth = rowWidth;

            if (editMode && canEdit && prop.getEditable()) {
                Object currentVal = getEffectiveValue(propIndex);
                if ((JRProperty<?>) prop instanceof JRBoolProperty boolProp) {
                    boolean bVal = currentVal instanceof Boolean b && b;
                    this.boolBtn = Button.builder(formatBoolBtn(boolProp, bVal), btn -> {
                        Object latest = getEffectiveValue(propIndex);
                        boolean cur = latest instanceof Boolean lb && lb;
                        boolean next = !cur;
                        recordEditedValue(next);
                        btn.setMessage(formatBoolBtn(boolProp, next));
                    }).bounds(0, 0, 86, 18).build();
                    widgets.add(this.boolBtn);
                } else {
                    String stepLabel = prop.getQuickStepLabel();
                    boolean hasZero = prop.getZeroValue() != null;
                    int boxWidth = (stepLabel != null) ? 72 : 114;

                    this.editBox = new EditBox(Minecraft.getInstance().font, 0, 0, boxWidth, 18,
                            Component.literal(prop.getDisplayName()));
                    this.editBox.setMaxLength(48);
                    this.editBox.setBordered(true);
                    if (currentVal != null) {
                        this.suppressResponder = true;
                        this.editBox.setValue(prop.toEditText(currentVal));
                        this.suppressResponder = false;
                    }
                    this.editBox.setTextColor(invalidIndices.contains(propIndex) ? 0xFFFF5555 : 0xFFFFFFFF);
                    this.editBox.setResponder(this::onEditTextChanged);
                    widgets.add(this.editBox);

                    if (hasZero) {
                        this.zeroBtn = Button.builder(Component.literal("0").withStyle(ChatFormatting.GRAY), btn -> {
                            Object zero = prop.getZeroValue();
                            if (zero != null) {
                                applyProgrammaticValue(zero);
                            }
                        }).bounds(0, 0, 20, 18).build();
                        widgets.add(this.zeroBtn);
                    }

                    if (stepLabel != null) {
                        this.stepBtn = Button.builder(Component.literal(stepLabel).withStyle(ChatFormatting.AQUA), btn -> {
                            Object cur = getEffectiveValue(propIndex);
                            if (cur != null) {
                                Object stepped = prop.applyQuickStep(cur);
                                applyProgrammaticValue(stepped);
                            }
                        }).bounds(0, 0, 44, 18).build();
                        widgets.add(this.stepBtn);
                    }
                }
            }
        }

        private Component formatBoolBtn(JRBoolProperty boolProp, boolean val) {
            if (val) {
                ChatFormatting color = boolProp.isDisease() ? ChatFormatting.RED : ChatFormatting.GREEN;
                return Component.literal("✅ " + boolProp.getTrueText()).withStyle(color);
            } else {
                ChatFormatting color = boolProp.isDisease() ? ChatFormatting.GREEN : ChatFormatting.GRAY;
                return Component.literal("❌ " + boolProp.getFalseText()).withStyle(color);
            }
        }

        private void onEditTextChanged(String text) {
            if (suppressResponder) return;
            Object parsed = prop.parseEditText(text);
            if (parsed == null) {
                invalidIndices.add(propIndex);
                if (editBox != null) editBox.setTextColor(0xFFFF5555);
            } else {
                invalidIndices.remove(propIndex);
                if (editBox != null) editBox.setTextColor(0xFFFFFFFF);
                recordEditedValue(parsed);
            }
            updateActionButtons();
        }

        private void applyProgrammaticValue(Object newVal) {
            invalidIndices.remove(propIndex);
            recordEditedValue(newVal);
            if (editBox != null) {
                suppressResponder = true;
                editBox.setValue(prop.toEditText(newVal));
                editBox.setTextColor(0xFFFFFFFF);
                suppressResponder = false;
            }
            updateActionButtons();
        }

        private void recordEditedValue(Object newVal) {
            Object serverVal = (propIndex >= 0 && propIndex < serverValues.size()) ? serverValues.get(propIndex) : null;
            if (Objects.equals(serverVal, newVal)) {
                pendingChanges.remove(propIndex);
            } else {
                pendingChanges.put(propIndex, newVal);
            }
            updateActionButtons();
        }

        @Override
        public void onLiveRefresh() {
            if (pendingChanges.containsKey(propIndex) || invalidIndices.contains(propIndex)) {
                return;
            }
            Object serverVal = (propIndex >= 0 && propIndex < serverValues.size()) ? serverValues.get(propIndex) : null;
            if (serverVal == null) return;

            if (boolBtn != null && (JRProperty<?>) prop instanceof JRBoolProperty boolProp) {
                boolBtn.setMessage(formatBoolBtn(boolProp, serverVal instanceof Boolean b && b));
            } else if (editBox != null && !editBox.isFocused()) {
                String expected = prop.toEditText(serverVal);
                if (!Objects.equals(editBox.getValue(), expected)) {
                    suppressResponder = true;
                    editBox.setValue(expected);
                    editBox.setTextColor(0xFFFFFFFF);
                    suppressResponder = false;
                }
            }
        }

        @Override
        public void render(GuiGraphicsExtractor guiGraphics, int x, int y, int mouseX, int mouseY, float partialTick) {
            boolean isDirty = pendingChanges.containsKey(propIndex);
            boolean isInvalid = invalidIndices.contains(propIndex);
            boolean hovered = mouseX >= x && mouseX <= x + rowWidth - 10 && mouseY >= y && mouseY < y + getHeight();

            if (isInvalid) {
                guiGraphics.fill(x + 2, y, x + rowWidth - 10, y + getHeight(), COLOR_ROW_INVALID);
            } else if (isDirty) {
                guiGraphics.fill(x + 2, y, x + rowWidth - 10, y + getHeight(), COLOR_ROW_DIRTY);
            } else if (hovered) {
                guiGraphics.fill(x + 2, y, x + rowWidth - 10, y + getHeight(), COLOR_ROW_HOVER);
            } else if (rowIndex % 2 == 1) {
                guiGraphics.fill(x + 2, y, x + rowWidth - 10, y + getHeight(), COLOR_ROW_ALT);
            }

            // 左侧名称标签
            MutableComponent label = Component.empty();
            if (isInvalid) {
                label.append(Component.literal("! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            } else if (isDirty) {
                label.append(Component.literal("● ").withStyle(ChatFormatting.GOLD));
            }
            label.append(Component.literal(prop.getDisplayName()).withStyle(
                    prop.getEditable() ? ChatFormatting.WHITE : ChatFormatting.GRAY));
            if (!prop.getEditable()) {
                label.append(Component.literal(" [只读]").withStyle(ChatFormatting.DARK_GRAY));
            }
            guiGraphics.text(Minecraft.getInstance().font, label, x + 12, y + 7, 0xFFEAEAEA, false);

            // 右侧数值或编辑控件
            int rightEdge = x + rowWidth - 14;
            if (!widgets.isEmpty()) {
                int cursorX = rightEdge;
                if (stepBtn != null) {
                    cursorX -= stepBtn.getWidth();
                    stepBtn.setX(cursorX);
                    stepBtn.setY(y + 3);
                    stepBtn.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
                    cursorX -= 3;
                }
                if (zeroBtn != null) {
                    cursorX -= zeroBtn.getWidth();
                    zeroBtn.setX(cursorX);
                    zeroBtn.setY(y + 3);
                    zeroBtn.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
                    cursorX -= 4;
                }
                if (editBox != null) {
                    String unit = prop.getUnitHint();
                    if (!unit.isEmpty()) {
                        int unitW = Minecraft.getInstance().font.width(unit);
                        cursorX -= unitW;
                        guiGraphics.text(Minecraft.getInstance().font,
                                Component.literal(unit).withStyle(ChatFormatting.GRAY),
                                cursorX, y + 7, 0xFFAAAAAA, false);
                        cursorX -= 3;
                    }
                    cursorX -= editBox.getWidth();
                    editBox.setX(cursorX);
                    editBox.setY(y + 3);
                    editBox.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
                } else if (boolBtn != null) {
                    cursorX -= boolBtn.getWidth();
                    boolBtn.setX(cursorX);
                    boolBtn.setY(y + 3);
                    boolBtn.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
                }
            } else {
                Object val = getEffectiveValue(propIndex);
                if (val != null) {
                    String valStr = prop.formatValue(val);
                    int valColor = prop.getValueColor(val);
                    int textW = Minecraft.getInstance().font.width(valStr);
                    guiGraphics.text(Minecraft.getInstance().font,
                            Component.literal(valStr),
                            rightEdge - textW, y + 7, valColor, false);
                }
            }
        }

        @Override
        public List<Component> getTooltip(int x, int y, double mouseX, double mouseY) {
            if (mouseX < x || mouseX > x + rowWidth - 10 || mouseY < y || mouseY >= y + getHeight()) {
                return null;
            }
            // 鼠标悬停在左侧标签区，或只读模式悬停整行时显示详细提示
            if (!widgets.isEmpty() && mouseX > x + rowWidth / 2.0) {
                return null;
            }
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(prop.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                    .append(Component.literal("  /jr " + prop.getName()).withStyle(ChatFormatting.DARK_GRAY)));

            Object serverVal = (propIndex >= 0 && propIndex < serverValues.size()) ? serverValues.get(propIndex) : null;
            if (serverVal != null) {
                int colorRgb = prop.getValueColor(serverVal) & 0x00FFFFFF;
                lines.add(Component.literal("当前值: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(prop.formatValue(serverVal)).withStyle(s -> s.withColor(colorRgb))));
            }
            if (pendingChanges.containsKey(propIndex)) {
                Object pendingVal = pendingChanges.get(propIndex);
                if (pendingVal != null) {
                    lines.add(Component.literal("待应用: ").withStyle(ChatFormatting.GOLD)
                            .append(Component.literal(prop.formatValue(pendingVal)).withStyle(ChatFormatting.YELLOW)));
                }
            }
            if (!prop.getDescription().isEmpty()) {
                lines.add(Component.literal(prop.getDescription()).withStyle(ChatFormatting.WHITE));
            }
            if (serverVal != null) {
                String extra = prop.getExtraTooltip(serverVal);
                if (extra != null && !extra.isEmpty()) {
                    lines.add(Component.literal(extra).withStyle(ChatFormatting.GRAY));
                }
            }
            return lines;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            MouseButtonEvent evt = new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, 0));
            for (AbstractWidget w : widgets) {
                if (w.mouseClicked(evt, false)) {
                    if (editBox != null) {
                        editBox.setFocused(w == editBox);
                    }
                    return true;
                }
            }
            if (editBox != null) {
                editBox.setFocused(false);
            }
            return false;
        }

        @Override
        public void setFocused(boolean focused) {
            if (editBox != null) {
                editBox.setFocused(focused);
            }
        }

        @Override
        public boolean isFocused() {
            return editBox != null && editBox.isFocused();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (editBox != null && editBox.isFocused()) {
                if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER
                        || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
                    editBox.setFocused(false);
                    return true;
                }
                return editBox.keyPressed(event);
            }
            return false;
        }

        @Override
        public boolean charTyped(CharacterEvent event) {
            if (editBox != null && editBox.isFocused()) {
                return editBox.charTyped(event);
            }
            return false;
        }

        @Override public int getHeight() { return 24; }
        @Override public List<? extends GuiEventListener> children() { return widgets; }
    }
}
