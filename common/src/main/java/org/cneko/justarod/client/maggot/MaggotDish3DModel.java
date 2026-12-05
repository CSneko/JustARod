package org.cneko.justarod.client.maggot;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * 活体碗装蛆娘 & 全套蛆娘料理的 3D 立体模型（128x128 专用图集）：
 * <ul>
 *   <li>包含 4 种 3D 餐具容器（敞口木碗 / 热汤碗 / 迷你铸铁煎锅 / 日式刺身木台）；</li>
 *   <li>容器内部拥有一只完整的 3D 迷你蛆娘（圆头、大眼、腮红、刘海发丝、粉红蝴蝶结、呆毛、小金铃、双臂、4 节软糯分段蛆尾 + 刺身切片）；</li>
 *   <li>支持实时姿态切换与动态微动画（活体碗里瑟瑟发抖扒碗沿、浓汤中微微起伏、活造刺身尾片轻颤、温泉奶冻里头顶毛巾眯眼摇晃）。</li>
 * </ul>
 */
public final class MaggotDish3DModel {

    public static final int KIND_LIVE_BOWL = 0;
    public static final int KIND_SIMMER_SOUP = 1;
    public static final int KIND_SKILLET_ROAST = 2;
    public static final int KIND_LIVE_SASHIMI = 3;
    public static final int KIND_ONSEN_PUDDING = 4;

    public final ModelPart root;
    public final ModelPart brothRoot;

    private final ModelPart bowlGroup;
    private final ModelPart garnishGroup;
    private final ModelPart skilletGroup;
    private final ModelPart getaGroup;
    private final ModelPart sashimiSlices;

    private final ModelPart maggotRoot;
    private final ModelPart head;
    private final ModelPart eyelids;
    private final ModelPart bowGroup;
    private final ModelPart ahoge;
    private final ModelPart onsenTowel;
    private final ModelPart body;
    private final ModelPart bell;
    private final ModelPart armLeft;
    private final ModelPart armRight;
    private final ModelPart tail0;
    private final ModelPart tail1;
    private final ModelPart tail2;
    private final ModelPart tail3;

    public MaggotDish3DModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition rootDef = mesh.getRoot();

