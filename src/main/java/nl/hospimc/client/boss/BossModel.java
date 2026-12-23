package nl.hospimc.client.boss;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import nl.hospimc.world.BossLook;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A boss: a human skeleton with the boxes that assets/hospimc/boss_shapes.txt lists for its look. */
public class BossModel extends HumanoidModel<BossRenderState> {
    private static final int TEXTURE_WIDTH = 256, TEXTURE_HEIGHT = 128;
    private static final String SHAPES_FILE = "/assets/hospimc/boss_shapes.txt";
    private static final float DEG = Mth.DEG_TO_RAD;

    /** One box. pose: null, or where it turns around and how far (degrees). */
    private record Box(String bone, float x, float y, float z, int w, int h, int d, float inflate, float[] pose) {}

    /** A look from the shapes file. */
    public record Shape(float scale, boolean hidesItem, boolean pole, Map<String, Box> boxes) {
        LayerDefinition bake() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            Map<String, PartDefinition> bones = new LinkedHashMap<>();
            bone(bones, root, "head", 0, 0);
            bones.get("head").addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);   // HumanoidModel wants one
            bone(bones, root, "body", 0, 0);
            bone(bones, root, "right_arm", -5, 2);
            bone(bones, root, "left_arm", 5, 2);
            bone(bones, root, "right_leg", -2, 12);
            bone(bones, root, "left_leg", 2, 12);
            // Same packing as tools/boss_looks.py: left to right, a new row when one is full.
            int u = 0, v = 0, row = 0;
            for (Map.Entry<String, Box> e : boxes.entrySet()) {
                Box b = e.getValue();
                int width = 2 * (b.w + b.d), height = b.h + b.d;
                if (u + width > TEXTURE_WIDTH) { u = 0; v += row; row = 0; }
                float[] p = b.pose;
                bones.get(b.bone).addOrReplaceChild(e.getKey(),
                        CubeListBuilder.create().texOffs(u, v).addBox(b.x, b.y, b.z, b.w, b.h, b.d, new CubeDeformation(b.inflate)),
                        p == null ? PartPose.ZERO : PartPose.offsetAndRotation(p[0], p[1], p[2], p[3] * DEG, p[4] * DEG, p[5] * DEG));
                u += width;
                row = Math.max(row, height);
            }
            if (v + row > TEXTURE_HEIGHT) throw new IllegalStateException("The boxes of a boss don't fit on its texture");
            return LayerDefinition.create(mesh, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }

        private static void bone(Map<String, PartDefinition> bones, PartDefinition root, String name, float x, float y) {
            bones.put(name, root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, 0)));
        }
    }

    private static Map<String, Shape> shapes;

    /** Every look in the shapes file, by name. */
    public static Map<String, Shape> shapes() {
        if (shapes == null) shapes = read();
        return shapes;
    }

    private static Map<String, Shape> read() {
        List<String> lines;
        try (var in = new BufferedReader(new InputStreamReader(BossModel.class.getResourceAsStream(SHAPES_FILE), StandardCharsets.UTF_8))) {
            lines = in.lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Shape> looks = new LinkedHashMap<>();
        Map<String, Box> boxes = null;
        for (String line : lines) {
            String[] w = line.split("\\s+");
            if (w[0].equals("look")) {
                List<String> options = Arrays.asList(w).subList(2, w.length);
                boxes = looks.isEmpty() ? new LinkedHashMap<>() : new LinkedHashMap<>(looks.get("base").boxes);
                looks.put(w[1], new Shape(Float.parseFloat(option(w, "scale", "1")), options.contains("hide"), options.contains("pole"), boxes));
            } else if (w[0].equals("drop")) {
                boxes.remove(w[1]);
            } else {
                String at = option(w, "at", null);
                float[] pose = null;
                if (at != null) {
                    String[] n = at.split(",");
                    pose = new float[6];
                    for (int i = 0; i < 6; i++) pose[i] = Float.parseFloat(n[i]);
                }
                boxes.put(w[1], new Box(w[0], Float.parseFloat(w[2]), Float.parseFloat(w[3]), Float.parseFloat(w[4]),
                        Integer.parseInt(w[5]), Integer.parseInt(w[6]), Integer.parseInt(w[7]), Float.parseFloat(option(w, "inflate", "0")), pose));
            }
        }
        looks.remove("base");
        return looks;
    }

    private static String option(String[] words, String key, String fallback) {
        for (String w : words) if (w.startsWith(key + "=")) return w.substring(key.length() + 1);
        return fallback;
    }

    private final boolean pole;

    public BossModel(ModelPart root, boolean pole) {
        super(root);
        this.pole = pole;
    }

    @Override
    public void setupAnim(BossRenderState s) {
        super.setupAnim(s);
        if (pole) {   // leans on it while walking
            rightArm.xRot = -0.15f + (rightArm.xRot + 0.15f) * (s.swingAnimation > 0 ? 1 : 0.15f);
            rightArm.zRot = 0.08f;
        }
        float in = Math.clamp(s.castTicks / 6f, 0f, 1f);   // moves into the pose
        float shake = Mth.sin(s.ageInTicks * 1.8f) * 0.06f * in;
        switch (s.cast) {
            case NONE, FALLEN -> { }
            case SNEEZE -> {   // head back, hand to the face
                head.xRot = Mth.lerp(in, head.xRot, -0.7f + shake);
                rightArm.xRot = Mth.lerp(in, rightArm.xRot, -1.9f);
                rightArm.yRot = Mth.lerp(in, rightArm.yRot, -0.6f);
                body.xRot = -0.12f * in;
            }
            case RAISE -> {   // both arms in the air
                rightArm.xRot = Mth.lerp(in, rightArm.xRot, (pole ? -1f : -2.8f) + shake);   // a pole would end up upside down
                leftArm.xRot = Mth.lerp(in, leftArm.xRot, -2.8f - shake);
            }
            case THROW -> {   // the right arm drawn back
                rightArm.xRot = Mth.lerp(in, rightArm.xRot, -2.4f + shake);
                leftArm.xRot = Mth.lerp(in, leftArm.xRot, -1.4f);
                body.yRot = 0.3f * in;
            }
            case SPREAD -> {   // both arms wide
                rightArm.zRot = Mth.lerp(in, rightArm.zRot, 1.5f + shake);
                leftArm.zRot = Mth.lerp(in, leftArm.zRot, -1.5f - shake);
                rightArm.xRot = leftArm.xRot = 0;
            }
            case CHARGE -> {   // bent forward, arms flailing
                body.xRot = 0.35f * in;
                rightArm.xRot = Mth.sin(s.ageInTicks * 0.9f) * 1.6f - 1f;
                leftArm.xRot = Mth.cos(s.ageInTicks * 0.9f) * 1.6f - 1f;
                head.zRot = shake * 4;
            }
            case HUSH -> {   // a finger to the lips
                rightArm.xRot = Mth.lerp(in, rightArm.xRot, -2f);
                rightArm.yRot = Mth.lerp(in, rightArm.yRot, -0.55f);
            }
            case POINT -> rightArm.xRot = leftArm.xRot = Mth.lerp(in, rightArm.xRot, -1.5f + shake);
            case SWING -> {   // both hands at one side
                body.yRot = 0.6f * in;
                rightArm.xRot = Mth.lerp(in, rightArm.xRot, -1f + shake);
                rightArm.zRot = Mth.lerp(in, rightArm.zRot, 1.3f);
                leftArm.xRot = Mth.lerp(in, leftArm.xRot, -1f + shake);
                leftArm.yRot = Mth.lerp(in, leftArm.yRot, 0.8f);
            }
        }
    }

    /** Which bosses have a model; checked against {@link BossLook} when the renderers are made. */
    static Shape shape(BossLook look) {
        Shape s = shapes().get(look.id());
        if (s == null) throw new IllegalStateException("No shape for boss " + look.id() + " in " + SHAPES_FILE);
        return s;
    }
}