        // 1. 敞口木碗 / 汤碗 / 温泉陶瓷碗
        PartDefinition bowl = rootDef.addOrReplaceChild("bowl_group", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-5.0f, -2.0f, -5.0f, 10, 2, 10)
                .texOffs(0, 78).addBox(-6.0f, -6.0f, -6.0f, 12, 4, 1)
                .texOffs(0, 78).addBox(-6.0f, -6.0f, 5.0f, 12, 4, 1)
                .texOffs(0, 84).addBox(-6.0f, -6.0f, -5.0f, 1, 4, 10)
                .texOffs(0, 84).addBox(5.0f, -6.0f, -5.0f, 1, 4, 10),
                PartPose.ZERO);
        bowl.addOrReplaceChild("garnish_group", CubeListBuilder.create()
                .texOffs(88, 64).addBox(-4.0f, -5.8f, -4.0f, 2, 1, 2)
                .texOffs(88, 64).addBox(2.2f, -5.8f, -3.5f, 2, 1, 2)
                .texOffs(88, 64).addBox(2.0f, -5.8f, 2.0f, 2, 1, 2),
                PartPose.ZERO);

        // 2. 迷你铸铁煎锅（带铁柄与青绿衬叶）
        rootDef.addOrReplaceChild("skillet_group", CubeListBuilder.create()
                .texOffs(0, 100).addBox(-6.0f, -2.0f, -6.0f, 12, 2, 12)
                .texOffs(48, 100).addBox(-6.5f, -4.0f, -6.5f, 13, 2, 1)
                .texOffs(48, 100).addBox(-6.5f, -4.0f, 5.5f, 13, 2, 1)
                .texOffs(48, 104).addBox(-6.5f, -4.0f, -5.5f, 1, 2, 11)
                .texOffs(48, 104).addBox(5.5f, -4.0f, -5.5f, 1, 2, 11)
                .texOffs(78, 100).addBox(-1.0f, -3.6f, 6.5f, 2, 1, 6)
                .texOffs(88, 76).addBox(-4.5f, -2.5f, -4.5f, 9, 1, 9),
                PartPose.ZERO);

        // 3. 日式木质刺身台 + 紫苏叶 + 晶莹切段
        PartDefinition geta = rootDef.addOrReplaceChild("geta_group", CubeListBuilder.create()
                .texOffs(80, 88).addBox(-6.0f, -3.5f, -5.0f, 12, 1, 10)
                .texOffs(0, 78).addBox(-4.8f, -2.5f, -4.2f, 2, 2, 1)
                .texOffs(0, 78).addBox(-4.8f, -2.5f, 3.2f, 2, 2, 1)
                .texOffs(0, 78).addBox(2.8f, -2.5f, -4.2f, 2, 2, 1)
                .texOffs(0, 78).addBox(2.8f, -2.5f, 3.2f, 2, 2, 1)
                .texOffs(88, 76).addBox(-4.5f, -4.1f, -4.5f, 9, 1, 9),
                PartPose.ZERO);
        geta.addOrReplaceChild("sashimi_slices", CubeListBuilder.create()
                .texOffs(96, 104).addBox(1.2f, -5.8f, -3.5f, 4, 2, 2)
                .texOffs(96, 104).addBox(1.5f, -5.8f, -0.8f, 4, 2, 2)
                .texOffs(96, 104).addBox(1.2f, -5.8f, 1.9f, 4, 2, 2),
                PartPose.ZERO);

        // 4. 容器内的 3D 迷你蛆娘模型
        PartDefinition maggot = rootDef.addOrReplaceChild("maggot_root", CubeListBuilder.create(), PartPose.ZERO);

        PartDefinition headDef = maggot.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8)
                .texOffs(32, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8, new CubeDeformation(0.45f)),
                PartPose.offset(0.0f, -6.2f, -0.8f));

        headDef.addOrReplaceChild("eyelids", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8, new CubeDeformation(0.22f)),
                PartPose.ZERO);

        headDef.addOrReplaceChild("bow_group", CubeListBuilder.create()
                .texOffs(96, 0).addBox(-3.6f, -9.6f, -1.2f, 3, 2, 2)
                .texOffs(96, 0).addBox(0.6f, -9.6f, -1.2f, 3, 2, 2)
                .texOffs(108, 0).addBox(-1.0f, -9.2f, -1.2f, 2, 2, 2),
                PartPose.ZERO);

        headDef.addOrReplaceChild("ahoge", CubeListBuilder.create()
                .texOffs(118, 0).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offset(0.0f, -8.2f, -0.4f));

        headDef.addOrReplaceChild("onsen_towel", CubeListBuilder.create()
                .texOffs(100, 64).addBox(-2.5f, -9.2f, -2.0f, 5, 1, 4),
                PartPose.ZERO);

        PartDefinition bodyDef = maggot.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-3.0f, 0.0f, -2.0f, 6, 5, 4),
                PartPose.offset(0.0f, -6.4f, -0.4f));
        bodyDef.addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(24, 20).addBox(-1.0f, 0.4f, -2.6f, 2, 2, 2),
                PartPose.ZERO);

        maggot.addOrReplaceChild("arm_left", CubeListBuilder.create()
                .texOffs(36, 20).addBox(-2.0f, 0.0f, -1.0f, 2, 4, 2),
                PartPose.offset(-2.8f, -6.0f, -1.0f));
        maggot.addOrReplaceChild("arm_right", CubeListBuilder.create()
                .texOffs(36, 20).addBox(0.0f, 0.0f, -1.0f, 2, 4, 2),
                PartPose.offset(2.8f, -6.0f, -1.0f));

        // 4 节软糯分段大尾巴（从身侧/后方卷曲探出，极具辨识度！）
        PartDefinition t0 = maggot.addOrReplaceChild("tail_0", CubeListBuilder.create()
                .texOffs(48, 20).addBox(-3.0f, -2.5f, 0.0f, 6, 5, 4),
                PartPose.offset(0.0f, -3.4f, 0.8f));
        PartDefinition t1 = t0.addOrReplaceChild("tail_1", CubeListBuilder.create()
                .texOffs(70, 20).addBox(-2.5f, -2.0f, 0.0f, 5, 4, 4),
                PartPose.offset(0.0f, 0.0f, 3.3f));
        PartDefinition t2 = t1.addOrReplaceChild("tail_2", CubeListBuilder.create()
                .texOffs(90, 20).addBox(-2.0f, -1.5f, 0.0f, 4, 3, 3),
                PartPose.offset(0.0f, 0.2f, 3.2f));
        t2.addOrReplaceChild("tail_3", CubeListBuilder.create()
                .texOffs(106, 20).addBox(-1.5f, -1.0f, 0.0f, 3, 2, 3),
                PartPose.offset(0.0f, 0.2f, 2.5f));

        this.root = LayerDefinition.create(mesh, 128, 128).bakeRoot();
        this.bowlGroup = root.getChild("bowl_group");
        this.garnishGroup = bowlGroup.getChild("garnish_group");
        this.skilletGroup = root.getChild("skillet_group");
        this.getaGroup = root.getChild("geta_group");
        this.sashimiSlices = getaGroup.getChild("sashimi_slices");

        this.maggotRoot = root.getChild("maggot_root");
        this.head = maggotRoot.getChild("head");
        this.eyelids = head.getChild("eyelids");
        this.bowGroup = head.getChild("bow_group");
        this.ahoge = head.getChild("ahoge");
        this.onsenTowel = head.getChild("onsen_towel");
        this.body = maggotRoot.getChild("body");
        this.bell = body.getChild("bell");
        this.armLeft = maggotRoot.getChild("arm_left");
        this.armRight = maggotRoot.getChild("arm_right");
        this.tail0 = maggotRoot.getChild("tail_0");
        this.tail1 = tail0.getChild("tail_1");
        this.tail2 = tail1.getChild("tail_2");
        this.tail3 = tail2.getChild("tail_3");

        // 独立汤面网格，方便按风味/配菜实时着色渲染！
        MeshDefinition brothMesh = new MeshDefinition();
        brothMesh.getRoot().addOrReplaceChild("broth_surface", CubeListBuilder.create()
                .texOffs(44, 64).addBox(-5.0f, -5.2f, -5.0f, 10, 1, 10),
                PartPose.ZERO);
        this.brothRoot = LayerDefinition.create(brothMesh, 128, 128).bakeRoot();
    }

    /** 根据料理种类、野生/粉白变体与时间，实时设置容器与内部 3D 蛆娘的鲜活姿态与动画！ */
    public void poseFor(int kind, boolean wild, float time) {
        // 先重置公共变换
        bowlGroup.visible = false;
        garnishGroup.visible = false;
        skilletGroup.visible = false;
        getaGroup.visible = false;
        sashimiSlices.visible = false;
        onsenTowel.visible = false;
        bowGroup.visible = !wild;
        bell.visible = !wild;
        tail0.visible = true;

        maggotRoot.setPos(0f, 0f, 0f);
        maggotRoot.setRotation(0f, 0f, 0f);
        maggotRoot.xScale = maggotRoot.yScale = maggotRoot.zScale = 1.0f;

        head.setPos(0.0f, -6.2f, -0.8f);
        head.setRotation(0f, 0f, 0f);
        head.xScale = head.yScale = head.zScale = 0.84f;

        body.setPos(0.0f, -6.4f, -0.4f);
        body.setRotation(0f, 0f, 0f);
        ahoge.setRotation(-0.22f, 0f, 0f);

        armLeft.setPos(-2.8f, -6.0f, -1.0f);
        armRight.setPos(2.8f, -6.0f, -1.0f);
        armLeft.setRotation(0f, 0f, 0f);
        armRight.setRotation(0f, 0f, 0f);

        tail0.setPos(0.0f, -3.6f, 0.8f);
        tail0.setRotation(0.35f, 0.55f, 0f);
        tail1.setRotation(0.18f, 0.72f, 0f);
        tail2.setRotation(0.16f, 0.68f, 0f);
        tail3.setRotation(0.12f, 0.52f, 0f);
        eyelids.visible = false;

        switch (kind) {
            case KIND_LIVE_BOWL -> {
                // 活体碗装蛆娘：在木碗里实时发抖、小手扒着碗沿、呆毛狂晃、偶尔眨眼求助！
                bowlGroup.visible = true;
                float shiver = Mth.sin(time * 2.2f) * 0.08f;
                float jitterX = Mth.sin(time * 2.8f) * 0.14f;
                maggotRoot.setPos(jitterX, 0.4f, 0.2f);
                head.xRot = -0.14f + Mth.sin(time * 0.45f) * 0.08f;
                head.yRot = Mth.sin(time * 0.32f) * 0.22f;
                head.zRot = shiver;
                eyelids.visible = ((int) (time * 2.0f) % 90) < 4;
                ahoge.zRot = Mth.sin(time * 2.5f) * 0.35f;
                // 双手扶在碗边轻轻扑腾
                armLeft.xRot = -1.25f + Mth.sin(time * 1.4f) * 0.20f;
                armLeft.zRot = 0.25f;
                armRight.xRot = -1.25f - Mth.sin(time * 1.4f) * 0.20f;
                armRight.zRot = -0.25f;
                // 大尾巴蜷在碗内扭动探出碗边
                float wag = Mth.sin(time * 0.85f) * 0.18f;
                tail0.yRot = 0.72f + wag;
                tail1.yRot = 0.82f + wag * 0.8f;
                tail2.yRot = 0.78f;
                tail3.yRot = 0.65f;
            }
            case KIND_SIMMER_SOUP -> {
                // 清炖浓汤：泡在热汤里微微漂浮，闭眼晕乎乎软糯蜷成一团，大尾巴浮在汤面上！
                bowlGroup.visible = true;
                garnishGroup.visible = true;
                float bob = Mth.sin(time * 0.14f) * 0.16f;
                maggotRoot.setPos(-0.4f, 1.3f + bob, 0.0f);
                maggotRoot.xScale = maggotRoot.yScale = maggotRoot.zScale = 0.90f;
                head.xRot = 0.22f;
                head.zRot = 0.24f;
                eyelids.visible = true;
                armLeft.xRot = -0.95f;
                armLeft.zRot = 0.45f;
                armRight.xRot = -0.95f;
                armRight.zRot = -0.45f;
                tail0.setPos(0.4f, -4.4f, 0.2f);
                tail0.xRot = 0.15f;
                tail0.yRot = 0.92f;
                tail1.yRot = 0.95f;
                tail2.yRot = 0.85f;
            }
            case KIND_SKILLET_ROAST -> {
                // 铁板嫩煎排：蜷躺在迷你铸铁煎锅绿叶上，烤得油亮金黄、微微滋滋颤动！
                skilletGroup.visible = true;
                float sizzle = Mth.sin(time * 2.6f) * 0.05f;
                maggotRoot.setPos(-0.5f + sizzle, 0.6f, -0.4f);
                maggotRoot.xRot = -1.28f;
                maggotRoot.zRot = 0.22f;
                maggotRoot.xScale = maggotRoot.yScale = maggotRoot.zScale = 0.86f;
                head.xRot = 0.55f;
                head.yRot = -0.25f;
                eyelids.visible = true;
                armLeft.xRot = -0.6f;
                armLeft.zRot = 0.55f;
                armRight.xRot = -0.6f;
                armRight.zRot = -0.55f;
                tail0.xRot = 0.25f;
                tail0.yRot = 0.88f;
                tail1.yRot = 0.95f;
                tail2.yRot = 0.90f;
            }
            case KIND_LIVE_SASHIMI -> {
                // 活造刺身拼盘：日式木台上翠绿紫苏叶，左侧是还睁着大眼的迷你上半身，右侧 3 片晶莹尾肉微微抽动！
                getaGroup.visible = true;
                sashimiSlices.visible = true;
                tail0.visible = false; // 尾巴已经切成 3 片整齐摆盘！
                float twitch = Mth.sin(time * 1.9f) * 0.06f;
                maggotRoot.setPos(-2.2f, -0.2f, 0.2f);
                maggotRoot.xScale = maggotRoot.yScale = maggotRoot.zScale = 0.82f;
                head.yRot = 0.28f;
                head.zRot = -0.14f + twitch * 0.5f;
                eyelids.visible = false; // 还圆睁着无辜大眼看着你！
                armLeft.xRot = -0.45f;
                armLeft.zRot = 0.35f;
                armRight.xRot = -0.45f;
                armRight.zRot = -0.35f;
                sashimiSlices.y = Mth.sin(time * 2.4f) * 0.10f;
                sashimiSlices.zRot = twitch * 0.45f;
            }
            case KIND_ONSEN_PUDDING -> {
                // 温泉特调奶冻：泡在奶白蜂蜜碗里，头顶叠好的小白毛巾，眯眼微笑悠闲摇摆！
                bowlGroup.visible = true;
                onsenTowel.visible = true;
                bowGroup.visible = false; // 让位给温泉毛巾
                float sway = Mth.sin(time * 0.16f);
                maggotRoot.setPos(0.0f, 1.0f + sway * 0.14f, 0.0f);
                maggotRoot.xScale = 0.96f;
                maggotRoot.yScale = 0.92f;
                maggotRoot.zScale = 0.96f;
                head.zRot = sway * 0.14f;
                head.xRot = -0.10f;
                eyelids.visible = true;
                armLeft.xRot = -1.15f;
                armLeft.zRot = 0.48f;
                armRight.xRot = -1.15f;
                armRight.zRot = -0.48f;
                tail0.yRot = 0.72f + sway * 0.14f;
                tail1.yRot = 0.82f;
            }
            default -> bowlGroup.visible = true;
        }
    }
}
